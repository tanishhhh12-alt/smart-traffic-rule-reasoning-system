package com.strrs.service;

import com.strrs.ai.VisionSignClient;
import com.strrs.dto.SignDtos.RecognitionResponse;
import com.strrs.dto.SignDtos.SignRequest;
import com.strrs.dto.SignDtos.SignResponse;
import com.strrs.entity.SignCategory;
import com.strrs.entity.TrafficRule;
import com.strrs.entity.TrafficSign;
import com.strrs.exception.BadRequestException;
import com.strrs.exception.ResourceNotFoundException;
import com.strrs.repository.TrafficRuleRepository;
import com.strrs.repository.TrafficSignRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class SignService {

    private static final long MAX_BYTES = 2L * 1024 * 1024;

    private final TrafficSignRepository signRepository;
    private final TrafficRuleRepository ruleRepository;
    private final VisionSignClient visionSignClient;

    public SignService(TrafficSignRepository signRepository,
                       TrafficRuleRepository ruleRepository,
                       VisionSignClient visionSignClient) {
        this.signRepository = signRepository;
        this.ruleRepository = ruleRepository;
        this.visionSignClient = visionSignClient;
    }

    @Transactional
    public List<SignResponse> list() {
        return signRepository.findAllByOrderByCategoryAscNameAsc().stream().map(this::toResponse).toList();
    }

    @Transactional
    public SignResponse get(Long id) {
        return toResponse(signRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Traffic sign not found")));
    }

    @Transactional
    public SignResponse create(SignRequest request) {
        TrafficSign sign = new TrafficSign();
        apply(sign, request);
        return toResponse(signRepository.save(sign));
    }

    @Transactional
    public SignResponse update(Long id, SignRequest request) {
        TrafficSign sign = signRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Traffic sign not found"));
        apply(sign, request);
        return toResponse(signRepository.save(sign));
    }

    @Transactional
    public void delete(Long id) {
        if (!signRepository.existsById(id)) {
            throw new ResourceNotFoundException("Traffic sign not found");
        }
        signRepository.deleteById(id);
    }

    @Transactional
    public RecognitionResponse recognize(MultipartFile file) {
        validate(file);
        List<TrafficSign> signs = signRepository.findAllByOrderByCategoryAscNameAsc();
        if (signs.isEmpty()) {
            throw new ResourceNotFoundException("No traffic signs are available in the knowledge base");
        }

        byte[] bytes;
        BufferedImage image;
        try {
            bytes = file.getBytes();
            try (InputStream input = file.getInputStream()) {
                image = ImageIO.read(input);
            }
        } catch (IOException ex) {
            throw new BadRequestException("The uploaded image could not be read");
        }
        if (image == null || image.getWidth() < 8 || image.getHeight() < 8) {
            throw new BadRequestException("The uploaded file is not a readable PNG or JPEG image");
        }

        String contentType = file.getContentType();
        List<String> names = signs.stream().map(TrafficSign::getName).toList();
        Optional<String> visionName = visionSignClient.identify(bytes, contentType, names);
        if (visionName.isPresent()) {
            TrafficSign match = signs.stream()
                    .filter(s -> s.getName().equalsIgnoreCase(visionName.get()))
                    .findFirst()
                    .orElse(signs.get(0));
            return new RecognitionResponse(toResponse(match), 0.85, "VISION_LLM",
                    "Matched against the verified sign catalogue using the optional vision provider. Always confirm with the physical sign.");
        }

        ColourProfile profile = analyse(image);
        SignCategory category = inferCategory(profile);
        List<TrafficSign> candidates = signs.stream()
                .filter(s -> s.getCategory() == category)
                .toList();
        if (candidates.isEmpty()) {
            candidates = signs;
        }

        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        List<TrafficSign> finalCandidates = candidates;
        int hash = Math.floorMod(java.util.Arrays.hashCode(bytes), finalCandidates.size());
        TrafficSign chosen = finalCandidates.stream()
                .filter(s -> filename.contains(safeToken(s.getName())))
                .findFirst()
                .orElseGet(() -> finalCandidates.get(hash));

        double confidence = round(0.46
                + Math.min(0.18, profile.dominantRatio())
                + (chosen.getCategory() == category ? 0.08 : 0.0));
        confidence = Math.max(0.40, Math.min(0.78, confidence));

        String note = "Heuristic demo recognition uses image colour balance (red/amber/blue) and file-name hints. "
                + "It is intentionally lightweight so it runs on an 8 GB machine without a vision model. "
                + "Enable SIGN_VISION_ENABLED=true with an AI key for optional vision-LLM matching.";
        return new RecognitionResponse(toResponse(chosen), confidence, "HEURISTIC", note);
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please choose an image file to recognise");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BadRequestException("Image must be 2 MB or smaller");
        }
        String contentType = file.getContentType();
        if (contentType == null
                || !(contentType.equalsIgnoreCase("image/png") || contentType.equalsIgnoreCase("image/jpeg")
                || contentType.equalsIgnoreCase("image/jpg"))) {
            throw new BadRequestException("Only PNG and JPEG images are accepted");
        }
        try {
            byte[] header = new byte[8];
            int read;
            try (InputStream input = file.getInputStream()) {
                read = input.read(header);
            }
            boolean png = read >= 8 && (header[0] & 0xFF) == 0x89 && (header[1] & 0xFF) == 0x50
                    && (header[2] & 0xFF) == 0x4E && (header[3] & 0xFF) == 0x47;
            boolean jpeg = read >= 3 && (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8
                    && (header[2] & 0xFF) == 0xFF;
            if (!png && !jpeg) {
                throw new BadRequestException("File content does not match a PNG or JPEG image");
            }
        } catch (IOException ex) {
            throw new BadRequestException("The uploaded image could not be read");
        }
    }

    private ColourProfile analyse(BufferedImage image) {
        long red = 0;
        long yellow = 0;
        long blue = 0;
        long total = 0;
        int step = Math.max(1, Math.min(image.getWidth(), image.getHeight()) / 160);
        for (int y = 0; y < image.getHeight(); y += step) {
            for (int x = 0; x < image.getWidth(); x += step) {
                int rgb = image.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                if (r > 120 && r > g * 1.5 && r > b * 1.5) {
                    red++;
                } else if (r > 150 && g > 110 && b < 90 && Math.abs(r - g) < 90) {
                    yellow++;
                } else if (b > 110 && b > r * 1.3 && b > g * 1.15) {
                    blue++;
                }
                total++;
            }
        }
        double totalSafe = Math.max(1, total);
        return new ColourProfile(red / totalSafe, yellow / totalSafe, blue / totalSafe);
    }

    private SignCategory inferCategory(ColourProfile profile) {
        if (profile.yellow() >= 0.10 && profile.yellow() >= profile.blue()) {
            return SignCategory.CAUTIONARY;
        }
        if (profile.red() >= 0.08 || profile.blue() >= 0.10) {
            return SignCategory.MANDATORY;
        }
        return SignCategory.INFORMATORY;
    }

    private void apply(TrafficSign sign, SignRequest request) {
        sign.setName(request.name().trim());
        sign.setCategory(request.category());
        sign.setMeaning(request.meaning().trim());
        sign.setImageUrl(trimToNull(request.imageUrl()));
        sign.setRule(request.ruleId() == null ? null
                : ruleRepository.findById(request.ruleId())
                        .orElseThrow(() -> new ResourceNotFoundException("Related rule not found")));
    }

    private SignResponse toResponse(TrafficSign sign) {
        TrafficRule rule = sign.getRule();
        return new SignResponse(
                sign.getId(),
                sign.getName(),
                sign.getCategory().name(),
                sign.getMeaning(),
                sign.getImageUrl(),
                rule == null ? null : rule.getId(),
                rule == null ? null : rule.getSectionNo(),
                rule == null ? null : rule.getTitle()
        );
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String safeToken(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private record ColourProfile(double red, double yellow, double blue) {
        double dominantRatio() {
            return Math.max(red, Math.max(yellow, blue));
        }
    }
}
