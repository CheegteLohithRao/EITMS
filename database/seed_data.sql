-- FICTIONAL DEMONSTRATION DATA ONLY.
-- All names, employee codes, email addresses, ticket content and events are invented.
-- Password hashes are intentionally NULL: these demo accounts are not login-ready.
-- Provision a password hash through a secure setup procedure before enabling access.

USE eitms_db;
SET time_zone = '+00:00';
START TRANSACTION;

INSERT INTO roles (role_code, role_name, description) VALUES
    ('ADMIN', 'Administrator', 'Fictional demo organisation-wide administrator'),
    ('HOD', 'Head of Department', 'Fictional demo department approver and assigner'),
    ('EMPLOYEE', 'Employee', 'Fictional demo requester'),
    ('TECHNICIAN', 'Technician', 'Fictional demo ticket resolver');

INSERT INTO departments (
    department_id,
    department_code,
    department_name,
    description,
    hod_user_id,
    is_active
) VALUES
    (10, 'DEMO-OPS', 'Demo Operations', 'Fictional demonstration department', NULL, FALSE),
    (20, 'DEMO-FIN', 'Demo Finance', 'Fictional demonstration department', NULL, FALSE),
    (30, 'DEMO-IT', 'Demo Technology Services', 'Fictional demonstration department', NULL, FALSE);

INSERT INTO users (
    user_id,
    department_id,
    role_code,
    employee_code,
    full_name,
    email,
    password_hash
) VALUES
    (1, NULL, 'ADMIN', NULL, 'Fictional Demo Administrator',
        'admin@eitms.example.invalid', NULL),
    (101, 10, 'HOD', 'DEMO-OPS-HOD-001', 'Fictional Operations HoD',
        'ops.hod@eitms.example.invalid', NULL),
    (102, 10, 'EMPLOYEE', 'DEMO-OPS-EMP-001', 'Fictional Operations Employee One',
        'ops.employee1@eitms.example.invalid', NULL),
    (103, 10, 'TECHNICIAN', 'DEMO-OPS-TECH-001', 'Fictional Operations Technician',
        'ops.technician@eitms.example.invalid', NULL),
    (104, 10, 'EMPLOYEE', 'DEMO-OPS-EMP-002', 'Fictional Operations Employee Two',
        'ops.employee2@eitms.example.invalid', NULL),
    (201, 20, 'HOD', 'DEMO-FIN-HOD-001', 'Fictional Finance HoD',
        'finance.hod@eitms.example.invalid', NULL),
    (202, 20, 'EMPLOYEE', 'DEMO-FIN-EMP-001', 'Fictional Finance Employee',
        'finance.employee@eitms.example.invalid', NULL),
    (203, 20, 'TECHNICIAN', 'DEMO-FIN-TECH-001', 'Fictional Finance Technician',
        'finance.technician@eitms.example.invalid', NULL),
    (301, 30, 'HOD', 'DEMO-IT-HOD-001', 'Fictional Technology Services HoD',
        'it.hod@eitms.example.invalid', NULL),
    (302, 30, 'EMPLOYEE', 'DEMO-IT-EMP-001', 'Fictional Technology Services Employee',
        'it.employee@eitms.example.invalid', NULL),
    (303, 30, 'TECHNICIAN', 'DEMO-IT-TECH-001', 'Fictional Technology Services Technician',
        'it.technician@eitms.example.invalid', NULL);

UPDATE departments
SET hod_user_id = 101, is_active = TRUE
WHERE department_id = 10;

UPDATE departments
SET hod_user_id = 201, is_active = TRUE
WHERE department_id = 20;

UPDATE departments
SET hod_user_id = 301, is_active = TRUE
WHERE department_id = 30;

INSERT INTO ticket_categories (
    category_id,
    category_code,
    category_name,
    description
) VALUES
    (1, 'DEMO-ACCESS', 'Demo Access and Accounts',
        'Fictional examples of account and access requests'),
    (2, 'DEMO-FACILITIES', 'Demo Facilities',
        'Fictional examples of facilities service requests'),
    (3, 'DEMO-FINANCE-SYSTEMS', 'Demo Finance Systems',
        'Fictional examples of finance system requests'),
    (4, 'DEMO-ENDPOINTS', 'Demo Endpoints',
        'Fictional examples of endpoint support requests');

INSERT INTO tickets (
    ticket_id,
    ticket_number,
    department_id,
    requester_user_id,
    category_id,
    title,
    description,
    status,
    priority,
    sla_target_minutes,
    sla_base_deadline_at,
    sla_adjustment_seconds,
    sla_deadline_at,
    submitted_at,
    resolution_summary,
    resolved_by_user_id,
    resolved_at,
    closed_at
) VALUES
    (1001, 'DEMO-2026-001', 10, 102, 1,
        'Demo draft access request',
        'Fictional draft ticket; not yet submitted for approval.',
        'DRAFT', 'P4', NULL, NULL, 0, NULL, NULL,
        NULL, NULL, NULL, NULL),
    (1002, 'DEMO-2026-002', 10, 104, 2,
        'Demo workstation move request',
        'Fictional submitted ticket awaiting department review.',
        'SUBMITTED', 'P3', 1440,
        DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 23 HOUR), 0,
        DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 23 HOUR),
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 HOUR),
        NULL, NULL, NULL, NULL),
    (1003, 'DEMO-2026-003', 10, 102, 1,
        'Demo access renewal',
        'Fictional request awaiting the Operations HoD decision.',
        'PENDING_HOD_APPROVAL', 'P2', 480,
        DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 465 MINUTE), 0,
        DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 465 MINUTE),
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 15 MINUTE),
        NULL, NULL, NULL, NULL),
    (1004, 'DEMO-2026-004', 20, 202, 3,
        'Demo finance report access',
        'Fictional request rejected during department approval.',
        'REJECTED', 'P4', 4320,
        DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 24 HOUR), 0,
        DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 24 HOUR),
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 DAY),
        NULL, NULL, NULL, NULL),
    (1005, 'DEMO-2026-005', 10, 104, 4,
        'Demo critical service interruption',
        'Fictional P1 ticket resolved by the Operations technician.',
        'RESOLVED', 'P1', 240,
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 HOUR), 0,
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 HOUR),
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 5 HOUR),
        'Fictional demonstration resolution recorded.',
        103, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 HOUR), NULL),
    (1006, 'DEMO-2026-006', 10, 102, 1,
        'Demo paused P2 access investigation',
        'Fictional P2 ticket resumed after an authorised P1 interruption.',
        'IN_PROGRESS', 'P2', 480,
        DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 4 HOUR), 5400,
        DATE_ADD(
            DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 4 HOUR),
            INTERVAL 5400 SECOND
        ),
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 4 HOUR),
        NULL, NULL, NULL, NULL),
    (1007, 'DEMO-2026-007', 20, 202, 2,
        'Demo facilities request on hold',
        'Fictional ticket waiting for additional requester information.',
        'ON_HOLD', 'P3', 1440,
        DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 23 HOUR), 0,
        DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 23 HOUR),
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 HOUR),
        NULL, NULL, NULL, NULL),
    (1008, 'DEMO-2026-008', 30, 302, 4,
        'Demo endpoint awaiting verification',
        'Fictional resolution is awaiting requester verification.',
        'PENDING_VERIFICATION', 'P2', 480,
        DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 450 MINUTE), 0,
        DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 450 MINUTE),
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 30 MINUTE),
        'Fictional demonstration fix applied; verification requested.',
        303, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 10 MINUTE), NULL),
    (1009, 'DEMO-2026-009', 10, 104, 3,
        'Demo closed finance-system request',
        'Fictional completed ticket retained for lifecycle demonstration.',
        'CLOSED', 'P4', 4320,
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 5 DAY), 0,
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 5 DAY),
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 8 DAY),
        'Fictional demonstration resolution verified and closed.',
        103, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 DAY),
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 DAY)),
    (1010, 'DEMO-2026-010', 10, 104, 1,
        'Demo approved and assigned request',
        'Fictional P3 ticket directly assigned by the Operations HoD.',
        'ASSIGNED', 'P3', 1440,
        DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 1435 MINUTE), 0,
        DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 1435 MINUTE),
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 5 MINUTE),
        NULL, NULL, NULL, NULL),
    (1011, 'DEMO-2026-011', 20, 202, 3,
        'Demo approved finance-system request',
        'Fictional P1 request approved and awaiting direct assignment.',
        'APPROVED', 'P1', 240,
        DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 230 MINUTE), 0,
        DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 230 MINUTE),
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 10 MINUTE),
        NULL, NULL, NULL, NULL);

INSERT INTO ticket_approvals (
    ticket_id,
    department_id,
    approver_user_id,
    decision,
    decision_reason,
    decided_at
) VALUES
    (1004, 20, 201, 'REJECTED',
        'Fictional demo rejection: the requested access is outside the stated purpose.',
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 DAY)),
    (1011, 20, 201, 'APPROVED',
        'Fictional demo approval; the HoD will assign directly.',
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 5 MINUTE));

INSERT INTO ticket_assignments (
    ticket_id,
    department_id,
    assignee_user_id,
    assignee_role_code,
    assigned_by_user_id,
    assigned_at,
    unassigned_at,
    assignment_note
) VALUES
    (1005, 10, 103, 'TECHNICIAN', 101,
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 4 HOUR),
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 HOUR),
        'Fictional demo assignment for the resolved P1 ticket.'),
    (1006, 10, 103, 'TECHNICIAN', 101,
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 230 MINUTE),
        NULL,
        'Fictional demo assignment; active after interruption resumption.'),
    (1007, 20, 203, 'TECHNICIAN', 201,
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 50 MINUTE),
        NULL,
        'Fictional demo assignment for a ticket on hold.'),
    (1008, 30, 303, 'TECHNICIAN', 301,
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 25 MINUTE),
        NULL,
        'Fictional demo assignment awaiting requester verification.'),
    (1009, 10, 103, 'TECHNICIAN', 101,
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 8 DAY),
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 DAY),
        'Fictional demo historical assignment for a closed ticket.'),
    (1010, 10, 104, 'EMPLOYEE', 101,
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 4 MINUTE),
        NULL,
        'Fictional demo direct HoD assignment to an eligible employee.');

INSERT INTO ticket_comments (
    ticket_id,
    department_id,
    author_user_id,
    visibility,
    comment_body,
    created_at
) VALUES
    (1006, 10, 102, 'REQUESTER_VISIBLE',
        'Fictional demo requester comment: the access issue is still reproducible.',
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 3 HOUR));

INSERT INTO ticket_interruptions (
    paused_ticket_id,
    higher_priority_ticket_id,
    department_id,
    technician_user_id,
    authorizing_hod_user_id,
    interruption_reason,
    post_resolution_delay_reason,
    authorized_at,
    interruption_started_at,
    higher_priority_ticket_resolved_at,
    actual_resumption_at,
    qualifying_duration_seconds,
    sla_adjustment_applied_at,
    interruption_status
) VALUES (
    1006,
    1005,
    10,
    103,
    101,
    'Fictional demo: HoD authorised the technician to pause P2 work for the P1 incident.',
    'FICTIONAL DEMO: The technician completed a required handoff and updated the P1 incident notes before resuming the P2 ticket; this accounts for the additional 30 minutes.',
    DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 185 MINUTE),
    DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 3 HOUR),
    DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 HOUR),
    DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 90 MINUTE),
    5400,
    DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 89 MINUTE),
    'COMPLETED'
);

INSERT INTO ticket_history (
    ticket_id,
    department_id,
    actor_user_id,
    event_type,
    previous_status,
    new_status,
    event_details,
    happened_at
) VALUES
    (1004, 20, 201, 'STATUS_CHANGED',
        'PENDING_HOD_APPROVAL', 'REJECTED',
        JSON_OBJECT('demo', TRUE, 'reason', 'Fictional demo rejection'),
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 DAY)),
    (1005, 10, 103, 'STATUS_CHANGED',
        'IN_PROGRESS', 'RESOLVED',
        JSON_OBJECT('demo', TRUE, 'resolution', 'Fictional demo resolution'),
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 HOUR)),
    (1006, 10, 101, 'INTERRUPTION_AUTHORIZED',
        'IN_PROGRESS', 'ON_HOLD',
        JSON_OBJECT('demo', TRUE, 'higherPriorityTicketId', 1005),
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 3 HOUR)),
    (1006, 10, 103, 'INTERRUPTION_RESUMED',
        'ON_HOLD', 'IN_PROGRESS',
        JSON_OBJECT(
            'demo', TRUE,
            'qualifyingDurationSeconds', 5400,
            'postResolutionDelaySeconds', 1800
        ),
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 90 MINUTE)),
    (1006, 10, NULL, 'SLA_ADJUSTMENT_APPLIED',
        'IN_PROGRESS', 'IN_PROGRESS',
        JSON_OBJECT(
            'demo', TRUE,
            'qualifyingDurationSeconds', 5400,
            'postResolutionDelaySeconds', 1800,
            'slaAdjustmentAppliedAt', DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 89 MINUTE)
        ),
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 89 MINUTE));

INSERT INTO notifications (
    recipient_user_id,
    ticket_id,
    notification_type,
    title,
    message,
    created_at
) VALUES (
    102,
    1006,
    'INTERRUPTION_COMPLETED',
    'Demo ticket work resumed',
    'Fictional demo notice: work resumed after an authorised P1 interruption. '
        'The paused ticket SLA was adjusted by 90 minutes, including a '
        '30-minute post-resolution delay.',
    DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 90 MINUTE)
);

INSERT INTO system_settings (
    setting_key,
    setting_value,
    description,
    updated_by_user_id
) VALUES
    ('sla.target_minutes.P1',
        JSON_OBJECT('minutes', 240, 'label', 'P1 demonstration target',
            'commitment', FALSE),
        'Demonstration target only; not an organisational SLA commitment.',
        1),
    ('sla.target_minutes.P2',
        JSON_OBJECT('minutes', 480, 'label', 'P2 demonstration target',
            'commitment', FALSE),
        'Demonstration target only; not an organisational SLA commitment.',
        1),
    ('sla.target_minutes.P3',
        JSON_OBJECT('minutes', 1440, 'label', 'P3 demonstration target',
            'commitment', FALSE),
        'Demonstration target only; not an organisational SLA commitment.',
        1),
    ('sla.target_minutes.P4',
        JSON_OBJECT('minutes', 4320, 'label', 'P4 demonstration target',
            'commitment', FALSE),
        'Demonstration target only; not an organisational SLA commitment.',
        1);

COMMIT;
