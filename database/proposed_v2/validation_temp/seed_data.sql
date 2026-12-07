-- FICTIONAL DEMONSTRATION DATA ONLY; do not treat as real staff or policy.
-- All names, codes, email addresses, tickets, decisions and explanations are invented.
-- password_hash is NULL: accounts are not login-ready. Provision securely outside SQL.
-- Demonstration SLA values are illustrative configuration, not commitments.
USE eitms_v2_validation;
SET time_zone = '+00:00';
START TRANSACTION;

INSERT INTO departments
    (department_id, department_code, department_name, description)
VALUES
    (10, 'DEMO-OPS', 'Fictional Operations', 'Fictional demonstration department.'),
    (20, 'DEMO-FIN', 'Fictional Finance', 'Fictional demonstration department.'),
    (30, 'DEMO-TECH', 'Fictional Technology Services', 'Fictional demonstration department.'),
    (40, 'DEMO-PEOPLE', 'Fictional People Services', 'Fictional demonstration department.');

INSERT INTO users
    (user_id, home_department_id, employee_code, full_name, email, password_hash, account_status)
VALUES
    (1, NULL, NULL, 'Fictional Demo Administrator', 'admin@eitms.example.invalid', NULL, 'ACTIVE'),
    (101, 10, 'DEMO-OPS-HOD-01', 'Fictional Operations HoD', 'ops.hod@eitms.example.invalid', NULL, 'ACTIVE'),
    (102, 10, 'DEMO-OPS-EMP-01', 'Fictional Operations Employee', 'ops.employee@eitms.example.invalid', NULL, 'ACTIVE'),
    (103, 10, 'DEMO-OPS-TECH-01', 'Fictional Operations Technician', 'ops.tech@eitms.example.invalid', NULL, 'ACTIVE'),
    (104, 10, 'DEMO-OPS-MULTI-01', 'Fictional Multi-Role Employee Technician', 'multi.role@eitms.example.invalid', NULL, 'ACTIVE'),
    (201, 20, 'DEMO-FIN-HOD-01', 'Fictional Finance HoD', 'finance.hod@eitms.example.invalid', NULL, 'ACTIVE'),
    (202, 20, 'DEMO-FIN-EMP-01', 'Fictional Finance Employee', 'finance.employee@eitms.example.invalid', NULL, 'ACTIVE'),
    (301, 30, 'DEMO-TECH-HOD-01', 'Fictional Technology HoD', 'technology.hod@eitms.example.invalid', NULL, 'ACTIVE'),
    (302, 30, 'DEMO-TECH-EMP-01', 'Fictional Technology Employee', 'technology.employee@eitms.example.invalid', NULL, 'ACTIVE'),
    (303, 30, 'DEMO-TECH-TECH-01', 'Fictional Technology Technician', 'technology.tech@eitms.example.invalid', NULL, 'ACTIVE'),
    (401, 40, 'DEMO-PEOPLE-HOD-01', 'Fictional People Services HoD', 'people.hod@eitms.example.invalid', NULL, 'ACTIVE'),
    (402, 40, 'DEMO-PEOPLE-EMP-01', 'Fictional People Services Employee', 'people.employee@eitms.example.invalid', NULL, 'ACTIVE');

INSERT INTO roles (role_code, role_name, description, is_primary_role) VALUES
    ('ADMIN', 'Administrator', 'Fictional demo administration role.', TRUE),
    ('HOD', 'Head of Department', 'Fictional department approval role.', TRUE),
    ('EMPLOYEE', 'Employee', 'Fictional requester/work role.', TRUE),
    ('TECHNICIAN', 'Technician', 'Fictional assigned technical-work role.', TRUE);

INSERT INTO permissions (permission_code, description) VALUES
    ('PROCESS_RECEIVING', 'Process an approved ticket within a specific receiving department.'),
    ('AUTHORIZE_EMERGENCY', 'Authorize a configured emergency action within a department.'),
    ('MANAGE_SCOPED_GRANTS', 'Administer authorized role and permission grants within scope.');

-- User 104 demonstrates multiple primary roles in one department. These grants
-- do not grant any organization-wide access.
INSERT INTO user_role_assignments (
    role_assignment_id, user_id, role_code, scope_type, department_id,
    assigned_by_user_id, assigned_at, valid_until, revoked_at, revoked_by_user_id, change_reason
) VALUES
    (1, 1, 'ADMIN', 'ORGANIZATION', NULL, NULL, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 YEAR), NULL, NULL, NULL, 'Fictional initial administrator grant.'),
    (2, 101, 'HOD', 'DEPARTMENT', 10, 1, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 YEAR), NULL, NULL, NULL, 'Fictional Operations HoD grant.'),
    (3, 102, 'EMPLOYEE', 'DEPARTMENT', 10, 1, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 YEAR), NULL, NULL, NULL, 'Fictional Operations employee grant.'),
    (4, 103, 'TECHNICIAN', 'DEPARTMENT', 10, 1, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 YEAR), NULL, NULL, NULL, 'Fictional Operations technician grant.'),
    (5, 104, 'EMPLOYEE', 'DEPARTMENT', 10, 1, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 YEAR), NULL, NULL, NULL, 'Fictional employee grant.'),
    (6, 104, 'TECHNICIAN', 'DEPARTMENT', 10, 1, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 YEAR), NULL, NULL, NULL, 'Fictional additional technician grant.'),
    (7, 201, 'HOD', 'DEPARTMENT', 20, 1, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 YEAR), NULL, NULL, NULL, 'Fictional Finance HoD grant.'),
    (8, 202, 'EMPLOYEE', 'DEPARTMENT', 20, 1, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 YEAR), NULL, NULL, NULL, 'Fictional Finance employee grant.'),
    (9, 301, 'HOD', 'DEPARTMENT', 30, 1, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 YEAR), NULL, NULL, NULL, 'Fictional Technology HoD grant.'),
    (10, 302, 'EMPLOYEE', 'DEPARTMENT', 30, 1, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 YEAR), NULL, NULL, NULL, 'Fictional Technology employee grant.'),
    (11, 303, 'TECHNICIAN', 'DEPARTMENT', 30, 1, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 YEAR), NULL, NULL, NULL, 'Fictional Technology technician grant.'),
    (12, 401, 'HOD', 'DEPARTMENT', 40, 1, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 YEAR), NULL, NULL, NULL, 'Fictional People Services HoD grant.'),
    (13, 402, 'EMPLOYEE', 'DEPARTMENT', 40, 1, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 YEAR), NULL, NULL, NULL, 'Fictional People Services employee grant.');

INSERT INTO permission_grants (
    permission_grant_id, user_id, permission_code, scope_type, department_id,
    granted_by_user_id, granted_at, valid_until, revoked_at, revoked_by_user_id, grant_reason
) VALUES
    (1, 303, 'PROCESS_RECEIVING', 'DEPARTMENT', 30, 1, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 YEAR), NULL, NULL, NULL,
        'Fictional scoped receiving-processing permission for Technology Services.'),
    (2, 101, 'AUTHORIZE_EMERGENCY', 'DEPARTMENT', 10, 1, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 YEAR), NULL, NULL, NULL,
        'Fictional Operations emergency-authority grant for demonstration.'),
    (3, 1, 'MANAGE_SCOPED_GRANTS', 'ORGANIZATION', NULL, 1, DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 YEAR), NULL, NULL, NULL,
        'Fictional organization-scoped grant-management permission.');

INSERT INTO ticket_request_types (request_type_id, type_code, type_name) VALUES
    (1, 'INCIDENT', 'Incident'),
    (2, 'SERVICE_REQUEST', 'Service Request'),
    (3, 'ACCESS_REQUEST', 'Access Request'),
    (4, 'CHANGE_REQUEST', 'Change Request'),
    (5, 'INFORMATION_REQUEST', 'Information Request'),
    (6, 'CROSS_DEPARTMENT', 'Cross-Department Request');

INSERT INTO ticket_categories (category_id, category_code, category_name, description) VALUES
    (1, 'DEMO-ACCESS', 'Fictional Access', 'Fictional access and account examples.'),
    (2, 'DEMO-FACILITIES', 'Fictional Facilities', 'Fictional facilities examples.'),
    (3, 'DEMO-FINANCE', 'Fictional Finance Systems', 'Fictional finance-system examples.'),
    (4, 'DEMO-ENDPOINTS', 'Fictional Endpoints', 'Fictional endpoint and service examples.');

INSERT INTO ticket_classifications (classification_code, classification_name) VALUES
    ('ROUTINE', 'Routine'), ('MAJOR', 'Major'), ('CRITICAL', 'Critical');
INSERT INTO ticket_priorities (priority_code, priority_rank, priority_name) VALUES
    ('P1', 1, 'Critical'), ('P2', 2, 'High'), ('P3', 3, 'Medium'), ('P4', 4, 'Low');

INSERT INTO sla_policy_versions (
    sla_policy_version_id, policy_code, version_number, description,
    clock_start_event, is_demonstration, effective_from, created_by_user_id
) VALUES (
    1, 'FICTIONAL-DEMO-SLA', 1,
    'Fictional demo policy only; values are not organisational commitments.',
    'TICKET_SUBMITTED', TRUE, NULL, 1
);

-- Fictional examples use a 48-calendar-hour P3 baseline and differing
-- request-type/priority overrides. These are not production commitments.
INSERT INTO sla_policy_targets
    (sla_target_id, sla_policy_version_id, request_type_id, priority_code, target_seconds)
VALUES
    (1,1,1,'P1',14400),(2,1,1,'P2',43200),(3,1,1,'P3',172800),(4,1,1,'P4',259200),
    (5,1,2,'P1',28800),(6,1,2,'P2',86400),(7,1,2,'P3',172800),(8,1,2,'P4',345600),
    (9,1,3,'P1',28800),(10,1,3,'P2',86400),(11,1,3,'P3',172800),(12,1,3,'P4',345600),
    (13,1,4,'P1',43200),(14,1,4,'P2',86400),(15,1,4,'P3',172800),(16,1,4,'P4',432000),
    (17,1,5,'P1',28800),(18,1,5,'P2',86400),(19,1,5,'P3',172800),(20,1,5,'P4',259200),
    (21,1,6,'P1',28800),(22,1,6,'P2',129600),(23,1,6,'P3',172800),(24,1,6,'P4',345600);

INSERT INTO approval_policy_versions (
    approval_policy_version_id, policy_code, version_number, description,
    effective_from, created_by_user_id
) VALUES (
    1, 'FICTIONAL-DEMO-APPROVAL', 1,
    'Fictional demo approval configuration with requesting-HoD and optional owner stages.',
    NULL, 1
);
INSERT INTO approval_policy_stages (
    approval_policy_stage_id, approval_policy_version_id, stage_code,
    stage_order, approver_scope, is_required
) VALUES
    (1,1,'REQUESTING_HOD',1,'REQUESTING_HOD',TRUE),
    (2,1,'INFORMATION_OWNER_HOD',2,'INFORMATION_OWNER_HOD',TRUE);

INSERT INTO physical_document_policy_versions (
    document_policy_version_id, policy_code, version_number, description,
    effective_from, created_by_user_id
) VALUES (
    1, 'FICTIONAL-DEMO-DOCUMENTS', 1,
    'Fictional demo: Critical requires signatures; selected Major Change Requests require them.',
    NULL, 1
);
INSERT INTO physical_document_policy_rules (
    document_policy_rule_id, document_policy_version_id, request_type_id,
    classification_code, physical_document_required, required_hod_signatures
) VALUES
    (1,1,1,'ROUTINE',FALSE,0),(2,1,2,'ROUTINE',FALSE,0),
    (3,1,3,'ROUTINE',FALSE,0),(4,1,4,'ROUTINE',FALSE,0),
    (5,1,5,'ROUTINE',FALSE,0),(6,1,6,'ROUTINE',FALSE,0),
    (7,1,1,'MAJOR',FALSE,0),(8,1,2,'MAJOR',FALSE,0),
    (9,1,3,'MAJOR',FALSE,0),(10,1,4,'MAJOR',TRUE,1),
    (11,1,5,'MAJOR',FALSE,0),(12,1,6,'MAJOR',FALSE,0),
    (13,1,1,'CRITICAL',TRUE,1),(14,1,2,'CRITICAL',TRUE,1),
    (15,1,3,'CRITICAL',TRUE,1),(16,1,4,'CRITICAL',TRUE,1),
    (17,1,5,'CRITICAL',TRUE,1),(18,1,6,'CRITICAL',TRUE,1);

INSERT INTO physical_form_templates (form_template_id, template_code, template_name) VALUES
    (1, 'FICTIONAL-CRITICAL-FORM', 'Fictional Critical Request Form');
INSERT INTO physical_form_template_versions (
    form_template_version_id, form_template_id, version_number,
    template_storage_key, sha256_hex, created_by_user_id
) VALUES (
    1, 1, 1, 'demo/templates/critical-v1.pdf', REPEAT('a',64), 1
);

INSERT INTO tickets (
    ticket_id, ticket_number, requesting_department_id, receiving_department_id,
    requester_user_id, request_type_id, category_id, classification_code,
    priority_code, current_status, created_at, first_submitted_at, updated_at
) VALUES
    (2001,'DEMO-V2-001',10,10,102,2,1,'ROUTINE','P3','IN_PROGRESS',
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 4 HOUR), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 4 HOUR), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 3 HOUR)),
    (2002,'DEMO-V2-002',10,10,104,1,4,'CRITICAL','P1','APPROVED',
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 3 HOUR), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 3 HOUR), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 HOUR)),
    (2003,'DEMO-V2-003',10,30,102,6,3,'ROUTINE','P2','APPROVED',
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 HOUR), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 HOUR), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 50 MINUTE)),
    (2004,'DEMO-V2-004',10,10,102,3,1,'ROUTINE','P3','PENDING_HOD_APPROVAL',
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 DAY), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 DAY), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 1 HOUR)),
    (2005,'DEMO-V2-005',10,10,102,2,4,'ROUTINE','P2','IN_PROGRESS',
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 10 DAY), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 10 DAY), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 30 MINUTE)),
    (2006,'DEMO-V2-006',10,10,104,3,1,'ROUTINE','P2','IN_PROGRESS',
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 4 HOUR), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 4 HOUR), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 89 MINUTE)),
    (2007,'DEMO-V2-007',10,10,104,1,4,'ROUTINE','P1','RESOLVED',
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 5 HOUR), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 5 HOUR), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 HOUR)),
    (2008,'DEMO-V2-008',10,10,102,2,1,'ROUTINE','P3','APPROVED',
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 10 MINUTE), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 10 MINUTE), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 10 MINUTE)),
    (2009,'DEMO-V2-009',10,10,104,2,1,'ROUTINE','P3','PENDING_HOD_APPROVAL',
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 20 MINUTE), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 20 MINUTE), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 20 MINUTE)),
    (2010,'DEMO-V2-010',10,10,102,1,4,'CRITICAL','P1','CLOSED',
        DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 DAY), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 DAY), DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 45 HOUR));

INSERT INTO ticket_revisions (
    ticket_revision_id, ticket_id, revision_number, revision_kind, subject,
    description, justification, impact_summary, created_by_user_id, created_at, submitted_at
) VALUES
    (1,2001,1,'INITIAL','Fictional workstation setup request',
        'Fictional request for a standard workstation setup.','Fictional onboarding demo.','One demo user affected.',102,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 HOUR),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 HOUR)),
    (2,2002,1,'INITIAL','Fictional critical service interruption',
        'Fictional critical incident requiring a physical form.','Fictional urgent service impact.','Fictional department service affected.',104,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR)),
    (3,2003,1,'INITIAL','Fictional cross-department information request',
        'Fictional request for information held by two departments.','Fictional coordination exercise.','Fictional receiving department is Technology Services.',102,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR)),
    (4,2004,1,'INITIAL','Fictional access request requiring revision',
        'Fictional first submission lacks scope detail.','Fictional demo purpose.','Fictional access scope unclear.',102,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 DAY),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 DAY)),
    (5,2004,2,'RESUBMISSION','Fictional revised access request',
        'Fictional resubmission with additional scope detail.','Fictional revised demo purpose.','Fictional scope clarified.',102,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 1 HOUR),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 1 HOUR)),
    (6,2005,1,'INITIAL','Fictional ticket reopened by HoD',
        'Fictional ticket with preserved earlier resolution and closure.','Fictional follow-up.','Fictional issue recurred.',102,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 10 DAY),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 10 DAY)),
    (7,2006,1,'INITIAL','Fictional P2 investigation paused for P1',
        'Fictional P2 work resumed after authorized P1 interruption.','Fictional diagnosis.','Fictional requester affected.',104,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 HOUR),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 HOUR)),
    (8,2007,1,'INITIAL','Fictional P1 incident resolved',
        'Fictional P1 incident used in interruption demonstration.','Fictional high-priority impact.','Fictional critical service impact.',104,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 5 HOUR),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 5 HOUR)),
    (9,2008,1,'INITIAL','Fictional batch-eligible approval',
        'Fictional ticket approved by an individual batch item.','Fictional demo.','One fictional request.',102,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 10 MINUTE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 10 MINUTE)),
    (10,2009,1,'INITIAL','Fictional stale bulk approval item',
        'Fictional ticket changed after the HoD preview was loaded.','Fictional demo.','No approval is applied by the stale batch item.',104,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 20 MINUTE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 20 MINUTE)),
    (11,2010,1,'INITIAL','Fictional emergency action later ratified',
        'Fictional critical request with completed physical ratification.','Fictional emergency exercise.','Fictional service impact.',102,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 DAY),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 DAY)),
    (12,2009,2,'AMENDMENT','Fictional amended ticket after batch selection',
        'Fictional revised content created after the approval preview loaded.','Fictional amendment.','The old approval-stage selection is stale.',104,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 330 SECOND),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 330 SECOND));

UPDATE tickets
SET updated_at = DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 330 SECOND)
WHERE ticket_id = 2009;
UPDATE tickets
SET updated_at = DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 3 MINUTE)
WHERE ticket_id = 2008;

INSERT INTO ticket_department_owners (
    owner_participant_id, ticket_id, department_id, owner_reason, approval_required,
    added_by_user_id, added_at
) VALUES
    (1,2003,20,'Fictional Finance-held information.',TRUE,102,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR)),
    (2,2003,40,'Fictional People Services-held information.',TRUE,102,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR));

INSERT INTO ticket_sla_snapshots (
    sla_snapshot_id, ticket_id, sla_policy_version_id, sla_target_id,
    request_type_id, priority_code, target_seconds, clock_start_event_snapshot,
    captured_at, captured_by_user_id
) VALUES
    (1,2001,1,7,2,'P3',172800,'TICKET_SUBMITTED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 HOUR),102),
    (2,2002,1,1,1,'P1',14400,'TICKET_SUBMITTED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR),104),
    (3,2003,1,22,6,'P2',129600,'TICKET_SUBMITTED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR),102),
    (4,2004,1,11,3,'P3',172800,'TICKET_SUBMITTED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 DAY),102),
    (5,2005,1,6,2,'P2',86400,'TICKET_SUBMITTED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 10 DAY),102),
    (6,2006,1,10,3,'P2',86400,'TICKET_SUBMITTED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 HOUR),104),
    (7,2007,1,1,1,'P1',14400,'TICKET_SUBMITTED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 5 HOUR),104),
    (8,2008,1,7,2,'P3',172800,'TICKET_SUBMITTED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 10 MINUTE),102),
    (9,2009,1,7,2,'P3',172800,'TICKET_SUBMITTED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 20 MINUTE),104),
    (10,2010,1,1,1,'P1',14400,'TICKET_SUBMITTED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 DAY),102);

INSERT INTO ticket_sla_deadlines (
    ticket_id, original_base_deadline_at, effective_deadline_at,
    cumulative_adjustment_seconds, recalculated_at
) VALUES
    (2001,DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 HOUR),INTERVAL 48 HOUR),
        DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 HOUR),INTERVAL 48 HOUR),0,UTC_TIMESTAMP(6)),
    (2002,DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR),INTERVAL 4 HOUR),
        DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR),INTERVAL 4 HOUR),0,UTC_TIMESTAMP(6)),
    (2003,DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR),INTERVAL 36 HOUR),
        DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR),INTERVAL 36 HOUR),0,UTC_TIMESTAMP(6)),
    (2004,DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 DAY),INTERVAL 48 HOUR),
        DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 DAY),INTERVAL 48 HOUR),0,UTC_TIMESTAMP(6)),
    (2005,DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 10 DAY),INTERVAL 24 HOUR),
        DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 10 DAY),INTERVAL 24 HOUR),0,UTC_TIMESTAMP(6)),
    (2006,DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 HOUR),INTERVAL 24 HOUR),
        DATE_ADD(DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 HOUR),INTERVAL 24 HOUR),INTERVAL 5400 SECOND),5400,UTC_TIMESTAMP(6)),
    (2007,DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 5 HOUR),INTERVAL 4 HOUR),
        DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 5 HOUR),INTERVAL 4 HOUR),0,UTC_TIMESTAMP(6)),
    (2008,DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 10 MINUTE),INTERVAL 48 HOUR),
        DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 10 MINUTE),INTERVAL 48 HOUR),0,UTC_TIMESTAMP(6)),
    (2009,DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 20 MINUTE),INTERVAL 48 HOUR),
        DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 20 MINUTE),INTERVAL 48 HOUR),0,UTC_TIMESTAMP(6)),
    (2010,DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 DAY),INTERVAL 4 HOUR),
        DATE_ADD(DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 DAY),INTERVAL 4 HOUR),0,UTC_TIMESTAMP(6));

INSERT INTO approval_cycles (
    approval_cycle_id, ticket_id, ticket_revision_id, cycle_number,
    approval_policy_version_id, cycle_status, opened_at, closed_at
) VALUES
    (1,2001,1,1,1,'APPROVED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 HOUR),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR)),
    (2,2002,2,1,1,'APPROVED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR)),
    (3,2003,3,1,1,'APPROVED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 1 HOUR)),
    (4,2004,4,1,1,'REJECTED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 DAY),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 1 DAY)),
    (5,2004,5,2,1,'OPEN',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 1 HOUR),NULL),
    (6,2005,6,1,1,'APPROVED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 10 DAY),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 9 DAY)),
    (7,2006,7,1,1,'APPROVED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 HOUR),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR)),
    (8,2007,8,1,1,'APPROVED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 5 HOUR),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 HOUR)),
    (9,2008,9,1,1,'APPROVED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 10 MINUTE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 MINUTE)),
    (10,2009,10,1,1,'SUPERSEDED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 20 MINUTE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 330 SECOND)),
    (12,2009,12,2,1,'OPEN',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 330 SECOND),NULL),
    (11,2010,11,1,1,'APPROVED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 DAY),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 47 HOUR));

INSERT INTO ticket_approval_stages (
    ticket_approval_stage_id, approval_cycle_id, ticket_id,
    approval_policy_stage_id, owner_participant_id, department_id,
    stage_code, stage_order, stage_type, stage_status
) VALUES
    (1,1,2001,1,NULL,10,'REQUESTING_HOD',1,'REQUESTING_HOD','APPROVED'),
    (2,2,2002,1,NULL,10,'REQUESTING_HOD',1,'REQUESTING_HOD','APPROVED'),
    (3,3,2003,1,NULL,10,'REQUESTING_HOD',1,'REQUESTING_HOD','APPROVED'),
    (4,3,2003,2,1,20,'OWNER_FINANCE',2,'INFORMATION_OWNER_HOD','APPROVED'),
    (5,3,2003,2,2,40,'OWNER_PEOPLE',3,'INFORMATION_OWNER_HOD','APPROVED'),
    (6,4,2004,1,NULL,10,'REQUESTING_HOD',1,'REQUESTING_HOD','REJECTED'),
    (7,5,2004,1,NULL,10,'REQUESTING_HOD',1,'REQUESTING_HOD','PENDING'),
    (8,6,2005,1,NULL,10,'REQUESTING_HOD',1,'REQUESTING_HOD','APPROVED'),
    (9,7,2006,1,NULL,10,'REQUESTING_HOD',1,'REQUESTING_HOD','APPROVED'),
    (10,8,2007,1,NULL,10,'REQUESTING_HOD',1,'REQUESTING_HOD','APPROVED'),
    (11,9,2008,1,NULL,10,'REQUESTING_HOD',1,'REQUESTING_HOD','APPROVED'),
    (12,10,2009,1,NULL,10,'REQUESTING_HOD',1,'REQUESTING_HOD','PENDING'),
    (13,11,2010,1,NULL,10,'REQUESTING_HOD',1,'REQUESTING_HOD','APPROVED'),
    (14,12,2009,1,NULL,10,'REQUESTING_HOD',1,'REQUESTING_HOD','PENDING');

INSERT INTO ticket_approval_decisions (
    approval_decision_id, ticket_approval_stage_id, ticket_id, approver_user_id,
    actor_role_assignment_id, decision, decision_remark, decided_at
) VALUES
    (1,1,2001,101,2,'APPROVED','Fictional demo approval.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR)),
    (2,2,2002,101,2,'APPROVED','Fictional digital approval; physical evidence remains pending.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR)),
    (3,3,2003,101,2,'APPROVED','Fictional requesting-HoD approval.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 90 MINUTE)),
    (4,4,2003,201,7,'APPROVED','Fictional independent Finance owner approval.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 80 MINUTE)),
    (5,5,2003,401,12,'APPROVED','Fictional independent People Services owner approval.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 70 MINUTE)),
    (6,6,2004,101,2,'REJECTED','Fictional rejection: requested access scope was unclear.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 1 DAY)),
    (7,8,2005,101,2,'APPROVED','Fictional approval before the recorded closure/reopen history.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 9 DAY)),
    (8,9,2006,101,2,'APPROVED','Fictional approval for the P2 investigation.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR)),
    (9,10,2007,101,2,'APPROVED','Fictional P1 approval.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 HOUR)),
    (10,11,2008,101,2,'APPROVED','Fictional per-ticket result in the confirmed batch.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 MINUTE)),
    (11,13,2010,101,2,'APPROVED','Fictional approval before emergency exercise.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 47 HOUR));

INSERT INTO ticket_assignments (
    assignment_id, ticket_id, department_id, assignee_user_id, assignee_role_assignment_id,
    assigned_by_user_id, assigning_role_assignment_id, assigned_at, ended_at, assignment_reason
) VALUES
    (1,2001,10,104,6,101,2,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR),NULL,'Fictional assignment uses the scoped TECHNICIAN grant.'),
    (2,2005,10,103,4,101,2,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 9 DAY),NULL,'Fictional prior assignment remains valid after reopening.'),
    (3,2006,10,103,4,101,2,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 230 MINUTE),NULL,'Fictional P2 assignment resumed after interruption.'),
    (4,2007,10,103,4,101,2,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 5 HOUR),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR),'Fictional P1 assignment completed.'),
    (5,2003,30,303,11,301,9,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 50 MINUTE),NULL,'Fictional assignment within the single receiving department.'),
    (6,2010,10,103,4,101,2,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 47 HOUR),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 46 HOUR),'Fictional completed emergency-exercise assignment.');

INSERT INTO ticket_resolutions (
    resolution_id, ticket_id, assignment_id, resolved_by_user_id, resolution_summary,
    resolved_at, verification_status, verified_by_user_id, verified_at, verification_remarks
) VALUES
    (1,2005,2,103,'Fictional earlier resolution, retained after reopening.',
        DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 8 DAY),'VERIFIED',101,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 7 DAY),
        'Fictional earlier verification; not overwritten by reopening.'),
    (2,2007,4,103,'Fictional P1 incident resolved for interruption demonstration.',
        DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR),'PENDING',NULL,NULL,NULL),
    (3,2010,6,103,'Fictional emergency exercise resolved after required evidence.',
        DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 46 HOUR),'VERIFIED',101,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 45 HOUR),
        'Fictional verification after ratification.');

INSERT INTO ticket_document_requirements (
    ticket_id, document_policy_rule_id, physical_document_required,
    required_hod_signatures, gate_status, policy_snapshot_json, determined_at
) VALUES
    (2001,2,FALSE,0,'NOT_REQUIRED',JSON_OBJECT('demo',TRUE,'policyVersion',1),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 HOUR)),
    (2002,13,TRUE,1,'PENDING',JSON_OBJECT('demo',TRUE,'policyVersion',1,'reason','Critical'),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR)),
    (2003,6,FALSE,0,'NOT_REQUIRED',JSON_OBJECT('demo',TRUE,'policyVersion',1),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR)),
    (2004,3,FALSE,0,'NOT_REQUIRED',JSON_OBJECT('demo',TRUE,'policyVersion',1),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 DAY)),
    (2005,2,FALSE,0,'NOT_REQUIRED',JSON_OBJECT('demo',TRUE,'policyVersion',1),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 10 DAY)),
    (2006,3,FALSE,0,'NOT_REQUIRED',JSON_OBJECT('demo',TRUE,'policyVersion',1),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 HOUR)),
    (2007,1,FALSE,0,'NOT_REQUIRED',JSON_OBJECT('demo',TRUE,'policyVersion',1),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 5 HOUR)),
    (2008,2,FALSE,0,'NOT_REQUIRED',JSON_OBJECT('demo',TRUE,'policyVersion',1),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 10 MINUTE)),
    (2009,2,FALSE,0,'NOT_REQUIRED',JSON_OBJECT('demo',TRUE,'policyVersion',1),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 20 MINUTE)),
    (2010,13,TRUE,1,'SATISFIED',JSON_OBJECT('demo',TRUE,'policyVersion',1,'reason','Critical'),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 DAY));

INSERT INTO ticket_physical_forms (
    ticket_physical_form_id, ticket_id, ticket_revision_id, form_template_version_id,
    form_version_number, storage_key, sha256_hex, generated_by_user_id, generated_at
) VALUES
    (1,2002,2,1,1,'demo/tickets/2002/critical-form-v1.pdf',REPEAT('b',64),101,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 110 MINUTE)),
    (2,2010,11,1,1,'demo/tickets/2010/critical-form-v1.pdf',REPEAT('c',64),101,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 47 HOUR));

INSERT INTO ticket_physical_signatures (
    physical_signature_id, ticket_id, ticket_physical_form_id, signer_user_id,
    recorded_by_user_id, signature_role, evidence_type, evidence_storage_key,
    signed_or_received_at, recorded_at, remarks
) VALUES (
    1,2010,2,101,101,'HOD','SCANNED_SIGNATURE',
    'demo/evidence/2010/hod-signature-scan.pdf',
    DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 46 HOUR),
    DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 46 HOUR),
    'Fictional scanned physical signature evidence.'
);

INSERT INTO emergency_authorizations (
    emergency_authorization_id, ticket_id, authorizing_user_id, permission_grant_id,
    action_description, justification, authorized_at, ratification_due_at, ratification_status
) VALUES
    (1,2002,101,2,'Fictional temporary containment before physical documentation.',
        'Fictional emergency justification; physical gate remains pending.',
        DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 100 MINUTE),
        DATE_ADD(UTC_TIMESTAMP(6),INTERVAL 24 HOUR),'PENDING'),
    (2,2010,101,2,'Fictional emergency response followed by physical ratification.',
        'Fictional demonstration justification.',
        DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 47 HOUR),
        DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 46 HOUR),'RATIFIED');

INSERT INTO emergency_ratifications (
    emergency_ratification_id, emergency_authorization_id, ticket_id,
    recorded_by_user_id, ratification_outcome, ticket_physical_form_id,
    physical_signature_id, remarks, recorded_at
) VALUES (
    1,2,2010,101,'RATIFIED',2,1,
    'Fictional ratification recorded with the physical form and signature evidence.',
    DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 46 HOUR)
);

INSERT INTO ticket_work_responsibilities (
    responsibility_id, ticket_id, assignment_id, responsible_user_id,
    responsibility_title, responsibility_details, recorded_by_user_id, recorded_at, completed_at
) VALUES
    (1,2001,1,104,'Fictional workstation preparation','Fictional individual work responsibility.',101,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR),NULL),
    (2,2006,3,103,'Fictional P2 investigation','Fictional work paused and resumed around P1 interruption.',101,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 230 MINUTE),NULL),
    (3,2007,4,103,'Fictional P1 containment','Fictional completed responsibility.',101,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 5 HOUR),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR)),
    (4,2003,5,303,'Fictional receiving-department processing','Fictional responsibility in the one receiving department.',301,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 50 MINUTE),NULL),
    (5,2010,6,103,'Fictional emergency resolution','Fictional completed work responsibility.',101,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 47 HOUR),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 46 HOUR));

INSERT INTO ticket_work_logs (
    work_log_id, ticket_id, responsibility_id, contributor_user_id,
    started_at, ended_at, work_summary, recorded_at
) VALUES
    (1,2001,1,104,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 90 MINUTE),
        'Fictional workstation preparation activity.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 90 MINUTE)),
    (2,2006,2,103,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 220 MINUTE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 185 MINUTE),
        'Fictional P2 investigation before interruption.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 185 MINUTE)),
    (3,2007,3,103,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 HOUR),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR),
        'Fictional P1 incident response.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR)),
    (4,2003,4,303,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 45 MINUTE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 30 MINUTE),
        'Fictional receiving-department processing activity.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 30 MINUTE)),
    (5,2010,5,103,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 46 HOUR),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 46 HOUR),
        'Fictional emergency resolution activity.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 46 HOUR));

INSERT INTO user_workload_preferences (user_id, visibility) VALUES
    (101,'PRIVATE'),(102,'SUMMARY_ONLY'),(103,'PRIVATE'),(104,'SUMMARY_AND_SELECTED_TICKETS'),
    (201,'PRIVATE'),(202,'PRIVATE'),(301,'PRIVATE'),(302,'PRIVATE'),(303,'SUMMARY_ONLY'),
    (401,'PRIVATE'),(402,'PRIVATE');
INSERT INTO profile_ticket_selections (user_id, ticket_id, selected_at, selection_expires_at) VALUES
    (104,2001,UTC_TIMESTAMP(6),DATE_ADD(UTC_TIMESTAMP(6),INTERVAL 1 DAY));

INSERT INTO ticket_wait_intervals (
    wait_interval_id, ticket_id, wait_type, started_at, ended_at, reason,
    sla_qualifies, qualification_policy_note
) VALUES (
    1,2006,'ON_HOLD',
    DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR),
    DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 90 MINUTE),
    'Fictional P2 pause while the authorized P1 work was handled.',
    FALSE,
    'SLA duration is represented once by the linked interruption adjustment.'
);

INSERT INTO ticket_interruptions (
    interruption_id, paused_ticket_id, higher_priority_ticket_id, department_id,
    technician_user_id, authorizing_hod_user_id, interruption_reason,
    post_resolution_delay_reason, authorized_at, interruption_started_at,
    higher_priority_resolved_at, actual_resumption_at, qualifying_duration_seconds,
    interruption_status, sla_adjustment_applied_at
) VALUES (
    1,2006,2007,10,103,101,
    'Fictional HoD authorization to pause P2 work for the higher-priority P1 incident.',
    'FICTIONAL DEMO: The technician completed a handoff and updated the P1 incident notes before resuming the P2 ticket.',
    DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 185 MINUTE),
    DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR),
    DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR),
    DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 90 MINUTE),
    5400,'COMPLETED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 89 MINUTE)
);

INSERT INTO ticket_sla_adjustments (
    sla_adjustment_id, ticket_id, interruption_id, adjustment_type,
    idempotency_key, adjustment_seconds, adjustment_reason, applied_by_user_id, applied_at
) VALUES (
    1,2006,1,'INTERRUPTION','00000000-0000-4000-8000-000000000001',5400,
    'Fictional authorized P1 interruption through actual P2 resumption, including post-resolution delay.',
    101,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 89 MINUTE)
);

INSERT INTO approval_batches (
    approval_batch_id, created_by_user_id, department_id, batch_status,
    created_at, confirmed_by_user_id, confirmed_at, completed_at, common_remark
) VALUES (
    1,101,10,'PARTIAL',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 6 MINUTE),
    101,
    DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 MINUTE),
    DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 MINUTE),
    'Fictional batch note; it does not replace any mandatory ticket-specific remark.'
);
INSERT INTO approval_batch_items (
    approval_batch_item_id, approval_batch_id, ticket_id,
    ticket_approval_stage_id, selected_ticket_revision_id, selected_ticket_status,
    selected_ticket_updated_at, selected_priority_code, selected_stage_status,
    selected_at, preview_result, preview_reason, previewed_at,
    outcome, reason, approval_decision_id, processed_at
) VALUES
    (1,1,2008,11,9,'PENDING_HOD_APPROVAL',
        DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 10 MINUTE),'P3','PENDING',
        DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 6 MINUTE),'ELIGIBLE',NULL,
        DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 5 MINUTE),'SUCCESS',NULL,10,
        DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 MINUTE)),
    (2,1,2009,12,10,'PENDING_HOD_APPROVAL',
        DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 20 MINUTE),'P3','PENDING',
        DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 6 MINUTE),'STALE',
        'A newer revision and approval cycle appeared after selection; this item was not processed.',
        DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 5 MINUTE),'SKIPPED',
        'Fictional stale item: the selected revision no longer matches the current approval cycle.',
        NULL,DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 MINUTE));

INSERT INTO ticket_comments (
    comment_id, ticket_id, author_user_id, visibility, comment_body, created_at
) VALUES
    (1,2001,102,'REQUESTER_VISIBLE','Fictional requester note: setup is still required.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR)),
    (2,2006,104,'REQUESTER_VISIBLE','Fictional requester note: the P2 issue remains reproducible.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR));

INSERT INTO ticket_attachments (
    attachment_id, ticket_id, uploaded_by_user_id, original_filename, storage_key,
    media_type, file_size_bytes, sha256_hex, uploaded_at
) VALUES (
    1,2001,102,'fictional-device-list.txt','demo/tickets/2001/fictional-device-list.txt',
    'text/plain',128,REPEAT('d',64),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR)
);

INSERT INTO ticket_status_history (
    ticket_history_id, ticket_id, actor_user_id, event_code,
    previous_status, new_status, reason, event_data, happened_at
) VALUES
    (1,2001,102,'SUBMITTED','DRAFT','SUBMITTED',NULL,JSON_OBJECT('demo',TRUE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 4 HOUR)),
    (2,2001,101,'APPROVED','PENDING_HOD_APPROVAL','APPROVED','Fictional approval.',JSON_OBJECT('demo',TRUE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR)),
    (3,2002,101,'DIGITAL_APPROVAL','PENDING_HOD_APPROVAL','APPROVED','Physical gate still pending.',JSON_OBJECT('demo',TRUE,'gate','PENDING'),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR)),
    (4,2002,101,'EMERGENCY_AUTHORIZED',NULL,NULL,'Fictional emergency action before paperwork completion.',JSON_OBJECT('demo',TRUE,'authorizationId',1),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 100 MINUTE)),
    (5,2003,102,'SUBMITTED','DRAFT','SUBMITTED',NULL,JSON_OBJECT('demo',TRUE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR)),
    (6,2003,401,'OWNER_APPROVED',NULL,NULL,'Independent fictional People Services decision.',JSON_OBJECT('demo',TRUE,'ownerDepartmentId',40),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 70 MINUTE)),
    (7,2004,101,'REJECTED','PENDING_HOD_APPROVAL','REJECTED','Fictional rejection: requested access scope was unclear.',JSON_OBJECT('demo',TRUE,'cycle',1),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 1 DAY)),
    (8,2004,102,'RESUBMITTED','REJECTED','PENDING_HOD_APPROVAL','Fictional revised submission; same initial SLA snapshot.',JSON_OBJECT('demo',TRUE,'revision',2,'cycle',2),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 1 HOUR)),
    (9,2005,101,'REOPENED','CLOSED','REOPENED','Fictional reason: the issue recurred after closure.',JSON_OBJECT('demo',TRUE,'originalResolutionRetained',TRUE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 30 MINUTE)),
    (10,2005,103,'WORK_RESUMED','REOPENED','IN_PROGRESS',NULL,JSON_OBJECT('demo',TRUE,'priorAssignmentValid',TRUE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 29 MINUTE)),
    (11,2006,101,'INTERRUPTION_AUTHORIZED','IN_PROGRESS','ON_HOLD','Fictional P1 priority authorization.',JSON_OBJECT('demo',TRUE,'higherPriorityTicketId',2007),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR)),
    (12,2006,103,'INTERRUPTION_RESUMED','ON_HOLD','IN_PROGRESS',NULL,JSON_OBJECT('demo',TRUE,'qualifyingSeconds',5400,'postResolutionDelaySeconds',1800),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 90 MINUTE)),
    (13,2006,101,'SLA_ADJUSTMENT_APPLIED',NULL,NULL,'Fictional applied once transactionally.',JSON_OBJECT('demo',TRUE,'seconds',5400),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 89 MINUTE)),
    (14,2007,103,'RESOLVED','IN_PROGRESS','RESOLVED',NULL,JSON_OBJECT('demo',TRUE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR)),
    (15,2008,101,'BULK_APPROVAL_SUCCESS','PENDING_HOD_APPROVAL','APPROVED',NULL,JSON_OBJECT('demo',TRUE,'batchId',1),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 MINUTE)),
    (16,2010,101,'EMERGENCY_RATIFIED','IN_PROGRESS','IN_PROGRESS',NULL,JSON_OBJECT('demo',TRUE,'ratificationId',1),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 46 HOUR)),
    (17,2010,101,'CLOSED','PENDING_VERIFICATION','CLOSED',NULL,JSON_OBJECT('demo',TRUE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 45 HOUR));

INSERT INTO ticket_status_history (
    ticket_history_id, ticket_id, actor_user_id, event_code,
    previous_status, new_status, reason, event_data, happened_at
) VALUES
    (18,2005,102,'SUBMITTED','DRAFT','SUBMITTED',NULL,JSON_OBJECT('demo',TRUE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 10 DAY)),
    (19,2005,101,'APPROVED','PENDING_HOD_APPROVAL','APPROVED',NULL,JSON_OBJECT('demo',TRUE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 9 DAY)),
    (20,2005,101,'ASSIGNED','APPROVED','ASSIGNED',NULL,JSON_OBJECT('demo',TRUE,'assignmentId',2),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 9 DAY)),
    (21,2005,103,'RESOLVED','IN_PROGRESS','RESOLVED',NULL,JSON_OBJECT('demo',TRUE,'resolutionId',1),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 8 DAY)),
    (22,2005,101,'VERIFIED','PENDING_VERIFICATION','PENDING_VERIFICATION',NULL,JSON_OBJECT('demo',TRUE,'resolutionId',1),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 7 DAY)),
    (23,2005,101,'CLOSED','PENDING_VERIFICATION','CLOSED',NULL,JSON_OBJECT('demo',TRUE,'resolutionId',1),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 7 DAY)),
    (24,2008,102,'SUBMITTED','DRAFT','SUBMITTED',NULL,JSON_OBJECT('demo',TRUE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 10 MINUTE)),
    (25,2009,104,'SUBMITTED','DRAFT','SUBMITTED',NULL,JSON_OBJECT('demo',TRUE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 20 MINUTE)),
    (26,2009,104,'REVISION_SUBMITTED','PENDING_HOD_APPROVAL','PENDING_HOD_APPROVAL',
        'Fictional amendment made after batch selection invalidated the selected cycle.',
        JSON_OBJECT('demo',TRUE,'revision',2,'approvalCycleId',12),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 330 SECOND)),
    (27,2010,102,'SUBMITTED','DRAFT','SUBMITTED',NULL,JSON_OBJECT('demo',TRUE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 DAY)),
    (28,2010,101,'APPROVED','PENDING_HOD_APPROVAL','APPROVED',NULL,JSON_OBJECT('demo',TRUE),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 47 HOUR)),
    (29,2010,101,'EMERGENCY_AUTHORIZED','APPROVED','IN_PROGRESS',
        'Fictional emergency action; physical documents were subsequently obtained and ratified.',
        JSON_OBJECT('demo',TRUE,'authorizationId',2),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 47 HOUR));

INSERT INTO notifications (
    notification_id, recipient_user_id, ticket_id, notification_type,
    title, message, created_at, read_at
) VALUES
    (1,102,2001,'TICKET_ASSIGNED','Fictional ticket assigned','A fictional demo ticket was assigned.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR),NULL),
    (2,104,2002,'PHYSICAL_DOCUMENT_PENDING','Fictional physical evidence pending','Digital approval is recorded; physical evidence remains pending.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 2 HOUR),NULL),
    (3,102,2006,'INTERRUPTION_STARTED','Fictional P2 work paused','An authorized fictional P1 interruption has paused this P2 ticket.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 3 HOUR),NULL),
    (4,104,2006,'INTERRUPTION_COMPLETED','Fictional P2 work resumed','P2 resumed after a fictional 5,400-second qualifying interruption.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 90 MINUTE),NULL),
    (5,102,2005,'TICKET_REOPENED','Fictional ticket reopened','The fictional ticket was reopened with a recorded reason.',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 30 MINUTE),NULL);

INSERT INTO export_jobs (
    export_job_id, requested_by_user_id, export_scope, department_id,
    filters, export_status, requested_at, completed_at, result_row_count, failure_reason
) VALUES (
    1,101,'DEPARTMENT',10,JSON_OBJECT('demo',TRUE,'dateRange','fictional'),
    'SUCCEEDED',DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 15 MINUTE),
    DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 14 MINUTE),8,NULL
);
INSERT INTO export_audit_events (
    export_audit_event_id, export_job_id, actor_user_id, event_code,
    outcome, event_details, happened_at
) VALUES
    (1,1,101,'REQUESTED','ACCEPTED',JSON_OBJECT('demo',TRUE,'scope','DEPARTMENT'),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 15 MINUTE)),
    (2,1,101,'COMPLETED','SUCCEEDED',JSON_OBJECT('demo',TRUE,'rowCount',8),DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 14 MINUTE));

INSERT INTO system_audit_events (
    system_audit_event_id, actor_user_id, event_code, entity_type, entity_id,
    previous_value, new_value, remarks, happened_at
) VALUES
    (1,1,'ROLE_ASSIGNMENT_CREATED','USER_ROLE_ASSIGNMENTS',5,NULL,
        JSON_OBJECT('userId',104,'role','EMPLOYEE','departmentId',10),
        'Fictional scoped grant audit.',UTC_TIMESTAMP(6)),
    (2,1,'ROLE_ASSIGNMENT_CREATED','USER_ROLE_ASSIGNMENTS',6,NULL,
        JSON_OBJECT('userId',104,'role','TECHNICIAN','departmentId',10),
        'Fictional additional scoped grant audit.',UTC_TIMESTAMP(6));

INSERT INTO system_settings (setting_key, setting_value, description, updated_by_user_id) VALUES
    ('demo.sla.commitment',JSON_OBJECT('isCommitment',FALSE,'source','fictional seed'),
        'Fictional values are demonstrations only.',1),
    ('demo.profile.visibility',JSON_OBJECT('default','PRIVATE'),
        'Fictional demonstration preference default.',1);

COMMIT;

