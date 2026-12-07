-- EITMS proposed v2 fresh schema.
-- Target: MySQL 8.0.46, InnoDB, utf8mb4. This script has not been executed.
-- Stored DATETIME(6) values are UTC by application/session convention.
-- This is non-destructive: it never drops or replaces an existing database/table.

CREATE DATABASE IF NOT EXISTS eitms_v2_validation
    CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE eitms_v2_validation;
SET time_zone = '+00:00';

CREATE TABLE departments (
    department_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    department_code VARCHAR(32) NOT NULL,
    department_name VARCHAR(120) NOT NULL,
    description VARCHAR(500) NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (department_id),
    UNIQUE KEY uq_departments_code (department_code),
    UNIQUE KEY uq_departments_name (department_name),
    KEY idx_departments_active_name (is_active, department_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE users (
    user_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    home_department_id BIGINT UNSIGNED NULL,
    employee_code VARCHAR(40) NULL,
    full_name VARCHAR(160) NOT NULL,
    email VARCHAR(254) NOT NULL,
    password_hash VARCHAR(255) NULL,
    account_status ENUM('INVITED','ACTIVE','SUSPENDED','DISABLED')
        NOT NULL DEFAULT 'INVITED',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id),
    UNIQUE KEY uq_users_employee_code (employee_code),
    UNIQUE KEY uq_users_email (email),
    KEY idx_users_home_department_status (home_department_id, account_status),
    CONSTRAINT fk_users_home_department FOREIGN KEY (home_department_id)
        REFERENCES departments (department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE roles (
    role_code VARCHAR(24) NOT NULL,
    role_name VARCHAR(80) NOT NULL,
    description VARCHAR(500) NULL,
    is_primary_role BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (role_code),
    UNIQUE KEY uq_roles_name (role_name),
    CONSTRAINT chk_roles_primary_codes CHECK (
        (role_code IN ('ADMIN','HOD','EMPLOYEE','TECHNICIAN')
            AND is_primary_role = TRUE)
        OR is_primary_role = FALSE
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE permissions (
    permission_code VARCHAR(64) NOT NULL,
    description VARCHAR(500) NOT NULL,
    PRIMARY KEY (permission_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE user_role_assignments (
    role_assignment_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id BIGINT UNSIGNED NOT NULL,
    role_code VARCHAR(24) NOT NULL,
    scope_type ENUM('ORGANIZATION','DEPARTMENT') NOT NULL,
    department_id BIGINT UNSIGNED NULL,
    assigned_by_user_id BIGINT UNSIGNED NULL,
    assigned_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    valid_until DATETIME(6) NULL,
    revoked_at DATETIME(6) NULL,
    revoked_by_user_id BIGINT UNSIGNED NULL,
    change_reason VARCHAR(1000) NULL,
    active_scope_department_key BIGINT UNSIGNED
        GENERATED ALWAYS AS (
            CASE WHEN revoked_at IS NULL THEN COALESCE(department_id, 0)
                 ELSE NULL END
        ) STORED,
    active_hod_department_key BIGINT UNSIGNED
        GENERATED ALWAYS AS (
            CASE WHEN role_code = 'HOD'
                       AND scope_type = 'DEPARTMENT'
                       AND revoked_at IS NULL
                 THEN department_id ELSE NULL END
        ) STORED,
    PRIMARY KEY (role_assignment_id),
    UNIQUE KEY uq_user_role_active_scope
        (user_id, role_code, scope_type, active_scope_department_key),
    UNIQUE KEY uq_one_active_hod_per_department (active_hod_department_key),
    UNIQUE KEY uq_role_assignment_actor (role_assignment_id, user_id),
    KEY idx_role_assignments_user_scope (user_id, scope_type, department_id, revoked_at),
    KEY idx_role_assignments_department_role (department_id, role_code, revoked_at),
    CONSTRAINT chk_role_assignment_scope CHECK (
        (scope_type = 'ORGANIZATION' AND department_id IS NULL)
        OR (scope_type = 'DEPARTMENT' AND department_id IS NOT NULL)
    ),
    CONSTRAINT chk_role_assignment_validity CHECK (
        valid_until IS NULL OR valid_until > assigned_at
    ),
    CONSTRAINT chk_role_assignment_revocation CHECK (
        revoked_at IS NULL OR revoked_at >= assigned_at
    ),
    CONSTRAINT fk_role_assignment_user FOREIGN KEY (user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_role_assignment_role FOREIGN KEY (role_code)
        REFERENCES roles (role_code) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_role_assignment_department FOREIGN KEY (department_id)
        REFERENCES departments (department_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_role_assignment_grantor FOREIGN KEY (assigned_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_role_assignment_revoker FOREIGN KEY (revoked_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE permission_grants (
    permission_grant_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id BIGINT UNSIGNED NOT NULL,
    permission_code VARCHAR(64) NOT NULL,
    scope_type ENUM('ORGANIZATION','DEPARTMENT') NOT NULL,
    department_id BIGINT UNSIGNED NULL,
    granted_by_user_id BIGINT UNSIGNED NULL,
    granted_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    valid_until DATETIME(6) NULL,
    revoked_at DATETIME(6) NULL,
    revoked_by_user_id BIGINT UNSIGNED NULL,
    grant_reason VARCHAR(1000) NULL,
    active_scope_department_key BIGINT UNSIGNED
        GENERATED ALWAYS AS (
            CASE WHEN revoked_at IS NULL THEN COALESCE(department_id, 0)
                 ELSE NULL END
        ) STORED,
    PRIMARY KEY (permission_grant_id),
    UNIQUE KEY uq_permission_grant_active_scope
        (user_id, permission_code, scope_type, active_scope_department_key),
    UNIQUE KEY uq_permission_grant_actor (permission_grant_id, user_id),
    KEY idx_permission_grants_scope
        (permission_code, scope_type, department_id, revoked_at),
    CONSTRAINT chk_permission_grant_scope CHECK (
        (scope_type = 'ORGANIZATION' AND department_id IS NULL)
        OR (scope_type = 'DEPARTMENT' AND department_id IS NOT NULL)
    ),
    CONSTRAINT chk_permission_grant_validity CHECK (
        valid_until IS NULL OR valid_until > granted_at
    ),
    CONSTRAINT chk_permission_grant_revocation CHECK (
        revoked_at IS NULL OR revoked_at >= granted_at
    ),
    CONSTRAINT fk_permission_grant_user FOREIGN KEY (user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_permission_grant_permission FOREIGN KEY (permission_code)
        REFERENCES permissions (permission_code) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_permission_grant_department FOREIGN KEY (department_id)
        REFERENCES departments (department_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_permission_grant_grantor FOREIGN KEY (granted_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_permission_grant_revoker FOREIGN KEY (revoked_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_request_types (
    request_type_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    type_code VARCHAR(40) NOT NULL,
    type_name VARCHAR(100) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (request_type_id),
    UNIQUE KEY uq_request_types_code (type_code),
    UNIQUE KEY uq_request_types_name (type_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_categories (
    category_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    category_code VARCHAR(40) NOT NULL,
    category_name VARCHAR(120) NOT NULL,
    description VARCHAR(500) NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (category_id),
    UNIQUE KEY uq_ticket_categories_code (category_code),
    UNIQUE KEY uq_ticket_categories_name (category_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_classifications (
    classification_code VARCHAR(16) NOT NULL,
    classification_name VARCHAR(40) NOT NULL,
    PRIMARY KEY (classification_code),
    UNIQUE KEY uq_classification_name (classification_name),
    CONSTRAINT chk_classification_code CHECK (
        classification_code IN ('ROUTINE','MAJOR','CRITICAL')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_priorities (
    priority_code CHAR(2) NOT NULL,
    priority_rank TINYINT UNSIGNED NOT NULL,
    priority_name VARCHAR(40) NOT NULL,
    PRIMARY KEY (priority_code),
    UNIQUE KEY uq_priority_rank (priority_rank),
    UNIQUE KEY uq_priority_name (priority_name),
    CONSTRAINT chk_priority_values CHECK (
        (priority_code = 'P1' AND priority_rank = 1)
        OR (priority_code = 'P2' AND priority_rank = 2)
        OR (priority_code = 'P3' AND priority_rank = 3)
        OR (priority_code = 'P4' AND priority_rank = 4)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sla_policy_versions (
    sla_policy_version_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    policy_code VARCHAR(48) NOT NULL,
    version_number INT UNSIGNED NOT NULL,
    description VARCHAR(500) NULL,
    clock_start_event VARCHAR(64) NULL,
    is_demonstration BOOLEAN NOT NULL DEFAULT FALSE,
    effective_from DATETIME(6) NULL,
    effective_until DATETIME(6) NULL,
    created_by_user_id BIGINT UNSIGNED NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (sla_policy_version_id),
    UNIQUE KEY uq_sla_policy_version (policy_code, version_number),
    KEY idx_sla_policy_effective (policy_code, effective_from, effective_until),
    CONSTRAINT chk_sla_policy_period CHECK (
        effective_until IS NULL OR effective_from IS NULL
        OR effective_until > effective_from
    ),
    CONSTRAINT fk_sla_policy_creator FOREIGN KEY (created_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sla_policy_targets (
    sla_target_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sla_policy_version_id BIGINT UNSIGNED NOT NULL,
    request_type_id BIGINT UNSIGNED NOT NULL,
    priority_code CHAR(2) NOT NULL,
    target_seconds INT UNSIGNED NOT NULL,
    PRIMARY KEY (sla_target_id),
    UNIQUE KEY uq_sla_target_rule
        (sla_policy_version_id, request_type_id, priority_code),
    UNIQUE KEY uq_sla_target_snapshot_reference
        (sla_target_id, sla_policy_version_id, request_type_id, priority_code, target_seconds),
    CONSTRAINT chk_sla_target_positive CHECK (target_seconds > 0),
    CONSTRAINT fk_sla_target_policy FOREIGN KEY (sla_policy_version_id)
        REFERENCES sla_policy_versions (sla_policy_version_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_sla_target_request_type FOREIGN KEY (request_type_id)
        REFERENCES ticket_request_types (request_type_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_sla_target_priority FOREIGN KEY (priority_code)
        REFERENCES ticket_priorities (priority_code)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE approval_policy_versions (
    approval_policy_version_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    policy_code VARCHAR(48) NOT NULL,
    version_number INT UNSIGNED NOT NULL,
    description VARCHAR(500) NULL,
    effective_from DATETIME(6) NULL,
    effective_until DATETIME(6) NULL,
    created_by_user_id BIGINT UNSIGNED NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (approval_policy_version_id),
    UNIQUE KEY uq_approval_policy_version (policy_code, version_number),
    CONSTRAINT chk_approval_policy_period CHECK (
        effective_until IS NULL OR effective_from IS NULL
        OR effective_until > effective_from
    ),
    CONSTRAINT fk_approval_policy_creator FOREIGN KEY (created_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE approval_policy_stages (
    approval_policy_stage_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    approval_policy_version_id BIGINT UNSIGNED NOT NULL,
    stage_code VARCHAR(48) NOT NULL,
    stage_order SMALLINT UNSIGNED NOT NULL,
    approver_scope ENUM('REQUESTING_HOD','INFORMATION_OWNER_HOD') NOT NULL,
    is_required BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (approval_policy_stage_id),
    UNIQUE KEY uq_approval_policy_stage_code
        (approval_policy_version_id, stage_code),
    UNIQUE KEY uq_approval_policy_stage_order
        (approval_policy_version_id, stage_order),
    CONSTRAINT fk_approval_stage_policy FOREIGN KEY (approval_policy_version_id)
        REFERENCES approval_policy_versions (approval_policy_version_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE physical_document_policy_versions (
    document_policy_version_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    policy_code VARCHAR(48) NOT NULL,
    version_number INT UNSIGNED NOT NULL,
    description VARCHAR(500) NULL,
    effective_from DATETIME(6) NULL,
    effective_until DATETIME(6) NULL,
    created_by_user_id BIGINT UNSIGNED NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (document_policy_version_id),
    UNIQUE KEY uq_document_policy_version (policy_code, version_number),
    CONSTRAINT chk_document_policy_period CHECK (
        effective_until IS NULL OR effective_from IS NULL
        OR effective_until > effective_from
    ),
    CONSTRAINT fk_document_policy_creator FOREIGN KEY (created_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE physical_document_policy_rules (
    document_policy_rule_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    document_policy_version_id BIGINT UNSIGNED NOT NULL,
    request_type_id BIGINT UNSIGNED NOT NULL,
    classification_code VARCHAR(16) NOT NULL,
    physical_document_required BOOLEAN NOT NULL,
    required_hod_signatures TINYINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (document_policy_rule_id),
    UNIQUE KEY uq_document_policy_rule
        (document_policy_version_id, request_type_id, classification_code),
    CONSTRAINT chk_document_rule_signatures CHECK (
        (physical_document_required = FALSE AND required_hod_signatures = 0)
        OR (physical_document_required = TRUE AND required_hod_signatures > 0)
    ),
    CONSTRAINT fk_document_rule_version FOREIGN KEY (document_policy_version_id)
        REFERENCES physical_document_policy_versions (document_policy_version_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_document_rule_type FOREIGN KEY (request_type_id)
        REFERENCES ticket_request_types (request_type_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_document_rule_classification FOREIGN KEY (classification_code)
        REFERENCES ticket_classifications (classification_code)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE physical_form_templates (
    form_template_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    template_code VARCHAR(48) NOT NULL,
    template_name VARCHAR(120) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (form_template_id),
    UNIQUE KEY uq_form_template_code (template_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE physical_form_template_versions (
    form_template_version_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    form_template_id BIGINT UNSIGNED NOT NULL,
    version_number INT UNSIGNED NOT NULL,
    template_storage_key VARCHAR(512) NOT NULL,
    sha256_hex CHAR(64) NOT NULL,
    created_by_user_id BIGINT UNSIGNED NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (form_template_version_id),
    UNIQUE KEY uq_form_template_version (form_template_id, version_number),
    UNIQUE KEY uq_template_version_reference
        (form_template_version_id, form_template_id),
    CONSTRAINT chk_form_template_hash CHECK (CHAR_LENGTH(sha256_hex) = 64),
    CONSTRAINT fk_form_template_version_template FOREIGN KEY (form_template_id)
        REFERENCES physical_form_templates (form_template_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_form_template_version_creator FOREIGN KEY (created_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE tickets (
    ticket_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_number VARCHAR(40) NOT NULL,
    requesting_department_id BIGINT UNSIGNED NOT NULL,
    receiving_department_id BIGINT UNSIGNED NOT NULL,
    requester_user_id BIGINT UNSIGNED NOT NULL,
    request_type_id BIGINT UNSIGNED NOT NULL,
    category_id BIGINT UNSIGNED NOT NULL,
    classification_code VARCHAR(16) NOT NULL,
    priority_code CHAR(2) NOT NULL,
    current_status ENUM(
        'DRAFT','SUBMITTED','PENDING_HOD_APPROVAL','APPROVED','REJECTED',
        'ASSIGNED','IN_PROGRESS','ON_HOLD','RESOLVED','PENDING_VERIFICATION',
        'CLOSED','REOPENED'
    ) NOT NULL DEFAULT 'DRAFT',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    first_submitted_at DATETIME(6) NULL,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (ticket_id),
    UNIQUE KEY uq_tickets_number (ticket_number),
    UNIQUE KEY uq_ticket_receiver_reference
        (ticket_id, receiving_department_id),
    UNIQUE KEY uq_ticket_requesting_department_reference
        (ticket_id, requesting_department_id),
    UNIQUE KEY uq_ticket_sla_identity (ticket_id, request_type_id, priority_code),
    KEY idx_tickets_requesting_status (requesting_department_id, current_status, created_at),
    KEY idx_tickets_receiving_status (receiving_department_id, current_status, created_at),
    KEY idx_tickets_priority_status (priority_code, current_status, created_at),
    KEY idx_tickets_requester (requester_user_id, created_at),
    CONSTRAINT chk_ticket_first_submission CHECK (
        current_status = 'DRAFT' OR first_submitted_at IS NOT NULL
    ),
    CONSTRAINT fk_tickets_requesting_department FOREIGN KEY (requesting_department_id)
        REFERENCES departments (department_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_tickets_receiving_department FOREIGN KEY (receiving_department_id)
        REFERENCES departments (department_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_tickets_requester FOREIGN KEY (requester_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_tickets_request_type FOREIGN KEY (request_type_id)
        REFERENCES ticket_request_types (request_type_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_tickets_category FOREIGN KEY (category_id)
        REFERENCES ticket_categories (category_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_tickets_classification FOREIGN KEY (classification_code)
        REFERENCES ticket_classifications (classification_code)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_tickets_priority FOREIGN KEY (priority_code)
        REFERENCES ticket_priorities (priority_code)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_revisions (
    ticket_revision_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    revision_number INT UNSIGNED NOT NULL,
    revision_kind ENUM('INITIAL','RESUBMISSION','AMENDMENT') NOT NULL,
    subject VARCHAR(200) NOT NULL,
    description MEDIUMTEXT NOT NULL,
    justification MEDIUMTEXT NULL,
    impact_summary MEDIUMTEXT NULL,
    created_by_user_id BIGINT UNSIGNED NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    submitted_at DATETIME(6) NULL,
    PRIMARY KEY (ticket_revision_id),
    UNIQUE KEY uq_ticket_revision_number (ticket_id, revision_number),
    UNIQUE KEY uq_revision_ticket_reference (ticket_revision_id, ticket_id),
    KEY idx_ticket_revisions_submitted (ticket_id, submitted_at),
    CONSTRAINT chk_revision_number CHECK (revision_number > 0),
    CONSTRAINT fk_revision_ticket FOREIGN KEY (ticket_id)
        REFERENCES tickets (ticket_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_revision_creator FOREIGN KEY (created_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_department_owners (
    owner_participant_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    department_id BIGINT UNSIGNED NOT NULL,
    owner_reason VARCHAR(1000) NULL,
    approval_required BOOLEAN NOT NULL DEFAULT TRUE,
    added_by_user_id BIGINT UNSIGNED NOT NULL,
    added_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (owner_participant_id),
    UNIQUE KEY uq_ticket_owner_department (ticket_id, department_id),
    UNIQUE KEY uq_ticket_owner_reference (ticket_id, owner_participant_id),
    UNIQUE KEY uq_ticket_owner_stage_reference
        (ticket_id, owner_participant_id, department_id),
    KEY idx_owner_department_ticket (department_id, ticket_id),
    CONSTRAINT fk_owner_ticket FOREIGN KEY (ticket_id)
        REFERENCES tickets (ticket_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_owner_department FOREIGN KEY (department_id)
        REFERENCES departments (department_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_owner_added_by FOREIGN KEY (added_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_sla_snapshots (
    sla_snapshot_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    sla_policy_version_id BIGINT UNSIGNED NOT NULL,
    sla_target_id BIGINT UNSIGNED NOT NULL,
    request_type_id BIGINT UNSIGNED NOT NULL,
    priority_code CHAR(2) NOT NULL,
    target_seconds INT UNSIGNED NOT NULL,
    clock_start_event_snapshot VARCHAR(64) NULL,
    captured_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    captured_by_user_id BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (sla_snapshot_id),
    UNIQUE KEY uq_initial_sla_snapshot_ticket (ticket_id),
    UNIQUE KEY uq_sla_snapshot_ticket_pair (sla_snapshot_id, ticket_id),
    CONSTRAINT chk_snapshot_target CHECK (target_seconds > 0),
    CONSTRAINT fk_sla_snapshot_ticket_identity
        FOREIGN KEY (ticket_id, request_type_id, priority_code)
        REFERENCES tickets (ticket_id, request_type_id, priority_code)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_sla_snapshot_target_rule
        FOREIGN KEY (
            sla_target_id, sla_policy_version_id, request_type_id, priority_code, target_seconds
        )
        REFERENCES sla_policy_targets
            (sla_target_id, sla_policy_version_id, request_type_id, priority_code, target_seconds)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_sla_snapshot_capturer FOREIGN KEY (captured_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_sla_deadlines (
    ticket_id BIGINT UNSIGNED NOT NULL,
    original_base_deadline_at DATETIME(6) NOT NULL,
    effective_deadline_at DATETIME(6) NOT NULL,
    cumulative_adjustment_seconds BIGINT UNSIGNED NOT NULL DEFAULT 0,
    recalculated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (ticket_id),
    KEY idx_sla_deadlines_effective (effective_deadline_at),
    CONSTRAINT chk_sla_deadline_order CHECK (
        effective_deadline_at >= original_base_deadline_at
    ),
    CONSTRAINT fk_sla_deadline_snapshot FOREIGN KEY (ticket_id)
        REFERENCES ticket_sla_snapshots (ticket_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE approval_cycles (
    approval_cycle_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    ticket_revision_id BIGINT UNSIGNED NOT NULL,
    cycle_number INT UNSIGNED NOT NULL,
    approval_policy_version_id BIGINT UNSIGNED NOT NULL,
    cycle_status ENUM('OPEN','APPROVED','REJECTED','SUPERSEDED') NOT NULL DEFAULT 'OPEN',
    opened_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    closed_at DATETIME(6) NULL,
    PRIMARY KEY (approval_cycle_id),
    UNIQUE KEY uq_ticket_approval_cycle (ticket_id, cycle_number),
    UNIQUE KEY uq_approval_cycle_ticket_reference (approval_cycle_id, ticket_id),
    KEY idx_approval_cycles_status (cycle_status, opened_at),
    CONSTRAINT chk_approval_cycle_number CHECK (cycle_number > 0),
    CONSTRAINT chk_approval_cycle_close CHECK (
        (cycle_status = 'OPEN' AND closed_at IS NULL)
        OR (cycle_status <> 'OPEN' AND closed_at IS NOT NULL)
    ),
    CONSTRAINT fk_approval_cycle_revision
        FOREIGN KEY (ticket_revision_id, ticket_id)
        REFERENCES ticket_revisions (ticket_revision_id, ticket_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_approval_cycle_policy FOREIGN KEY (approval_policy_version_id)
        REFERENCES approval_policy_versions (approval_policy_version_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_approval_stages (
    ticket_approval_stage_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    approval_cycle_id BIGINT UNSIGNED NOT NULL,
    ticket_id BIGINT UNSIGNED NOT NULL,
    approval_policy_stage_id BIGINT UNSIGNED NOT NULL,
    owner_participant_id BIGINT UNSIGNED NULL,
    department_id BIGINT UNSIGNED NOT NULL,
    stage_code VARCHAR(48) NOT NULL,
    stage_order SMALLINT UNSIGNED NOT NULL,
    stage_type ENUM('REQUESTING_HOD','INFORMATION_OWNER_HOD') NOT NULL,
    stage_status ENUM('PENDING','APPROVED','REJECTED','NOT_REQUIRED') NOT NULL DEFAULT 'PENDING',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (ticket_approval_stage_id),
    UNIQUE KEY uq_cycle_stage_order (approval_cycle_id, stage_order),
    UNIQUE KEY uq_ticket_approval_stage_reference (ticket_approval_stage_id, ticket_id),
    KEY idx_approval_stage_department_status (department_id, stage_status, stage_order),
    CONSTRAINT chk_owner_stage_link CHECK (
        (stage_type = 'INFORMATION_OWNER_HOD' AND owner_participant_id IS NOT NULL)
        OR (stage_type = 'REQUESTING_HOD' AND owner_participant_id IS NULL)
    ),
    CONSTRAINT fk_ticket_stage_cycle
        FOREIGN KEY (approval_cycle_id, ticket_id)
        REFERENCES approval_cycles (approval_cycle_id, ticket_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ticket_stage_policy_stage FOREIGN KEY (approval_policy_stage_id)
        REFERENCES approval_policy_stages (approval_policy_stage_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ticket_stage_owner
        FOREIGN KEY (ticket_id, owner_participant_id, department_id)
        REFERENCES ticket_department_owners
            (ticket_id, owner_participant_id, department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ticket_stage_department FOREIGN KEY (department_id)
        REFERENCES departments (department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_approval_decisions (
    approval_decision_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_approval_stage_id BIGINT UNSIGNED NOT NULL,
    ticket_id BIGINT UNSIGNED NOT NULL,
    approver_user_id BIGINT UNSIGNED NOT NULL,
    actor_role_assignment_id BIGINT UNSIGNED NULL,
    decision ENUM('APPROVED','REJECTED') NOT NULL,
    decision_remark VARCHAR(2000) NULL,
    decided_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (approval_decision_id),
    UNIQUE KEY uq_decision_ticket_reference (approval_decision_id, ticket_id),
    UNIQUE KEY uq_decision_ticket_stage_reference
        (approval_decision_id, ticket_id, ticket_approval_stage_id),
    KEY idx_approval_decisions_stage_time (ticket_approval_stage_id, decided_at),
    KEY idx_approval_decisions_approver_time (approver_user_id, decided_at),
    CONSTRAINT chk_rejection_remark CHECK (
        decision <> 'REJECTED'
        OR CHAR_LENGTH(TRIM(COALESCE(decision_remark, ''))) > 0
    ),
    CONSTRAINT fk_approval_decision_stage
        FOREIGN KEY (ticket_approval_stage_id, ticket_id)
        REFERENCES ticket_approval_stages (ticket_approval_stage_id, ticket_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_approval_decision_user FOREIGN KEY (approver_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_approval_decision_role_assignment
        FOREIGN KEY (actor_role_assignment_id, approver_user_id)
        REFERENCES user_role_assignments (role_assignment_id, user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_assignments (
    assignment_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    department_id BIGINT UNSIGNED NOT NULL,
    assignee_user_id BIGINT UNSIGNED NOT NULL,
    assignee_role_assignment_id BIGINT UNSIGNED NOT NULL,
    assigned_by_user_id BIGINT UNSIGNED NOT NULL,
    assigning_role_assignment_id BIGINT UNSIGNED NOT NULL,
    assigned_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    ended_at DATETIME(6) NULL,
    assignment_reason VARCHAR(1000) NULL,
    active_ticket_id BIGINT UNSIGNED
        GENERATED ALWAYS AS (
            CASE WHEN ended_at IS NULL THEN ticket_id ELSE NULL END
        ) STORED,
    PRIMARY KEY (assignment_id),
    UNIQUE KEY uq_one_current_assignment_per_ticket (active_ticket_id),
    UNIQUE KEY uq_assignment_ticket_reference (assignment_id, ticket_id),
    KEY idx_assignment_assignee_active (assignee_user_id, ended_at, assigned_at),
    KEY idx_assignment_ticket_history (ticket_id, assigned_at),
    CONSTRAINT chk_assignment_dates CHECK (ended_at IS NULL OR ended_at >= assigned_at),
    CONSTRAINT fk_assignment_ticket_receiver
        FOREIGN KEY (ticket_id, department_id)
        REFERENCES tickets (ticket_id, receiving_department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_assignment_assignee FOREIGN KEY (assignee_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_assignment_assignee_grant
        FOREIGN KEY (assignee_role_assignment_id, assignee_user_id)
        REFERENCES user_role_assignments (role_assignment_id, user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_assignment_assigner FOREIGN KEY (assigned_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_assignment_assigner_grant
        FOREIGN KEY (assigning_role_assignment_id, assigned_by_user_id)
        REFERENCES user_role_assignments (role_assignment_id, user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_assignment_department FOREIGN KEY (department_id)
        REFERENCES departments (department_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_status_history (
    ticket_history_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    actor_user_id BIGINT UNSIGNED NULL,
    event_code VARCHAR(64) NOT NULL,
    previous_status ENUM(
        'DRAFT','SUBMITTED','PENDING_HOD_APPROVAL','APPROVED','REJECTED',
        'ASSIGNED','IN_PROGRESS','ON_HOLD','RESOLVED','PENDING_VERIFICATION',
        'CLOSED','REOPENED'
    ) NULL,
    new_status ENUM(
        'DRAFT','SUBMITTED','PENDING_HOD_APPROVAL','APPROVED','REJECTED',
        'ASSIGNED','IN_PROGRESS','ON_HOLD','RESOLVED','PENDING_VERIFICATION',
        'CLOSED','REOPENED'
    ) NULL,
    reason VARCHAR(2000) NULL,
    event_data JSON NULL,
    happened_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (ticket_history_id),
    KEY idx_ticket_history_ticket_time (ticket_id, happened_at),
    KEY idx_ticket_history_actor_time (actor_user_id, happened_at),
    CONSTRAINT fk_ticket_history_ticket FOREIGN KEY (ticket_id)
        REFERENCES tickets (ticket_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ticket_history_actor FOREIGN KEY (actor_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_resolutions (
    resolution_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    assignment_id BIGINT UNSIGNED NOT NULL,
    resolved_by_user_id BIGINT UNSIGNED NOT NULL,
    resolution_summary MEDIUMTEXT NOT NULL,
    resolved_at DATETIME(6) NOT NULL,
    verification_status ENUM('PENDING','VERIFIED','RETURNED') NOT NULL DEFAULT 'PENDING',
    verified_by_user_id BIGINT UNSIGNED NULL,
    verified_at DATETIME(6) NULL,
    verification_remarks VARCHAR(2000) NULL,
    PRIMARY KEY (resolution_id),
    UNIQUE KEY uq_resolution_ticket_reference (resolution_id, ticket_id),
    KEY idx_resolutions_ticket_time (ticket_id, resolved_at),
    KEY idx_resolutions_verification (verification_status, resolved_at),
    CONSTRAINT chk_resolution_verification CHECK (
        (verification_status = 'PENDING'
            AND verified_by_user_id IS NULL AND verified_at IS NULL)
        OR (verification_status <> 'PENDING'
            AND verified_by_user_id IS NOT NULL AND verified_at IS NOT NULL)
    ),
    CONSTRAINT fk_resolution_assignment
        FOREIGN KEY (assignment_id, ticket_id)
        REFERENCES ticket_assignments (assignment_id, ticket_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_resolution_ticket FOREIGN KEY (ticket_id)
        REFERENCES tickets (ticket_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_resolution_resolver FOREIGN KEY (resolved_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_resolution_verifier FOREIGN KEY (verified_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_comments (
    comment_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    author_user_id BIGINT UNSIGNED NOT NULL,
    visibility ENUM('REQUESTER_VISIBLE','INTERNAL') NOT NULL DEFAULT 'REQUESTER_VISIBLE',
    comment_body MEDIUMTEXT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (comment_id),
    KEY idx_comments_ticket_time (ticket_id, created_at),
    KEY idx_comments_author_time (author_user_id, created_at),
    CONSTRAINT fk_comment_ticket FOREIGN KEY (ticket_id)
        REFERENCES tickets (ticket_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_comment_author FOREIGN KEY (author_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_attachments (
    attachment_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    uploaded_by_user_id BIGINT UNSIGNED NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    storage_key VARCHAR(512) NOT NULL,
    media_type VARCHAR(127) NOT NULL,
    file_size_bytes BIGINT UNSIGNED NOT NULL,
    sha256_hex CHAR(64) NOT NULL,
    uploaded_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (attachment_id),
    UNIQUE KEY uq_attachment_storage_key (storage_key),
    KEY idx_attachments_ticket_time (ticket_id, uploaded_at),
    CONSTRAINT chk_attachment_hash CHECK (CHAR_LENGTH(sha256_hex) = 64),
    CONSTRAINT chk_attachment_size CHECK (file_size_bytes > 0),
    CONSTRAINT fk_attachment_ticket FOREIGN KEY (ticket_id)
        REFERENCES tickets (ticket_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_attachment_uploader FOREIGN KEY (uploaded_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_work_responsibilities (
    responsibility_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    assignment_id BIGINT UNSIGNED NOT NULL,
    responsible_user_id BIGINT UNSIGNED NOT NULL,
    responsibility_title VARCHAR(200) NOT NULL,
    responsibility_details VARCHAR(2000) NULL,
    recorded_by_user_id BIGINT UNSIGNED NOT NULL,
    recorded_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    completed_at DATETIME(6) NULL,
    PRIMARY KEY (responsibility_id),
    UNIQUE KEY uq_responsibility_ticket_user
        (responsibility_id, ticket_id, responsible_user_id),
    KEY idx_responsibility_user_ticket (responsible_user_id, ticket_id),
    KEY idx_responsibility_completion (responsible_user_id, completed_at),
    CONSTRAINT fk_responsibility_assignment
        FOREIGN KEY (assignment_id, ticket_id)
        REFERENCES ticket_assignments (assignment_id, ticket_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_responsibility_user FOREIGN KEY (responsible_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_responsibility_recorder FOREIGN KEY (recorded_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_work_logs (
    work_log_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    responsibility_id BIGINT UNSIGNED NOT NULL,
    contributor_user_id BIGINT UNSIGNED NOT NULL,
    started_at DATETIME(6) NOT NULL,
    ended_at DATETIME(6) NULL,
    work_summary VARCHAR(2000) NOT NULL,
    recorded_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (work_log_id),
    KEY idx_work_log_ticket_time (ticket_id, started_at),
    KEY idx_work_log_contributor_ticket (contributor_user_id, ticket_id),
    CONSTRAINT chk_work_log_times CHECK (ended_at IS NULL OR ended_at >= started_at),
    CONSTRAINT fk_work_log_responsibility
        FOREIGN KEY (responsibility_id, ticket_id, contributor_user_id)
        REFERENCES ticket_work_responsibilities
            (responsibility_id, ticket_id, responsible_user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE user_workload_preferences (
    user_id BIGINT UNSIGNED NOT NULL,
    visibility ENUM('PRIVATE','SUMMARY_ONLY','SUMMARY_AND_SELECTED_TICKETS')
        NOT NULL DEFAULT 'PRIVATE',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id),
    CONSTRAINT fk_workload_preference_user FOREIGN KEY (user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE profile_ticket_selections (
    user_id BIGINT UNSIGNED NOT NULL,
    ticket_id BIGINT UNSIGNED NOT NULL,
    selected_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    selection_expires_at DATETIME(6) NULL,
    PRIMARY KEY (user_id, ticket_id),
    KEY idx_profile_selection_ticket (ticket_id, selection_expires_at),
    CONSTRAINT chk_profile_selection_expiry CHECK (
        selection_expires_at IS NULL OR selection_expires_at > selected_at
    ),
    CONSTRAINT fk_profile_selection_user FOREIGN KEY (user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_profile_selection_ticket FOREIGN KEY (ticket_id)
        REFERENCES tickets (ticket_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_wait_intervals (
    wait_interval_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    wait_type ENUM('APPROVAL','PHYSICAL_DOCUMENT','CLARIFICATION','ON_HOLD','OTHER')
        NOT NULL,
    started_at DATETIME(6) NOT NULL,
    ended_at DATETIME(6) NULL,
    reason VARCHAR(2000) NULL,
    sla_qualifies BOOLEAN NOT NULL DEFAULT FALSE,
    qualification_policy_note VARCHAR(1000) NULL,
    PRIMARY KEY (wait_interval_id),
    KEY idx_wait_ticket_type_time (ticket_id, wait_type, started_at),
    CONSTRAINT chk_wait_interval_dates CHECK (ended_at IS NULL OR ended_at >= started_at),
    CONSTRAINT fk_wait_ticket FOREIGN KEY (ticket_id)
        REFERENCES tickets (ticket_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_interruptions (
    interruption_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    paused_ticket_id BIGINT UNSIGNED NOT NULL,
    higher_priority_ticket_id BIGINT UNSIGNED NOT NULL,
    department_id BIGINT UNSIGNED NOT NULL,
    technician_user_id BIGINT UNSIGNED NOT NULL,
    authorizing_hod_user_id BIGINT UNSIGNED NOT NULL,
    interruption_reason VARCHAR(2000) NOT NULL,
    post_resolution_delay_reason VARCHAR(2000) NULL,
    authorized_at DATETIME(6) NOT NULL,
    interruption_started_at DATETIME(6) NOT NULL,
    higher_priority_resolved_at DATETIME(6) NULL,
    actual_resumption_at DATETIME(6) NULL,
    qualifying_duration_seconds BIGINT UNSIGNED NOT NULL DEFAULT 0,
    interruption_status ENUM('ACTIVE','COMPLETED','CANCELLED') NOT NULL DEFAULT 'ACTIVE',
    sla_adjustment_applied_at DATETIME(6) NULL,
    active_paused_ticket_id BIGINT UNSIGNED
        GENERATED ALWAYS AS (
            CASE WHEN interruption_status = 'ACTIVE' THEN paused_ticket_id ELSE NULL END
        ) STORED,
    active_technician_id BIGINT UNSIGNED
        GENERATED ALWAYS AS (
            CASE WHEN interruption_status = 'ACTIVE' THEN technician_user_id ELSE NULL END
        ) STORED,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (interruption_id),
    UNIQUE KEY uq_one_active_paused_ticket (active_paused_ticket_id),
    UNIQUE KEY uq_one_active_technician_interruption (active_technician_id),
    UNIQUE KEY uq_interruption_paused_ticket (interruption_id, paused_ticket_id),
    KEY idx_interruptions_higher_ticket (higher_priority_ticket_id),
    KEY idx_interruptions_technician_time (technician_user_id, interruption_started_at),
    CONSTRAINT chk_interruption_distinct_tickets CHECK (
        paused_ticket_id <> higher_priority_ticket_id
    ),
    CONSTRAINT chk_interruption_authorized_start CHECK (
        authorized_at <= interruption_started_at
    ),
    CONSTRAINT chk_interruption_resolution_time CHECK (
        higher_priority_resolved_at IS NULL
        OR higher_priority_resolved_at >= interruption_started_at
    ),
    CONSTRAINT chk_interruption_resume_time CHECK (
        actual_resumption_at IS NULL OR actual_resumption_at >= interruption_started_at
    ),
    CONSTRAINT chk_interruption_delay_reason CHECK (
        higher_priority_resolved_at IS NULL OR actual_resumption_at IS NULL
        OR actual_resumption_at <= higher_priority_resolved_at
        OR CHAR_LENGTH(TRIM(COALESCE(post_resolution_delay_reason, ''))) > 0
    ),
    CONSTRAINT chk_interruption_completed CHECK (
        interruption_status <> 'COMPLETED'
        OR (higher_priority_resolved_at IS NOT NULL AND actual_resumption_at IS NOT NULL)
    ),
    CONSTRAINT chk_interruption_duration CHECK (
        interruption_status <> 'COMPLETED'
        OR qualifying_duration_seconds =
            TIMESTAMPDIFF(SECOND, interruption_started_at, actual_resumption_at)
    ),
    CONSTRAINT chk_interruption_cancelled_duration CHECK (
        interruption_status <> 'CANCELLED' OR qualifying_duration_seconds = 0
    ),
    CONSTRAINT chk_interruption_adjustment_state CHECK (
        sla_adjustment_applied_at IS NULL OR interruption_status = 'COMPLETED'
    ),
    CONSTRAINT fk_interruption_paused_ticket
        FOREIGN KEY (paused_ticket_id, department_id)
        REFERENCES tickets (ticket_id, receiving_department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_interruption_higher_ticket
        FOREIGN KEY (higher_priority_ticket_id, department_id)
        REFERENCES tickets (ticket_id, receiving_department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_interruption_technician FOREIGN KEY (technician_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_interruption_authorizer FOREIGN KEY (authorizing_hod_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_interruption_department FOREIGN KEY (department_id)
        REFERENCES departments (department_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_sla_adjustments (
    sla_adjustment_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    interruption_id BIGINT UNSIGNED NULL,
    adjustment_type ENUM('INTERRUPTION','REOPEN_POLICY') NOT NULL,
    idempotency_key CHAR(36) NOT NULL,
    adjustment_seconds BIGINT UNSIGNED NOT NULL,
    adjustment_reason VARCHAR(2000) NOT NULL,
    applied_by_user_id BIGINT UNSIGNED NOT NULL,
    applied_at DATETIME(6) NOT NULL,
    PRIMARY KEY (sla_adjustment_id),
    UNIQUE KEY uq_sla_adjustment_idempotency (idempotency_key),
    UNIQUE KEY uq_one_adjustment_per_interruption (interruption_id),
    KEY idx_sla_adjustment_ticket_time (ticket_id, applied_at),
    CONSTRAINT chk_sla_adjustment_source CHECK (
        (adjustment_type = 'INTERRUPTION' AND interruption_id IS NOT NULL)
        OR (adjustment_type = 'REOPEN_POLICY' AND interruption_id IS NULL)
    ),
    CONSTRAINT chk_sla_adjustment_positive CHECK (adjustment_seconds > 0),
    CONSTRAINT fk_sla_adjustment_deadline FOREIGN KEY (ticket_id)
        REFERENCES ticket_sla_deadlines (ticket_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_sla_adjustment_interruption
        FOREIGN KEY (interruption_id, ticket_id)
        REFERENCES ticket_interruptions (interruption_id, paused_ticket_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_sla_adjustment_actor FOREIGN KEY (applied_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_document_requirements (
    ticket_id BIGINT UNSIGNED NOT NULL,
    document_policy_rule_id BIGINT UNSIGNED NULL,
    physical_document_required BOOLEAN NOT NULL,
    required_hod_signatures TINYINT UNSIGNED NOT NULL DEFAULT 0,
    gate_status ENUM('NOT_REQUIRED','PENDING','SATISFIED') NOT NULL,
    policy_snapshot_json JSON NOT NULL,
    determined_at DATETIME(6) NOT NULL,
    PRIMARY KEY (ticket_id),
    KEY idx_document_gate_status (gate_status, determined_at),
    CONSTRAINT chk_document_gate_requirement CHECK (
        (physical_document_required = FALSE
            AND required_hod_signatures = 0 AND gate_status = 'NOT_REQUIRED')
        OR (physical_document_required = TRUE
            AND required_hod_signatures > 0
            AND gate_status IN ('PENDING','SATISFIED'))
    ),
    CONSTRAINT fk_document_requirement_ticket FOREIGN KEY (ticket_id)
        REFERENCES tickets (ticket_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_document_requirement_rule FOREIGN KEY (document_policy_rule_id)
        REFERENCES physical_document_policy_rules (document_policy_rule_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_physical_forms (
    ticket_physical_form_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    ticket_revision_id BIGINT UNSIGNED NOT NULL,
    form_template_version_id BIGINT UNSIGNED NOT NULL,
    form_version_number INT UNSIGNED NOT NULL,
    storage_key VARCHAR(512) NOT NULL,
    sha256_hex CHAR(64) NOT NULL,
    generated_by_user_id BIGINT UNSIGNED NOT NULL,
    generated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (ticket_physical_form_id),
    UNIQUE KEY uq_ticket_form_version (ticket_id, form_version_number),
    UNIQUE KEY uq_ticket_form_ticket_reference (ticket_physical_form_id, ticket_id),
    UNIQUE KEY uq_ticket_form_storage_key (storage_key),
    CONSTRAINT chk_ticket_form_hash CHECK (CHAR_LENGTH(sha256_hex) = 64),
    CONSTRAINT fk_ticket_form_revision
        FOREIGN KEY (ticket_revision_id, ticket_id)
        REFERENCES ticket_revisions (ticket_revision_id, ticket_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ticket_form_template_version FOREIGN KEY (form_template_version_id)
        REFERENCES physical_form_template_versions (form_template_version_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ticket_form_generator FOREIGN KEY (generated_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ticket_physical_signatures (
    physical_signature_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    ticket_physical_form_id BIGINT UNSIGNED NOT NULL,
    signer_user_id BIGINT UNSIGNED NULL,
    recorded_by_user_id BIGINT UNSIGNED NOT NULL,
    signature_role VARCHAR(48) NOT NULL,
    evidence_type ENUM('SCANNED_SIGNATURE','FORMAL_RECEIPT') NOT NULL,
    evidence_storage_key VARCHAR(512) NULL,
    signed_or_received_at DATETIME(6) NOT NULL,
    recorded_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    remarks VARCHAR(1000) NULL,
    PRIMARY KEY (physical_signature_id),
    UNIQUE KEY uq_signature_ticket_reference (physical_signature_id, ticket_id),
    KEY idx_physical_signatures_form (ticket_physical_form_id, recorded_at),
    CONSTRAINT chk_signature_evidence CHECK (
        (evidence_type = 'SCANNED_SIGNATURE' AND evidence_storage_key IS NOT NULL)
        OR evidence_type = 'FORMAL_RECEIPT'
    ),
    CONSTRAINT fk_signature_form
        FOREIGN KEY (ticket_physical_form_id, ticket_id)
        REFERENCES ticket_physical_forms (ticket_physical_form_id, ticket_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_signature_signer FOREIGN KEY (signer_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_signature_recorder FOREIGN KEY (recorded_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE emergency_authorizations (
    emergency_authorization_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    authorizing_user_id BIGINT UNSIGNED NOT NULL,
    permission_grant_id BIGINT UNSIGNED NOT NULL,
    action_description VARCHAR(2000) NOT NULL,
    justification VARCHAR(2000) NOT NULL,
    authorized_at DATETIME(6) NOT NULL,
    ratification_due_at DATETIME(6) NULL,
    ratification_status ENUM('PENDING','RATIFIED','REJECTED') NOT NULL DEFAULT 'PENDING',
    PRIMARY KEY (emergency_authorization_id),
    UNIQUE KEY uq_emergency_ticket_reference (emergency_authorization_id, ticket_id),
    KEY idx_emergency_ratification_status (ratification_status, ratification_due_at),
    CONSTRAINT fk_emergency_ticket FOREIGN KEY (ticket_id)
        REFERENCES tickets (ticket_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_emergency_authorizer FOREIGN KEY (authorizing_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_emergency_permission_grant
        FOREIGN KEY (permission_grant_id, authorizing_user_id)
        REFERENCES permission_grants (permission_grant_id, user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE emergency_ratifications (
    emergency_ratification_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    emergency_authorization_id BIGINT UNSIGNED NOT NULL,
    ticket_id BIGINT UNSIGNED NOT NULL,
    recorded_by_user_id BIGINT UNSIGNED NOT NULL,
    ratification_outcome ENUM('RATIFIED','REJECTED') NOT NULL,
    ticket_physical_form_id BIGINT UNSIGNED NULL,
    physical_signature_id BIGINT UNSIGNED NULL,
    remarks VARCHAR(2000) NOT NULL,
    recorded_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (emergency_ratification_id),
    KEY idx_emergency_ratification_auth_time
        (emergency_authorization_id, recorded_at),
    CONSTRAINT fk_ratification_authorization
        FOREIGN KEY (emergency_authorization_id, ticket_id)
        REFERENCES emergency_authorizations (emergency_authorization_id, ticket_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ratification_recorder FOREIGN KEY (recorded_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ratification_form
        FOREIGN KEY (ticket_physical_form_id, ticket_id)
        REFERENCES ticket_physical_forms (ticket_physical_form_id, ticket_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ratification_signature
        FOREIGN KEY (physical_signature_id, ticket_id)
        REFERENCES ticket_physical_signatures (physical_signature_id, ticket_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE approval_batches (
    approval_batch_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    created_by_user_id BIGINT UNSIGNED NOT NULL,
    department_id BIGINT UNSIGNED NOT NULL,
    batch_status ENUM('PREVIEW','CONFIRMED','PROCESSING','COMPLETED','PARTIAL','FAILED','CANCELLED')
        NOT NULL DEFAULT 'PREVIEW',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    confirmed_by_user_id BIGINT UNSIGNED NULL,
    confirmed_at DATETIME(6) NULL,
    completed_at DATETIME(6) NULL,
    cancelled_at DATETIME(6) NULL,
    cancelled_by_user_id BIGINT UNSIGNED NULL,
    cancellation_reason VARCHAR(1000) NULL,
    common_remark VARCHAR(2000) NULL,
    PRIMARY KEY (approval_batch_id),
    KEY idx_approval_batch_department_time (department_id, created_at),
    CONSTRAINT chk_approval_batch_confirmation CHECK (
        (batch_status IN ('PREVIEW','CANCELLED')
            AND confirmed_at IS NULL AND confirmed_by_user_id IS NULL)
        OR (batch_status NOT IN ('PREVIEW','CANCELLED')
            AND confirmed_at IS NOT NULL AND confirmed_by_user_id IS NOT NULL)
    ),
    CONSTRAINT chk_approval_batch_cancellation CHECK (
        (batch_status = 'CANCELLED' AND cancelled_at IS NOT NULL
            AND cancelled_by_user_id IS NOT NULL)
        OR (batch_status <> 'CANCELLED' AND cancelled_at IS NULL
            AND cancelled_by_user_id IS NULL)
    ),
    CONSTRAINT fk_approval_batch_creator FOREIGN KEY (created_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_approval_batch_confirmer FOREIGN KEY (confirmed_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_approval_batch_department FOREIGN KEY (department_id)
        REFERENCES departments (department_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_approval_batch_canceller FOREIGN KEY (cancelled_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE approval_batch_items (
    approval_batch_item_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    approval_batch_id BIGINT UNSIGNED NOT NULL,
    ticket_id BIGINT UNSIGNED NOT NULL,
    ticket_approval_stage_id BIGINT UNSIGNED NOT NULL,
    selected_ticket_revision_id BIGINT UNSIGNED NOT NULL,
    selected_ticket_status ENUM(
        'DRAFT','SUBMITTED','PENDING_HOD_APPROVAL','APPROVED','REJECTED',
        'ASSIGNED','IN_PROGRESS','ON_HOLD','RESOLVED','PENDING_VERIFICATION',
        'CLOSED','REOPENED'
    ) NOT NULL,
    selected_ticket_updated_at DATETIME(6) NOT NULL,
    selected_priority_code CHAR(2) NOT NULL,
    selected_stage_status ENUM('PENDING','APPROVED','REJECTED','NOT_REQUIRED') NOT NULL,
    selected_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    preview_result ENUM('ELIGIBLE','INELIGIBLE','STALE') NOT NULL,
    preview_reason VARCHAR(2000) NULL,
    previewed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    outcome ENUM('PENDING','SUCCESS','SKIPPED','FAILED') NOT NULL DEFAULT 'PENDING',
    reason VARCHAR(2000) NULL,
    approval_decision_id BIGINT UNSIGNED NULL,
    processed_at DATETIME(6) NULL,
    PRIMARY KEY (approval_batch_item_id),
    UNIQUE KEY uq_batch_ticket_stage
        (approval_batch_id, ticket_id, ticket_approval_stage_id),
    UNIQUE KEY uq_batch_item_decision (approval_decision_id),
    KEY idx_batch_item_outcome (approval_batch_id, outcome),
    CONSTRAINT chk_batch_item_result CHECK (
        (outcome = 'PENDING' AND approval_decision_id IS NULL AND processed_at IS NULL)
        OR (outcome = 'SUCCESS' AND approval_decision_id IS NOT NULL AND processed_at IS NOT NULL)
        OR (outcome IN ('SKIPPED','FAILED') AND reason IS NOT NULL
            AND approval_decision_id IS NULL AND processed_at IS NOT NULL)
    ),
    CONSTRAINT chk_batch_item_preview_reason CHECK (
        (preview_result = 'ELIGIBLE' AND preview_reason IS NULL)
        OR (preview_result IN ('INELIGIBLE','STALE') AND preview_reason IS NOT NULL)
    ),
    CONSTRAINT fk_batch_item_batch FOREIGN KEY (approval_batch_id)
        REFERENCES approval_batches (approval_batch_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_batch_item_stage
        FOREIGN KEY (ticket_approval_stage_id, ticket_id)
        REFERENCES ticket_approval_stages (ticket_approval_stage_id, ticket_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_batch_item_selected_revision
        FOREIGN KEY (selected_ticket_revision_id, ticket_id)
        REFERENCES ticket_revisions (ticket_revision_id, ticket_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_batch_item_selected_priority FOREIGN KEY (selected_priority_code)
        REFERENCES ticket_priorities (priority_code)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_batch_item_decision
        FOREIGN KEY (approval_decision_id, ticket_id, ticket_approval_stage_id)
        REFERENCES ticket_approval_decisions
            (approval_decision_id, ticket_id, ticket_approval_stage_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE notifications (
    notification_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    recipient_user_id BIGINT UNSIGNED NOT NULL,
    ticket_id BIGINT UNSIGNED NULL,
    notification_type VARCHAR(64) NOT NULL,
    title VARCHAR(200) NOT NULL,
    message VARCHAR(2000) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    read_at DATETIME(6) NULL,
    PRIMARY KEY (notification_id),
    KEY idx_notifications_user_read_time (recipient_user_id, read_at, created_at),
    KEY idx_notifications_ticket_time (ticket_id, created_at),
    CONSTRAINT fk_notification_recipient FOREIGN KEY (recipient_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_notification_ticket FOREIGN KEY (ticket_id)
        REFERENCES tickets (ticket_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE export_jobs (
    export_job_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    requested_by_user_id BIGINT UNSIGNED NOT NULL,
    export_scope ENUM('ORGANIZATION','DEPARTMENT','OWN_TICKETS','ASSIGNED_WORK')
        NOT NULL,
    department_id BIGINT UNSIGNED NULL,
    filters JSON NOT NULL,
    export_status ENUM('REQUESTED','RUNNING','SUCCEEDED','FAILED','CANCELLED')
        NOT NULL DEFAULT 'REQUESTED',
    requested_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    completed_at DATETIME(6) NULL,
    result_row_count BIGINT UNSIGNED NULL,
    failure_reason VARCHAR(2000) NULL,
    PRIMARY KEY (export_job_id),
    KEY idx_export_jobs_actor_time (requested_by_user_id, requested_at),
    KEY idx_export_jobs_scope_status (export_scope, export_status, requested_at),
    CONSTRAINT fk_export_job_user FOREIGN KEY (requested_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_export_job_department FOREIGN KEY (department_id)
        REFERENCES departments (department_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE export_audit_events (
    export_audit_event_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    export_job_id BIGINT UNSIGNED NOT NULL,
    actor_user_id BIGINT UNSIGNED NOT NULL,
    event_code VARCHAR(48) NOT NULL,
    outcome VARCHAR(32) NOT NULL,
    event_details JSON NULL,
    happened_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (export_audit_event_id),
    KEY idx_export_audit_job_time (export_job_id, happened_at),
    KEY idx_export_audit_actor_time (actor_user_id, happened_at),
    CONSTRAINT fk_export_audit_job FOREIGN KEY (export_job_id)
        REFERENCES export_jobs (export_job_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_export_audit_actor FOREIGN KEY (actor_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE system_audit_events (
    system_audit_event_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    actor_user_id BIGINT UNSIGNED NULL,
    event_code VARCHAR(64) NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    entity_id BIGINT UNSIGNED NULL,
    previous_value JSON NULL,
    new_value JSON NULL,
    remarks VARCHAR(2000) NULL,
    happened_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (system_audit_event_id),
    KEY idx_system_audit_entity_time (entity_type, entity_id, happened_at),
    KEY idx_system_audit_actor_time (actor_user_id, happened_at),
    CONSTRAINT fk_system_audit_actor FOREIGN KEY (actor_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE system_settings (
    setting_key VARCHAR(100) NOT NULL,
    setting_value JSON NOT NULL,
    description VARCHAR(500) NULL,
    updated_by_user_id BIGINT UNSIGNED NULL,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (setting_key),
    CONSTRAINT fk_system_setting_updater FOREIGN KEY (updated_by_user_id)
        REFERENCES users (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Cross-row/state rules (current HoD, requester eligibility, approver scope,
-- gate completion, complete approval sets and SLA sums) are transactionally
-- validated by the service layer; ordinary CHECK/FK constraints cannot express
-- them safely. Grant application credentials INSERT/SELECT-only access to
-- append-only history/audit tables.

