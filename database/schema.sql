-- EITMS core schema for MySQL 8.0.46.
-- Timestamps use DATETIME(6) and are stored as UTC by application convention.
-- No existing database or table is dropped or replaced by this script.

CREATE DATABASE IF NOT EXISTS eitms_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE eitms_db;
SET time_zone = '+00:00';

CREATE TABLE roles (
    role_code VARCHAR(24) NOT NULL,
    role_name VARCHAR(80) NOT NULL,
    description VARCHAR(255) NULL,
    PRIMARY KEY (role_code),
    CONSTRAINT chk_roles_code CHECK (
        role_code IN ('ADMIN', 'HOD', 'EMPLOYEE', 'TECHNICIAN')
    )
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE departments (
    department_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    department_code VARCHAR(32) NOT NULL,
    department_name VARCHAR(120) NOT NULL,
    description VARCHAR(500) NULL,
    hod_user_id BIGINT UNSIGNED NULL,
    hod_role_code VARCHAR(24) NOT NULL DEFAULT 'HOD',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (department_id),
    UNIQUE KEY uq_departments_code (department_code),
    UNIQUE KEY uq_departments_name (department_name),
    KEY idx_departments_hod (hod_user_id, department_id, hod_role_code),
    CONSTRAINT chk_departments_hod_role CHECK (hod_role_code = 'HOD'),
    CONSTRAINT chk_active_department_has_hod CHECK (
        is_active = FALSE OR hod_user_id IS NOT NULL
    )
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE users (
    user_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    department_id BIGINT UNSIGNED NULL,
    role_code VARCHAR(24) NOT NULL,
    employee_code VARCHAR(32) NULL,
    full_name VARCHAR(160) NOT NULL,
    email VARCHAR(254) NOT NULL,
    password_hash VARCHAR(255) NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id),
    UNIQUE KEY uq_users_employee_code (employee_code),
    UNIQUE KEY uq_users_email (email),
    UNIQUE KEY uq_users_id_department (user_id, department_id),
    UNIQUE KEY uq_users_id_department_role (user_id, department_id, role_code),
    KEY idx_users_department_role_active (department_id, role_code, is_active),
    CONSTRAINT chk_users_department_and_employee_code CHECK (
        (role_code = 'ADMIN' AND department_id IS NULL AND employee_code IS NULL)
        OR
        (role_code IN ('HOD', 'EMPLOYEE', 'TECHNICIAN')
            AND department_id IS NOT NULL
            AND employee_code IS NOT NULL)
    ),
    CONSTRAINT fk_users_department
        FOREIGN KEY (department_id)
        REFERENCES departments (department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_users_role
        FOREIGN KEY (role_code)
        REFERENCES roles (role_code)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

ALTER TABLE departments
    ADD CONSTRAINT fk_departments_hod
        FOREIGN KEY (hod_user_id, department_id, hod_role_code)
        REFERENCES users (user_id, department_id, role_code)
        ON DELETE RESTRICT ON UPDATE RESTRICT;

CREATE TABLE ticket_categories (
    category_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    category_code VARCHAR(40) NOT NULL,
    category_name VARCHAR(120) NOT NULL,
    description VARCHAR(500) NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (category_id),
    UNIQUE KEY uq_ticket_categories_code (category_code),
    UNIQUE KEY uq_ticket_categories_name (category_name),
    KEY idx_ticket_categories_active_name (is_active, category_name)
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE tickets (
    ticket_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_number VARCHAR(40) NOT NULL,
    department_id BIGINT UNSIGNED NOT NULL,
    requester_user_id BIGINT UNSIGNED NOT NULL,
    requester_role_code VARCHAR(24) NOT NULL DEFAULT 'EMPLOYEE',
    category_id BIGINT UNSIGNED NOT NULL,
    title VARCHAR(200) NOT NULL,
    description MEDIUMTEXT NOT NULL,
    status ENUM(
        'DRAFT',
        'SUBMITTED',
        'PENDING_HOD_APPROVAL',
        'APPROVED',
        'REJECTED',
        'ASSIGNED',
        'IN_PROGRESS',
        'ON_HOLD',
        'RESOLVED',
        'PENDING_VERIFICATION',
        'CLOSED'
    ) NOT NULL DEFAULT 'DRAFT',
    priority ENUM('P1', 'P2', 'P3', 'P4') NOT NULL DEFAULT 'P3',
    sla_target_minutes INT UNSIGNED NULL,
    sla_base_deadline_at DATETIME(6) NULL,
    sla_adjustment_seconds BIGINT UNSIGNED NOT NULL DEFAULT 0,
    sla_deadline_at DATETIME(6) NULL,
    resolution_summary MEDIUMTEXT NULL,
    resolved_by_user_id BIGINT UNSIGNED NULL,
    submitted_at DATETIME(6) NULL,
    resolved_at DATETIME(6) NULL,
    closed_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (ticket_id),
    UNIQUE KEY uq_tickets_number (ticket_number),
    UNIQUE KEY uq_tickets_id_department (ticket_id, department_id),
    KEY idx_tickets_department_status_created
        (department_id, status, created_at),
    KEY idx_tickets_department_priority_status
        (department_id, priority, status),
    KEY idx_tickets_sla_deadline_status (sla_deadline_at, status),
    KEY idx_tickets_requester_created (requester_user_id, created_at),
    CONSTRAINT chk_tickets_requester_role CHECK (
        requester_role_code = 'EMPLOYEE'
    ),
    CONSTRAINT chk_tickets_sla_snapshot CHECK (
        (sla_target_minutes IS NULL
            AND sla_base_deadline_at IS NULL
            AND sla_deadline_at IS NULL)
        OR
        (sla_target_minutes IS NOT NULL
            AND sla_target_minutes > 0
            AND sla_base_deadline_at IS NOT NULL
            AND sla_deadline_at IS NOT NULL)
    ),
    CONSTRAINT chk_tickets_sla_adjustment CHECK (
        sla_adjustment_seconds = 0 OR sla_base_deadline_at IS NOT NULL
    ),
    CONSTRAINT fk_tickets_department
        FOREIGN KEY (department_id)
        REFERENCES departments (department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_tickets_requester
        FOREIGN KEY (requester_user_id, department_id, requester_role_code)
        REFERENCES users (user_id, department_id, role_code)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_tickets_category
        FOREIGN KEY (category_id)
        REFERENCES ticket_categories (category_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_tickets_resolved_by
        FOREIGN KEY (resolved_by_user_id, department_id)
        REFERENCES users (user_id, department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE ticket_assignments (
    assignment_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    department_id BIGINT UNSIGNED NOT NULL,
    assignee_user_id BIGINT UNSIGNED NOT NULL,
    assignee_role_code VARCHAR(24) NOT NULL,
    assigned_by_user_id BIGINT UNSIGNED NOT NULL,
    assigned_by_role_code VARCHAR(24) NOT NULL DEFAULT 'HOD',
    assigned_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    unassigned_at DATETIME(6) NULL,
    assignment_note VARCHAR(1000) NULL,
    active_ticket_id BIGINT UNSIGNED
        GENERATED ALWAYS AS (
            CASE WHEN unassigned_at IS NULL THEN ticket_id ELSE NULL END
        ) STORED,
    PRIMARY KEY (assignment_id),
    UNIQUE KEY uq_ticket_assignments_active_ticket (active_ticket_id),
    KEY idx_ticket_assignments_assignee_active
        (assignee_user_id, unassigned_at, assigned_at),
    KEY idx_ticket_assignments_ticket_history (ticket_id, assigned_at),
    CONSTRAINT chk_ticket_assignments_assignee_role CHECK (
        assignee_role_code IN ('EMPLOYEE', 'TECHNICIAN')
    ),
    CONSTRAINT chk_ticket_assignments_assigner_role CHECK (
        assigned_by_role_code = 'HOD'
    ),
    CONSTRAINT chk_ticket_assignments_time CHECK (
        unassigned_at IS NULL OR unassigned_at >= assigned_at
    ),
    CONSTRAINT fk_ticket_assignments_ticket
        FOREIGN KEY (ticket_id, department_id)
        REFERENCES tickets (ticket_id, department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ticket_assignments_assignee
        FOREIGN KEY (assignee_user_id, department_id, assignee_role_code)
        REFERENCES users (user_id, department_id, role_code)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ticket_assignments_assigner
        FOREIGN KEY (assigned_by_user_id, department_id, assigned_by_role_code)
        REFERENCES users (user_id, department_id, role_code)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE ticket_approvals (
    approval_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    department_id BIGINT UNSIGNED NOT NULL,
    approver_user_id BIGINT UNSIGNED NOT NULL,
    approver_role_code VARCHAR(24) NOT NULL DEFAULT 'HOD',
    decision ENUM('APPROVED', 'REJECTED') NOT NULL,
    decision_reason VARCHAR(2000) NULL,
    decided_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (approval_id),
    KEY idx_ticket_approvals_ticket_time (ticket_id, decided_at),
    KEY idx_ticket_approvals_approver_time (approver_user_id, decided_at),
    CONSTRAINT chk_ticket_approvals_approver_role CHECK (
        approver_role_code = 'HOD'
    ),
    CONSTRAINT chk_ticket_approvals_rejection_reason CHECK (
        decision <> 'REJECTED'
        OR CHAR_LENGTH(TRIM(COALESCE(decision_reason, ''))) > 0
    ),
    CONSTRAINT fk_ticket_approvals_ticket
        FOREIGN KEY (ticket_id, department_id)
        REFERENCES tickets (ticket_id, department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ticket_approvals_approver
        FOREIGN KEY (approver_user_id, department_id, approver_role_code)
        REFERENCES users (user_id, department_id, role_code)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE ticket_comments (
    comment_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    department_id BIGINT UNSIGNED NOT NULL,
    author_user_id BIGINT UNSIGNED NOT NULL,
    visibility ENUM('REQUESTER_VISIBLE', 'INTERNAL') NOT NULL
        DEFAULT 'REQUESTER_VISIBLE',
    comment_body MEDIUMTEXT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (comment_id),
    KEY idx_ticket_comments_ticket_time (ticket_id, created_at),
    KEY idx_ticket_comments_author_time (author_user_id, created_at),
    CONSTRAINT fk_ticket_comments_ticket
        FOREIGN KEY (ticket_id, department_id)
        REFERENCES tickets (ticket_id, department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ticket_comments_author
        FOREIGN KEY (author_user_id, department_id)
        REFERENCES users (user_id, department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE ticket_attachments (
    attachment_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    department_id BIGINT UNSIGNED NOT NULL,
    uploaded_by_user_id BIGINT UNSIGNED NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    storage_key VARCHAR(512) NOT NULL,
    content_type VARCHAR(127) NOT NULL,
    file_size_bytes BIGINT UNSIGNED NOT NULL,
    sha256_hex CHAR(64) NOT NULL,
    uploaded_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (attachment_id),
    UNIQUE KEY uq_ticket_attachments_storage_key (storage_key),
    KEY idx_ticket_attachments_ticket_time (ticket_id, uploaded_at),
    CONSTRAINT chk_ticket_attachments_sha256 CHECK (
        CHAR_LENGTH(sha256_hex) = 64
    ),
    CONSTRAINT fk_ticket_attachments_ticket
        FOREIGN KEY (ticket_id, department_id)
        REFERENCES tickets (ticket_id, department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ticket_attachments_uploader
        FOREIGN KEY (uploaded_by_user_id, department_id)
        REFERENCES users (user_id, department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE ticket_history (
    history_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    department_id BIGINT UNSIGNED NOT NULL,
    actor_user_id BIGINT UNSIGNED NULL,
    event_type VARCHAR(64) NOT NULL,
    previous_status ENUM(
        'DRAFT',
        'SUBMITTED',
        'PENDING_HOD_APPROVAL',
        'APPROVED',
        'REJECTED',
        'ASSIGNED',
        'IN_PROGRESS',
        'ON_HOLD',
        'RESOLVED',
        'PENDING_VERIFICATION',
        'CLOSED'
    ) NULL,
    new_status ENUM(
        'DRAFT',
        'SUBMITTED',
        'PENDING_HOD_APPROVAL',
        'APPROVED',
        'REJECTED',
        'ASSIGNED',
        'IN_PROGRESS',
        'ON_HOLD',
        'RESOLVED',
        'PENDING_VERIFICATION',
        'CLOSED'
    ) NULL,
    event_details JSON NULL,
    happened_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (history_id),
    KEY idx_ticket_history_ticket_time (ticket_id, happened_at),
    KEY idx_ticket_history_actor_time (actor_user_id, happened_at),
    CONSTRAINT fk_ticket_history_ticket
        FOREIGN KEY (ticket_id, department_id)
        REFERENCES tickets (ticket_id, department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ticket_history_actor
        FOREIGN KEY (actor_user_id, department_id)
        REFERENCES users (user_id, department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE ticket_interruptions (
    interruption_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    paused_ticket_id BIGINT UNSIGNED NOT NULL,
    higher_priority_ticket_id BIGINT UNSIGNED NOT NULL,
    department_id BIGINT UNSIGNED NOT NULL,
    technician_user_id BIGINT UNSIGNED NOT NULL,
    technician_role_code VARCHAR(24) NOT NULL DEFAULT 'TECHNICIAN',
    authorizing_hod_user_id BIGINT UNSIGNED NOT NULL,
    authorizing_role_code VARCHAR(24) NOT NULL DEFAULT 'HOD',
    interruption_reason VARCHAR(2000) NOT NULL,
    post_resolution_delay_reason VARCHAR(2000) NULL,
    authorized_at DATETIME(6) NOT NULL,
    interruption_started_at DATETIME(6) NOT NULL,
    higher_priority_ticket_resolved_at DATETIME(6) NULL,
    actual_resumption_at DATETIME(6) NULL,
    qualifying_duration_seconds BIGINT UNSIGNED NOT NULL DEFAULT 0,
    sla_adjustment_applied_at DATETIME(6) NULL,
    interruption_status ENUM('ACTIVE', 'COMPLETED', 'CANCELLED')
        NOT NULL DEFAULT 'ACTIVE',
    active_paused_ticket_id BIGINT UNSIGNED
        GENERATED ALWAYS AS (
            CASE
                WHEN interruption_status = 'ACTIVE' THEN paused_ticket_id
                ELSE NULL
            END
        ) STORED,
    active_technician_user_id BIGINT UNSIGNED
        GENERATED ALWAYS AS (
            CASE
                WHEN interruption_status = 'ACTIVE' THEN technician_user_id
                ELSE NULL
            END
        ) STORED,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (interruption_id),
    UNIQUE KEY uq_ticket_interruptions_active_paused
        (active_paused_ticket_id),
    UNIQUE KEY uq_ticket_interruptions_active_technician
        (active_technician_user_id),
    KEY idx_ticket_interruptions_high_ticket (higher_priority_ticket_id),
    KEY idx_ticket_interruptions_technician_time
        (technician_user_id, interruption_started_at),
    CONSTRAINT chk_ticket_interruptions_different_tickets CHECK (
        paused_ticket_id <> higher_priority_ticket_id
    ),
    CONSTRAINT chk_ticket_interruptions_technician_role CHECK (
        technician_role_code = 'TECHNICIAN'
    ),
    CONSTRAINT chk_ticket_interruptions_authorizer_role CHECK (
        authorizing_role_code = 'HOD'
    ),
    CONSTRAINT chk_ticket_interruptions_authorized_start CHECK (
        authorized_at <= interruption_started_at
    ),
    CONSTRAINT chk_ticket_interruptions_resolved_time CHECK (
        higher_priority_ticket_resolved_at IS NULL
        OR higher_priority_ticket_resolved_at >= interruption_started_at
    ),
    CONSTRAINT chk_ticket_interruptions_resume_time CHECK (
        actual_resumption_at IS NULL
        OR actual_resumption_at >= interruption_started_at
    ),
    CONSTRAINT chk_ticket_interruptions_delay_reason CHECK (
        higher_priority_ticket_resolved_at IS NULL
        OR actual_resumption_at IS NULL
        OR actual_resumption_at <= higher_priority_ticket_resolved_at
        OR CHAR_LENGTH(TRIM(COALESCE(post_resolution_delay_reason, ''))) > 0
    ),
    CONSTRAINT chk_ticket_interruptions_completed CHECK (
        interruption_status <> 'COMPLETED'
        OR (
            higher_priority_ticket_resolved_at IS NOT NULL
            AND actual_resumption_at IS NOT NULL
        )
    ),
    CONSTRAINT chk_ticket_interruptions_qualifying_duration CHECK (
        interruption_status <> 'COMPLETED'
        OR qualifying_duration_seconds = TIMESTAMPDIFF(
            SECOND, interruption_started_at, actual_resumption_at
        )
    ),
    CONSTRAINT chk_ticket_interruptions_cancelled_duration CHECK (
        interruption_status <> 'CANCELLED'
        OR qualifying_duration_seconds = 0
    ),
    CONSTRAINT chk_ticket_interruptions_duration_has_resolution CHECK (
        qualifying_duration_seconds = 0
        OR higher_priority_ticket_resolved_at IS NOT NULL
    ),
    CONSTRAINT chk_ticket_interruptions_adjustment_completed CHECK (
        sla_adjustment_applied_at IS NULL
        OR interruption_status = 'COMPLETED'
    ),
    CONSTRAINT fk_ticket_interruptions_paused_ticket
        FOREIGN KEY (paused_ticket_id, department_id)
        REFERENCES tickets (ticket_id, department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ticket_interruptions_priority_ticket
        FOREIGN KEY (higher_priority_ticket_id, department_id)
        REFERENCES tickets (ticket_id, department_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ticket_interruptions_technician
        FOREIGN KEY (technician_user_id, department_id, technician_role_code)
        REFERENCES users (user_id, department_id, role_code)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ticket_interruptions_authorizer
        FOREIGN KEY (authorizing_hod_user_id, department_id, authorizing_role_code)
        REFERENCES users (user_id, department_id, role_code)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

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
    KEY idx_notifications_recipient_read_time
        (recipient_user_id, read_at, created_at),
    KEY idx_notifications_ticket_time (ticket_id, created_at),
    CONSTRAINT fk_notifications_recipient
        FOREIGN KEY (recipient_user_id)
        REFERENCES users (user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_notifications_ticket
        FOREIGN KEY (ticket_id)
        REFERENCES tickets (ticket_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE system_settings (
    setting_key VARCHAR(100) NOT NULL,
    setting_value JSON NOT NULL,
    description VARCHAR(500) NULL,
    updated_by_user_id BIGINT UNSIGNED NULL,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (setting_key),
    KEY idx_system_settings_updated_by (updated_by_user_id),
    CONSTRAINT fk_system_settings_updated_by
        FOREIGN KEY (updated_by_user_id)
        REFERENCES users (user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;
