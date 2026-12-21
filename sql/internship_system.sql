-- MySQL 8.0.16+ / InnoDB. Select an empty database before running this file.
-- No DROP, USE, credentials or demo accounts. Run once, stop on errors.
-- Store timestamps in UTC. Deadline dates use the Asia/Shanghai business day.
SET NAMES utf8mb4;

CREATE TABLE sys_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(64) NOT NULL,
    password_hash VARCHAR(255) NOT NULL COMMENT 'Only store password hashes',
    real_name VARCHAR(64),
    phone VARCHAR(24),
    avatar VARCHAR(512),
    role ENUM('ADMIN', 'ENTERPRISE', 'STUDENT') NOT NULL DEFAULT 'STUDENT',
    status ENUM('ENABLED', 'DISABLED') NOT NULL DEFAULT 'ENABLED',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    is_deleted TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username),
    KEY ix_user_role (is_deleted, role, status),
    CONSTRAINT ck_user_name CHECK (CHAR_LENGTH(TRIM(username)) > 0),
    CONSTRAINT ck_user_hash CHECK (CHAR_LENGTH(TRIM(password_hash)) > 0),
    CONSTRAINT ck_user_deleted CHECK (is_deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE enterprise_profile (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    company_name VARCHAR(128) NOT NULL,
    industry VARCHAR(64),
    address VARCHAR(255),
    contact_name VARCHAR(64),
    contact_phone VARCHAR(24),
    logo VARCHAR(512),
    introduction TEXT,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_enterprise_user (user_id),
    KEY ix_enterprise_name (company_name),
    CONSTRAINT fk_enterprise_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT ck_company_name CHECK (CHAR_LENGTH(TRIM(company_name)) > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE job_category (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(64) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    status ENUM('ENABLED', 'DISABLED') NOT NULL DEFAULT 'ENABLED',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    is_deleted TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_name (name),
    CONSTRAINT ck_category_name CHECK (CHAR_LENGTH(TRIM(name)) > 0),
    CONSTRAINT ck_category_deleted CHECK (is_deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Drafts may be incomplete. The company is the owner, even for admin-created jobs.
CREATE TABLE internship_job (
    id BIGINT NOT NULL AUTO_INCREMENT,
    enterprise_id BIGINT NOT NULL,
    category_id BIGINT,
    title VARCHAR(128) NOT NULL,
    city VARCHAR(64),
    salary_min DECIMAL(10,2) COMMENT 'CNY per day, NULL pair means negotiable',
    salary_max DECIMAL(10,2),
    education VARCHAR(64),
    major VARCHAR(128),
    work_type VARCHAR(32),
    cover_url VARCHAR(512),
    description TEXT,
    requirements TEXT,
    benefits TEXT,
    deadline DATE,
    status ENUM('DRAFT','PENDING','PUBLISHED','REJECTED','OFFLINE') NOT NULL DEFAULT 'DRAFT',
    audit_comment VARCHAR(500),
    published_at DATETIME(3),
    view_count BIGINT UNSIGNED NOT NULL DEFAULT 0,
    version INT UNSIGNED NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    is_deleted TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY ix_job_feed (status, is_deleted, published_at DESC, id DESC),
    KEY ix_job_owner (enterprise_id, is_deleted, status, updated_at),
    KEY ix_job_category (category_id, status, is_deleted, published_at),
    KEY ix_job_city (city, status, is_deleted, published_at),
    CONSTRAINT fk_job_enterprise FOREIGN KEY (enterprise_id) REFERENCES enterprise_profile (id),
    CONSTRAINT fk_job_category FOREIGN KEY (category_id) REFERENCES job_category (id),
    CONSTRAINT ck_job_title CHECK (CHAR_LENGTH(TRIM(title)) > 0),
    CONSTRAINT ck_job_salary CHECK (
        (salary_min IS NULL AND salary_max IS NULL) OR
        (salary_min IS NOT NULL AND salary_max IS NOT NULL
         AND salary_min >= 0 AND salary_max >= salary_min)
    ),
    CONSTRAINT ck_job_ready CHECK (
        status NOT IN ('PENDING','PUBLISHED') OR
        (category_id IS NOT NULL AND deadline IS NOT NULL
         AND CHAR_LENGTH(TRIM(COALESCE(city, ''))) > 0
         AND CHAR_LENGTH(TRIM(COALESCE(description, ''))) > 0
         AND CHAR_LENGTH(TRIM(COALESCE(requirements, ''))) > 0)
    ),
    CONSTRAINT ck_job_publish CHECK (status <> 'PUBLISHED' OR published_at IS NOT NULL),
    CONSTRAINT ck_job_reject CHECK (
        status <> 'REJECTED' OR CHAR_LENGTH(TRIM(COALESCE(audit_comment, ''))) > 0
    ),
    CONSTRAINT ck_job_deleted CHECK (is_deleted = 0 OR
        (is_deleted = 1 AND status IN ('DRAFT', 'REJECTED', 'OFFLINE')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Unfavorite physically removes this association. A later favorite can reuse the pair.
CREATE TABLE job_favorite (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_favorite_pair (student_id, job_id),
    KEY ix_favorite_list (student_id, created_at DESC, id DESC),
    KEY ix_favorite_job (job_id),
    CONSTRAINT fk_favorite_student FOREIGN KEY (student_id) REFERENCES sys_user (id),
    CONSTRAINT fk_favorite_job FOREIGN KEY (job_id) REFERENCES internship_job (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Enterprise ownership is derived from the job. Resubmit by updating a WITHDRAWN row.
CREATE TABLE job_application (
    id BIGINT NOT NULL AUTO_INCREMENT,
    job_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    contact_phone VARCHAR(24) NOT NULL,
    self_introduction VARCHAR(2000) NOT NULL,
    status ENUM('PENDING','REVIEWING','ACCEPTED','REJECTED','WITHDRAWN') NOT NULL DEFAULT 'PENDING',
    enterprise_remark VARCHAR(500) COMMENT 'Private enterprise note',
    version INT UNSIGNED NOT NULL DEFAULT 0,
    submitted_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_application_pair (student_id, job_id),
    KEY ix_application_inbox (job_id, status, submitted_at DESC, id DESC),
    KEY ix_application_student (student_id, submitted_at DESC, id DESC),
    CONSTRAINT fk_application_student FOREIGN KEY (student_id) REFERENCES sys_user (id),
    CONSTRAINT fk_application_job FOREIGN KEY (job_id) REFERENCES internship_job (id),
    CONSTRAINT ck_application_phone CHECK (CHAR_LENGTH(TRIM(contact_phone)) > 0),
    CONSTRAINT ck_application_intro CHECK (CHAR_LENGTH(TRIM(self_introduction)) > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Write state changes and their audit events in one transaction. No request bodies or tokens.
CREATE TABLE operation_log (
    id BIGINT NOT NULL AUTO_INCREMENT,
    actor_id BIGINT NOT NULL,
    action VARCHAR(48) NOT NULL,
    target_type VARCHAR(32) NOT NULL,
    target_id BIGINT NOT NULL,
    from_status VARCHAR(32),
    to_status VARCHAR(32),
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY ix_log_target (target_type, target_id, created_at, id),
    KEY ix_log_actor (actor_id, created_at),
    CONSTRAINT fk_log_actor FOREIGN KEY (actor_id) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
