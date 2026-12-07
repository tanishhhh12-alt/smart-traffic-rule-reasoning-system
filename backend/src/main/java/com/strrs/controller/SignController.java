package com.strrs.controller;

import com.strrs.dto.SignDtos.RecognitionResponse;
import com.strrs.dto.SignDtos.SignRequest;
import com.strrs.dto.SignDtos.SignResponse;
import com.strrs.service.AuditService;
import com.strrs.service.SignService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/signs")
public class SignController {

    private final SignService signService;
    private final AuditService auditService;

    public SignController(SignService signService, AuditService auditService) {
        this.signService = signService;
        this.auditService = auditService;
    }

    @GetMapping
    public ResponseEntity<List<SignResponse>> list() {
        return ResponseEntity.ok(signService.list());
    }

    @GetMapping("/{id}")
    public ResponseEntity<SignResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(signService.get(id));
    }

    @PostMapping(value = "/recognize", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<RecognitionResponse> recognize(@RequestParam("image") MultipartFile image) {
        return ResponseEntity.ok(signService.recognize(image));
    }

    @PostMapping
    public ResponseEntity<SignResponse> create(@Valid @RequestBody SignRequest request) {
        SignResponse created = signService.create(request);
        auditService.log("CREATE_SIGN", "TrafficSign", created.id(), created.name());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<SignResponse> update(@PathVariable Long id,
                                               @Valid @RequestBody SignRequest request) {
        SignResponse updated = signService.update(id, request);
        auditService.log("UPDATE_SIGN", "TrafficSign", id, updated.name());
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        signService.delete(id);
        auditService.log("DELETE_SIGN", "TrafficSign", id, "Sign deleted");
        return ResponseEntity.noContent().build();
    }
}
