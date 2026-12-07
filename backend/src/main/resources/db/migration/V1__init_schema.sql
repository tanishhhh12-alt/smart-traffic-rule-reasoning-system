-- STRRS initial schema (MySQL 8, InnoDB, utf8mb4)
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS roles (
    id   TINYINT      NOT NULL AUTO_INCREMENT,
    name VARCHAR(20)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_roles_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS users (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    name               VARCHAR(100) NOT NULL,
    email              VARCHAR(150) NOT NULL,
    password_hash      VARCHAR(100) NOT NULL,
    role_id            TINYINT      NOT NULL,
    is_active          BOOLEAN      NOT NULL DEFAULT TRUE,
    preferred_language VARCHAR(10)  DEFAULT 'en',
    created_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_users_email (email),
    KEY idx_users_role (role_id),
    CONSTRAINT fk_users_role FOREIGN KEY (role_id) REFERENCES roles (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS traffic_rules (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    act_name       VARCHAR(150) NOT NULL,
    section_no     VARCHAR(30)  NOT NULL,
    title          VARCHAR(255) NOT NULL,
    description    TEXT         NOT NULL,
    legal_text     TEXT,
    category       VARCHAR(60)  NOT NULL,
    jurisdiction   VARCHAR(60)  NOT NULL DEFAULT 'India',
    keywords       VARCHAR(500),
    exceptions     TEXT,
    source_url     VARCHAR(300),
    effective_from DATE,
    is_active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_rule (act_name, section_no, jurisdiction),
    KEY idx_rules_category (category),
    KEY idx_rules_active (is_active),
    FULLTEXT KEY ft_rules (title, description, keywords)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS violations (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    rule_id     BIGINT       NOT NULL,
    name        VARCHAR(150) NOT NULL,
    description TEXT,
    severity    ENUM ('MINOR', 'MODERATE', 'SERIOUS') NOT NULL DEFAULT 'MODERATE',
    PRIMARY KEY (id),
    KEY idx_violations_rule (rule_id),
    CONSTRAINT fk_violation_rule FOREIGN KEY (rule_id) REFERENCES traffic_rules (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS penalties (
    id                 BIGINT        NOT NULL AUTO_INCREMENT,
    violation_id       BIGINT        NOT NULL,
    vehicle_type       VARCHAR(40)   NOT NULL DEFAULT 'ALL',
    first_offence_fine DECIMAL(10, 2),
    repeat_offence_fine DECIMAL(10, 2),
    imprisonment       VARCHAR(100),
    licence_action     VARCHAR(150),
    notes              VARCHAR(255),
    PRIMARY KEY (id),
    KEY idx_penalties_violation (violation_id),
    KEY idx_penalties_vehicle (vehicle_type),
    CONSTRAINT fk_penalty_violation FOREIGN KEY (violation_id) REFERENCES violations (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS traffic_signs (
    id       BIGINT       NOT NULL AUTO_INCREMENT,
    rule_id  BIGINT       NULL,
    name     VARCHAR(120) NOT NULL,
    category ENUM ('MANDATORY', 'CAUTIONARY', 'INFORMATORY') NOT NULL,
    meaning  VARCHAR(500) NOT NULL,
    image_url VARCHAR(300),
    PRIMARY KEY (id),
    KEY idx_signs_rule (rule_id),
    CONSTRAINT fk_sign_rule FOREIGN KEY (rule_id) REFERENCES traffic_rules (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS ai_query_history (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    user_id          BIGINT       NOT NULL,
    scenario_text    TEXT         NOT NULL,
    response_json    JSON         NOT NULL,
    verdict          ENUM ('LEGAL', 'ILLEGAL', 'CONDITIONAL', 'UNCERTAIN') NOT NULL,
    confidence_score DECIMAL(5, 2) NOT NULL,
    model_name       VARCHAR(60),
    latency_ms       INT,
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_history_user_time (user_id, created_at),
    KEY idx_history_verdict (verdict),
    CONSTRAINT fk_history_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS query_rule_map (
    query_id        BIGINT        NOT NULL,
    rule_id         BIGINT        NOT NULL,
    relevance_score DECIMAL(5, 2),
    PRIMARY KEY (query_id, rule_id),
    KEY idx_qrm_rule (rule_id),
    CONSTRAINT fk_qrm_query FOREIGN KEY (query_id) REFERENCES ai_query_history (id) ON DELETE CASCADE,
    CONSTRAINT fk_qrm_rule FOREIGN KEY (rule_id) REFERENCES traffic_rules (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS feedback (
    id         BIGINT        NOT NULL AUTO_INCREMENT,
    user_id    BIGINT        NOT NULL,
    query_id   BIGINT        NULL,
    rating     TINYINT       NOT NULL,
    is_helpful BOOLEAN,
    comment    VARCHAR(1000),
    created_at TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_feedback_user (user_id),
    KEY idx_feedback_query (query_id),
    CONSTRAINT fk_feedback_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_feedback_query FOREIGN KEY (query_id) REFERENCES ai_query_history (id) ON DELETE SET NULL,
    CONSTRAINT chk_feedback_rating CHECK (rating BETWEEN 1 AND 5)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS reports (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    user_id        BIGINT        NOT NULL,
    rule_id        BIGINT        NULL,
    report_type    ENUM ('INCORRECT_RULE', 'OUTDATED_PENALTY', 'BUG', 'OTHER') NOT NULL,
    description    VARCHAR(1000) NOT NULL,
    status         ENUM ('OPEN', 'IN_REVIEW', 'RESOLVED', 'REJECTED') NOT NULL DEFAULT 'OPEN',
    admin_response VARCHAR(1000),
    created_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_reports_user (user_id),
    KEY idx_reports_rule (rule_id),
    KEY idx_reports_status (status),
    CONSTRAINT fk_report_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_report_rule FOREIGN KEY (rule_id) REFERENCES traffic_rules (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS admin_audit_log (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    admin_id   BIGINT       NOT NULL,
    action     VARCHAR(60)  NOT NULL,
    entity     VARCHAR(60)  NOT NULL,
    entity_id  BIGINT,
    details    JSON,
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_audit_admin (admin_id),
    KEY idx_audit_time (created_at),
    CONSTRAINT fk_audit_admin FOREIGN KEY (admin_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
