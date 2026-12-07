# EITMS proposed v2 — data dictionary

This dictionary describes the 50 tables in `schema.sql`. `N` means `NOT
NULL`, `?` means nullable, `AI` means `AUTO_INCREMENT`, and `G` means a stored
generated column. Unless specified, there is no column default. All table
engines are InnoDB with `utf8mb4_0900_ai_ci`. `DATETIME(6)` values are UTC by
convention. MySQL automatically creates an index for an FK when needed;
indexes listed below are the explicit primary, unique and secondary indexes
from the DDL.

## Identity and authorization

### `departments`

- **Purpose/cardinality:** Organization departments; one department is referenced by many users, tickets, assignments, owner records and scoped grants.
- **Columns:** `department_id BIGINT UNSIGNED N AI`; `department_code VARCHAR(32) N`; `department_name VARCHAR(120) N`; `description VARCHAR(500) ?`; `is_active BOOLEAN N DEFAULT TRUE`; `created_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK `department_id`; unique `department_code`, `department_name`; index `(is_active, department_name)`.
- **FKs:** None.
- **Rules:** Historical department rows are retained; status changes do not erase related activity.

### `users`

- **Purpose/cardinality:** Person/account identity. One user can have many scoped role/permission grants and historical actions.
- **Columns:** `user_id BIGINT UNSIGNED N AI`; `home_department_id BIGINT UNSIGNED ?`; `employee_code VARCHAR(40) ?`; `full_name VARCHAR(160) N`; `email VARCHAR(254) N`; `password_hash VARCHAR(255) ?`; `account_status ENUM(INVITED,ACTIVE,SUSPENDED,DISABLED) N DEFAULT INVITED`; `created_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`; `updated_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK `user_id`; unique employee code and email; index `(home_department_id, account_status)`.
- **FKs:** `home_department_id → departments.department_id`.
- **Rules:** Hashes only; null hash means the account is not login-ready. Role membership is not stored on this row.

### `roles`

- **Purpose/cardinality:** Primary role catalogue; a role has many user-role assignments.
- **Columns:** `role_code VARCHAR(24) N`; `role_name VARCHAR(80) N`; `description VARCHAR(500) ?`; `is_primary_role BOOLEAN N DEFAULT TRUE`.
- **Keys/indexes:** PK `role_code`; unique `role_name`.
- **FKs:** None.
- **Rules:** Primary codes are ADMIN, HOD, EMPLOYEE and TECHNICIAN. The check allows only those as primary roles; receiving-processing authority is represented by permissions.

### `permissions`

- **Purpose/cardinality:** Specific action catalogue; one permission can be referenced by many grants.
- **Columns:** `permission_code VARCHAR(64) N`; `description VARCHAR(500) N`.
- **Keys/indexes:** PK `permission_code`.
- **FKs:** None.
- **Rules:** Permission names describe actions, not additional primary roles.

### `user_role_assignments`

- **Purpose/cardinality:** Many-to-many user/role junction with department or organization scope and revocation history.
- **Columns:** `role_assignment_id BIGINT UNSIGNED N AI`; `user_id BIGINT UNSIGNED N`; `role_code VARCHAR(24) N`; `scope_type ENUM(ORGANIZATION,DEPARTMENT) N`; `department_id BIGINT UNSIGNED ?`; `assigned_by_user_id BIGINT UNSIGNED ?`; `assigned_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`; `valid_until DATETIME(6) ?`; `revoked_at DATETIME(6) ?`; `revoked_by_user_id BIGINT UNSIGNED ?`; `change_reason VARCHAR(1000) ?`; `active_scope_department_key BIGINT UNSIGNED G`; `active_hod_department_key BIGINT UNSIGNED G`.
- **Keys/indexes:** PK assignment ID; unique active `(user_id, role_code, scope_type, active_scope_department_key)`; unique active HOD department key; unique `(role_assignment_id,user_id)`; indexes `(user_id,scope_type,department_id,revoked_at)` and `(department_id,role_code,revoked_at)`.
- **FKs:** User, role, optional department, grantor and revoker to their respective parent tables.
- **Rules:** Organization scope requires null department; department scope requires one. Generated keys prevent duplicate active user/role/scope grants and more than one active HOD role grant per department. Expired grants must be explicitly expired/revoked transactionally; history is retained.

### `permission_grants`

- **Purpose/cardinality:** Scoped permission assignments, including receiving-processing authority; one user and permission may have many historical grants.
- **Columns:** `permission_grant_id BIGINT UNSIGNED N AI`; `user_id BIGINT UNSIGNED N`; `permission_code VARCHAR(64) N`; `scope_type ENUM(ORGANIZATION,DEPARTMENT) N`; `department_id BIGINT UNSIGNED ?`; `granted_by_user_id BIGINT UNSIGNED ?`; `granted_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`; `valid_until DATETIME(6) ?`; `revoked_at DATETIME(6) ?`; `revoked_by_user_id BIGINT UNSIGNED ?`; `grant_reason VARCHAR(1000) ?`; `active_scope_department_key BIGINT UNSIGNED G`.
- **Keys/indexes:** PK grant ID; unique active `(user_id,permission_code,scope_type,active_scope_department_key)`; unique `(permission_grant_id,user_id)`; index `(permission_code,scope_type,department_id,revoked_at)`.
- **FKs:** User, permission, optional department, grantor and revoker.
- **Rules:** Scope/nullability checks match role grants. A department grant never authorizes organization-wide access. Grant-management authority remains a policy assignment; every change is audited.

## Ticket reference data and SLA policy

### `ticket_request_types`

- **Purpose/cardinality:** Request-type catalogue; each type may be used by many tickets and SLA/document rules.
- **Columns:** `request_type_id BIGINT UNSIGNED N AI`; `type_code VARCHAR(40) N`; `type_name VARCHAR(100) N`; `is_active BOOLEAN N DEFAULT TRUE`.
- **Keys/indexes:** PK ID; unique code and name.
- **FKs:** None.
- **Rules:** Keep request type separate from classification, priority and category.

### `ticket_categories`

- **Purpose/cardinality:** Category catalogue; one category may classify many tickets.
- **Columns:** `category_id BIGINT UNSIGNED N AI`; `category_code VARCHAR(40) N`; `category_name VARCHAR(120) N`; `description VARCHAR(500) ?`; `is_active BOOLEAN N DEFAULT TRUE`.
- **Keys/indexes:** PK ID; unique code and name.
- **FKs:** None.

### `ticket_classifications`

- **Purpose/cardinality:** Routine/Major/Critical catalogue, referenced by tickets and physical-document rules.
- **Columns:** `classification_code VARCHAR(16) N`; `classification_name VARCHAR(40) N`.
- **Keys/indexes:** PK code; unique name.
- **FKs:** None.
- **Rules:** Check limits codes to ROUTINE, MAJOR, CRITICAL.

### `ticket_priorities`

- **Purpose/cardinality:** Ordered P1–P4 catalogue; referenced by tickets and SLA targets.
- **Columns:** `priority_code CHAR(2) N`; `priority_rank TINYINT UNSIGNED N`; `priority_name VARCHAR(40) N`.
- **Keys/indexes:** PK code; unique rank and name.
- **FKs:** None.
- **Rules:** Check fixes P1=1 through P4=4.

### `sla_policy_versions`

- **Purpose/cardinality:** Versioned policy header; one version contains many target rows and can be snapshotted by many tickets.
- **Columns:** `sla_policy_version_id BIGINT UNSIGNED N AI`; `policy_code VARCHAR(48) N`; `version_number INT UNSIGNED N`; `description VARCHAR(500) ?`; `clock_start_event VARCHAR(64) ?`; `is_demonstration BOOLEAN N DEFAULT FALSE`; `effective_from DATETIME(6) ?`; `effective_until DATETIME(6) ?`; `created_by_user_id BIGINT UNSIGNED ?`; `created_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK ID; unique `(policy_code,version_number)`; index `(policy_code,effective_from,effective_until)`.
- **FKs:** Optional creator to users.
- **Rules:** Clock-start choice remains configurable; a null event means the policy is not ready to activate.

### `sla_policy_targets`

- **Purpose/cardinality:** One target per policy version, request type and priority.
- **Columns:** `sla_target_id BIGINT UNSIGNED N AI`; `sla_policy_version_id BIGINT UNSIGNED N`; `request_type_id BIGINT UNSIGNED N`; `priority_code CHAR(2) N`; `target_seconds INT UNSIGNED N`.
- **Keys/indexes:** PK target ID; unique `(policy_version,request_type,priority)` and composite unique target reference `(sla_target_id,policy_version,request_type,priority,target_seconds)`.
- **FKs:** Policy version, request type, priority.
- **Rules:** Target must be positive. Demo values are not organisational commitments.

## Approval policy and ticket content

### `approval_policy_versions`

- **Purpose/cardinality:** Versioned approval policy header; one version contains multiple stage definitions and may be used by many approval cycles.
- **Columns:** `approval_policy_version_id BIGINT UNSIGNED N AI`; `policy_code VARCHAR(48) N`; `version_number INT UNSIGNED N`; `description VARCHAR(500) ?`; `effective_from DATETIME(6) ?`; `effective_until DATETIME(6) ?`; `created_by_user_id BIGINT UNSIGNED ?`; `created_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK ID; unique `(policy_code,version_number)`.
- **FKs:** Optional creator to users.

### `approval_policy_stages`

- **Purpose/cardinality:** Ordered configured stages for a policy version.
- **Columns:** `approval_policy_stage_id BIGINT UNSIGNED N AI`; `approval_policy_version_id BIGINT UNSIGNED N`; `stage_code VARCHAR(48) N`; `stage_order SMALLINT UNSIGNED N`; `approver_scope ENUM(REQUESTING_HOD,INFORMATION_OWNER_HOD) N`; `is_required BOOLEAN N DEFAULT TRUE`.
- **Keys/indexes:** PK ID; unique `(policy_version,stage_code)` and `(policy_version,stage_order)`.
- **FKs:** Policy version.
- **Rules:** A ticket cycle snapshots concrete stages separately; owner stages are instantiated per required owner.

### `tickets`

- **Purpose/cardinality:** Ticket identity and current-state projection; one requester, one requesting department and exactly one receiving department; many revisions, owners, cycles and history events.
- **Columns:** `ticket_id BIGINT UNSIGNED N AI`; `ticket_number VARCHAR(40) N`; `requesting_department_id BIGINT UNSIGNED N`; `receiving_department_id BIGINT UNSIGNED N`; `requester_user_id BIGINT UNSIGNED N`; `request_type_id BIGINT UNSIGNED N`; `category_id BIGINT UNSIGNED N`; `classification_code VARCHAR(16) N`; `priority_code CHAR(2) N`; `current_status ENUM(DRAFT,SUBMITTED,PENDING_HOD_APPROVAL,APPROVED,REJECTED,ASSIGNED,IN_PROGRESS,ON_HOLD,RESOLVED,PENDING_VERIFICATION,CLOSED,REOPENED) N DEFAULT DRAFT`; `created_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`; `first_submitted_at DATETIME(6) ?`; `updated_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK ID; unique ticket number, `(ticket_id,receiving_department_id)`, `(ticket_id,requesting_department_id)` and `(ticket_id,request_type_id,priority_code)`; indexes requesting/status/date, receiving/status/date, priority/status/date, requester/date.
- **FKs:** Requesting/receiving departments, requester, request type, category, classification, priority.
- **Rules:** A cross-department ticket has one receiver distinct from requester department; normal tickets may use the same department for both. Non-DRAFT states require a first-submitted time. An initial DRAFT has none; a resubmission DRAFT retains the original first-submitted time. Cross-row role eligibility and owner distinction are service-validated.

### `ticket_revisions`

- **Purpose/cardinality:** Immutable submission content versions; one ticket has ordered revisions and each revision may be evaluated by an approval cycle.
- **Columns:** `ticket_revision_id BIGINT UNSIGNED N AI`; `ticket_id BIGINT UNSIGNED N`; `revision_number INT UNSIGNED N`; `revision_kind ENUM(INITIAL,RESUBMISSION,AMENDMENT) N`; `subject VARCHAR(200) N`; `description MEDIUMTEXT N`; `justification MEDIUMTEXT ?`; `impact_summary MEDIUMTEXT ?`; `created_by_user_id BIGINT UNSIGNED N`; `created_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`; `submitted_at DATETIME(6) ?`.
- **Keys/indexes:** PK ID; unique `(ticket_id,revision_number)` and `(ticket_revision_id,ticket_id)`; index `(ticket_id,submitted_at)`.
- **FKs:** Ticket and creator.
- **Rules:** Revisions preserve rejected content and reasons; resubmission does not create another SLA snapshot.

### `ticket_department_owners`

- **Purpose/cardinality:** Many-to-many ticket/information-owning department association; one owner department per row, multiple rows per ticket.
- **Columns:** `owner_participant_id BIGINT UNSIGNED N AI`; `ticket_id BIGINT UNSIGNED N`; `department_id BIGINT UNSIGNED N`; `owner_reason VARCHAR(1000) ?`; `approval_required BOOLEAN N DEFAULT TRUE`; `added_by_user_id BIGINT UNSIGNED N`; `added_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK ID; unique `(ticket_id,department_id)`, `(ticket_id,owner_participant_id)` and `(ticket_id,owner_participant_id,department_id)`; index `(department_id,ticket_id)`.
- **FKs:** Ticket, department, adding user.
- **Rules:** Owner departments are not merged with requesting or receiving departments; cross-row difference validation is transactional.

### `ticket_sla_snapshots`

- **Purpose/cardinality:** The exactly-one immutable initial SLA policy/target snapshot per submitted ticket.
- **Columns:** `sla_snapshot_id BIGINT UNSIGNED N AI`; `ticket_id BIGINT UNSIGNED N`; `sla_policy_version_id BIGINT UNSIGNED N`; `sla_target_id BIGINT UNSIGNED N`; `request_type_id BIGINT UNSIGNED N`; `priority_code CHAR(2) N`; `target_seconds INT UNSIGNED N`; `clock_start_event_snapshot VARCHAR(64) ?`; `captured_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`; `captured_by_user_id BIGINT UNSIGNED N`.
- **Keys/indexes:** PK ID; unique `ticket_id`; unique `(sla_snapshot_id,ticket_id)`.
- **FKs:** Composite reference to the ticket's exact request type/priority; composite reference to the exact target/policy/type/priority/target-seconds tuple; capturing user.
- **Rules:** Unique ticket FK enforces at most one snapshot. The first-submit service creates exactly one atomically with initial submission and deadline. Cycles/revisions refer to it through ticket, never own one.

### `ticket_sla_deadlines`

- **Purpose/cardinality:** One initial deadline ledger row per snapshot; stores immutable base deadline and maintained effective deadline projection.
- **Columns:** `ticket_id BIGINT UNSIGNED N`; `original_base_deadline_at DATETIME(6) N`; `effective_deadline_at DATETIME(6) N`; `cumulative_adjustment_seconds BIGINT UNSIGNED N DEFAULT 0`; `recalculated_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK `ticket_id`; index effective deadline.
- **FKs:** `ticket_id → ticket_sla_snapshots.ticket_id`.
- **Rules:** Effective deadline must not precede base. The row is updated atomically with adjustment history; the base deadline is never overwritten.

### `ticket_sla_adjustments`

- **Purpose/cardinality:** Append-only authorized adjustment ledger; many adjustments may belong to a ticket, and an interruption may produce at most one row.
- **Columns:** `sla_adjustment_id BIGINT UNSIGNED N AI`; `ticket_id BIGINT UNSIGNED N`; `interruption_id BIGINT UNSIGNED ?`; `adjustment_type ENUM(INTERRUPTION,REOPEN_POLICY) N`; `idempotency_key CHAR(36) N`; `adjustment_seconds BIGINT UNSIGNED N`; `adjustment_reason VARCHAR(2000) N`; `applied_by_user_id BIGINT UNSIGNED N`; `applied_at DATETIME(6) N`.
- **Keys/indexes:** PK ID; unique idempotency key and interruption ID; index `(ticket_id,applied_at)`.
- **FKs:** Ticket SLA deadline, optional composite interruption/paused-ticket reference, applying user.
- **Rules:** Source/type must agree; duration is positive. Service locks interruption and deadline rows, validates authorization/completion, inserts once, updates effective deadline and history in one transaction.

## Approval, assignment and history

### `approval_cycles`

- **Purpose/cardinality:** Approval version for a ticket revision; a ticket and revision can have multiple cycles over time.
- **Columns:** `approval_cycle_id BIGINT UNSIGNED N AI`; `ticket_id BIGINT UNSIGNED N`; `ticket_revision_id BIGINT UNSIGNED N`; `cycle_number INT UNSIGNED N`; `approval_policy_version_id BIGINT UNSIGNED N`; `cycle_status ENUM(OPEN,APPROVED,REJECTED,SUPERSEDED) N DEFAULT OPEN`; `opened_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`; `closed_at DATETIME(6) ?`.
- **Keys/indexes:** PK ID; unique `(ticket_id,cycle_number)` and `(approval_cycle_id,ticket_id)`; index `(cycle_status,opened_at)`.
- **FKs:** Composite revision/ticket; approval policy version.
- **Rules:** Cycle status/closed time must agree. SLA snapshot remains ticket-level and is not copied into a cycle.

### `ticket_approval_stages`

- **Purpose/cardinality:** Snapshot of a concrete stage within a cycle; one cycle has multiple stages, including separate stages for required information owners.
- **Columns:** `ticket_approval_stage_id BIGINT UNSIGNED N AI`; `approval_cycle_id BIGINT UNSIGNED N`; `ticket_id BIGINT UNSIGNED N`; `approval_policy_stage_id BIGINT UNSIGNED N`; `owner_participant_id BIGINT UNSIGNED ?`; `department_id BIGINT UNSIGNED N`; `stage_code VARCHAR(48) N`; `stage_order SMALLINT UNSIGNED N`; `stage_type ENUM(REQUESTING_HOD,INFORMATION_OWNER_HOD) N`; `stage_status ENUM(PENDING,APPROVED,REJECTED,NOT_REQUIRED) N DEFAULT PENDING`; `created_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK ID; unique `(approval_cycle_id,stage_order)` and `(ticket_approval_stage_id,ticket_id)`; index `(department_id,stage_status,stage_order)`.
- **FKs:** Composite cycle/ticket; policy stage; optional composite ticket/owner participant/department; department.
- **Rules:** Owner stage requires owner participant; requesting-HoD stage must not have one. Department and stage/owner consistency is additionally checked by service.

### `ticket_approval_decisions`

- **Purpose/cardinality:** Append-only decisions; one stage may have multiple decision events over its history.
- **Columns:** `approval_decision_id BIGINT UNSIGNED N AI`; `ticket_approval_stage_id BIGINT UNSIGNED N`; `ticket_id BIGINT UNSIGNED N`; `approver_user_id BIGINT UNSIGNED N`; `actor_role_assignment_id BIGINT UNSIGNED ?`; `decision ENUM(APPROVED,REJECTED) N`; `decision_remark VARCHAR(2000) ?`; `decided_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK ID; unique `(approval_decision_id,ticket_id)` and `(approval_decision_id,ticket_id,ticket_approval_stage_id)`; indexes `(stage_id,decided_at)` and `(approver_user_id,decided_at)`.
- **FKs:** Composite stage/ticket; approver user; optional role assignment used.
- **Rules:** Rejection requires a non-empty reason. Current stage state, actor grant scope and required remarks are transaction/service validations; previous decisions are never overwritten.

### `ticket_assignments`

- **Purpose/cardinality:** Append-only assignment periods; one ticket has assignment history and at most one current assignment.
- **Columns:** `assignment_id BIGINT UNSIGNED N AI`; `ticket_id BIGINT UNSIGNED N`; `department_id BIGINT UNSIGNED N`; `assignee_user_id BIGINT UNSIGNED N`; `assignee_role_assignment_id BIGINT UNSIGNED N`; `assigned_by_user_id BIGINT UNSIGNED N`; `assigning_role_assignment_id BIGINT UNSIGNED N`; `assigned_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`; `ended_at DATETIME(6) ?`; `assignment_reason VARCHAR(1000) ?`; `active_ticket_id BIGINT UNSIGNED G`.
- **Keys/indexes:** PK ID; unique generated active ticket; unique `(assignment_id,ticket_id)`; indexes assignee/end/start and ticket/start.
- **FKs:** Composite ticket/receiving department; assignee and assigner users; their role assignments; department.
- **Rules:** End time cannot precede assignment. Service validates both grants are current, scoped to receiving department and authorized; reassignment ends old row and inserts new atomically.

### `ticket_status_history`

- **Purpose/cardinality:** Append-only ticket event/status history; one ticket has many events.
- **Columns:** `ticket_history_id BIGINT UNSIGNED N AI`; `ticket_id BIGINT UNSIGNED N`; `actor_user_id BIGINT UNSIGNED ?`; `event_code VARCHAR(64) N`; `previous_status ENUM(ticket lifecycle states) ?`; `new_status ENUM(ticket lifecycle states) ?`; `reason VARCHAR(2000) ?`; `event_data JSON ?`; `happened_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK ID; indexes `(ticket_id,happened_at)` and `(actor_user_id,happened_at)`.
- **FKs:** Ticket and optional actor.
- **Rules:** Includes REOPENED and state transitions. Enforce append-only behavior with application logic and restricted DB privileges.

### `ticket_resolutions`

- **Purpose/cardinality:** Retained resolution attempts; one ticket may be resolved, reopened and resolved again.
- **Columns:** `resolution_id BIGINT UNSIGNED N AI`; `ticket_id BIGINT UNSIGNED N`; `assignment_id BIGINT UNSIGNED N`; `resolved_by_user_id BIGINT UNSIGNED N`; `resolution_summary MEDIUMTEXT N`; `resolved_at DATETIME(6) N`; `verification_status ENUM(PENDING,VERIFIED,RETURNED) N DEFAULT PENDING`; `verified_by_user_id BIGINT UNSIGNED ?`; `verified_at DATETIME(6) ?`; `verification_remarks VARCHAR(2000) ?`.
- **Keys/indexes:** PK ID; unique `(resolution_id,ticket_id)`; indexes `(ticket_id,resolved_at)` and `(verification_status,resolved_at)`.
- **FKs:** Composite assignment/ticket; ticket; resolver; optional verifier.
- **Rules:** Pending verification has no verifier/time; verified/returned records require both. Resolution details are retained through reopening; subsequent verification changes require explicit history.

### `ticket_comments`

- **Purpose/cardinality:** Multiple requester-visible or internal comments per ticket.
- **Columns:** `comment_id BIGINT UNSIGNED N AI`; `ticket_id BIGINT UNSIGNED N`; `author_user_id BIGINT UNSIGNED N`; `visibility ENUM(REQUESTER_VISIBLE,INTERNAL) N DEFAULT REQUESTER_VISIBLE`; `comment_body MEDIUMTEXT N`; `created_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK ID; indexes `(ticket_id,created_at)` and `(author_user_id,created_at)`.
- **FKs:** Ticket and author.
- **Rules:** Visibility authorization is checked on every read.

### `ticket_attachments`

- **Purpose/cardinality:** Attachment metadata; a ticket has many attachments, file bytes remain outside the database.
- **Columns:** `attachment_id BIGINT UNSIGNED N AI`; `ticket_id BIGINT UNSIGNED N`; `uploaded_by_user_id BIGINT UNSIGNED N`; `original_filename VARCHAR(255) N`; `storage_key VARCHAR(512) N`; `media_type VARCHAR(127) N`; `file_size_bytes BIGINT UNSIGNED N`; `sha256_hex CHAR(64) N`; `uploaded_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK ID; unique storage key; index `(ticket_id,uploaded_at)`.
- **FKs:** Ticket and uploader.
- **Rules:** Hash length and positive size checked; type/size policy and authorized downloads are service-enforced.

## Physical evidence, work and reporting

### `physical_document_policy_versions`

- **Purpose/cardinality:** Versioned physical-document policy header; one version has multiple classification/type rules.
- **Columns:** `document_policy_version_id BIGINT UNSIGNED N AI`; `policy_code VARCHAR(48) N`; `version_number INT UNSIGNED N`; `description VARCHAR(500) ?`; `effective_from DATETIME(6) ?`; `effective_until DATETIME(6) ?`; `created_by_user_id BIGINT UNSIGNED ?`; `created_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK ID; unique `(policy_code,version_number)`.
- **FKs:** Optional creator.

### `physical_document_policy_rules`

- **Purpose/cardinality:** One conditional-document rule for a policy version, request type and classification.
- **Columns:** `document_policy_rule_id BIGINT UNSIGNED N AI`; `document_policy_version_id BIGINT UNSIGNED N`; `request_type_id BIGINT UNSIGNED N`; `classification_code VARCHAR(16) N`; `physical_document_required BOOLEAN N`; `required_hod_signatures TINYINT UNSIGNED N DEFAULT 0`.
- **Keys/indexes:** PK ID; unique `(version,request_type,classification)`.
- **FKs:** Policy version, request type, classification.
- **Rules:** If not required, required signature count is zero; if required, it is positive. Critical/Major/Routine effective policy is snapshotted per ticket.

### `physical_form_templates`

- **Purpose/cardinality:** Named printable-form template; one template has multiple immutable versions.
- **Columns:** `form_template_id BIGINT UNSIGNED N AI`; `template_code VARCHAR(48) N`; `template_name VARCHAR(120) N`; `is_active BOOLEAN N DEFAULT TRUE`.
- **Keys/indexes:** PK ID; unique code.
- **FKs:** None.

### `physical_form_template_versions`

- **Purpose/cardinality:** Immutable template version; one version may render many ticket forms.
- **Columns:** `form_template_version_id BIGINT UNSIGNED N AI`; `form_template_id BIGINT UNSIGNED N`; `version_number INT UNSIGNED N`; `template_storage_key VARCHAR(512) N`; `sha256_hex CHAR(64) N`; `created_by_user_id BIGINT UNSIGNED ?`; `created_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK ID; unique `(form_template_id,version_number)`, `(form_template_version_id,form_template_id)`; hash check.
- **FKs:** Template and optional creator.

### `ticket_document_requirements`

- **Purpose/cardinality:** One per-ticket snapshot of whether a physical gate applies and its required signature count.
- **Columns:** `ticket_id BIGINT UNSIGNED N`; `document_policy_rule_id BIGINT UNSIGNED ?`; `physical_document_required BOOLEAN N`; `required_hod_signatures TINYINT UNSIGNED N DEFAULT 0`; `gate_status ENUM(NOT_REQUIRED,PENDING,SATISFIED) N`; `policy_snapshot_json JSON N`; `determined_at DATETIME(6) N`.
- **Keys/indexes:** PK ticket ID; index `(gate_status,determined_at)`.
- **FKs:** Ticket and optional source rule.
- **Rules:** NOT_REQUIRED requires zero signatures; required gates are pending or satisfied. Digital approval is not physical evidence. Gate advancement is transactional.

### `ticket_physical_forms`

- **Purpose/cardinality:** Generated form instance/version; one ticket may have multiple retained form versions and each form has multiple evidence rows.
- **Columns:** `ticket_physical_form_id BIGINT UNSIGNED N AI`; `ticket_id BIGINT UNSIGNED N`; `ticket_revision_id BIGINT UNSIGNED N`; `form_template_version_id BIGINT UNSIGNED N`; `form_version_number INT UNSIGNED N`; `storage_key VARCHAR(512) N`; `sha256_hex CHAR(64) N`; `generated_by_user_id BIGINT UNSIGNED N`; `generated_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK ID; unique `(ticket_id,form_version_number)`, `(ticket_physical_form_id,ticket_id)`, and storage key; hash check.
- **FKs:** Composite ticket/revision; template version; generator.

### `ticket_physical_signatures`

- **Purpose/cardinality:** Physical signature or formal receipt evidence, distinct from digital approval decisions.
- **Columns:** `physical_signature_id BIGINT UNSIGNED N AI`; `ticket_id BIGINT UNSIGNED N`; `ticket_physical_form_id BIGINT UNSIGNED N`; `signer_user_id BIGINT UNSIGNED ?`; `recorded_by_user_id BIGINT UNSIGNED N`; `signature_role VARCHAR(48) N`; `evidence_type ENUM(SCANNED_SIGNATURE,FORMAL_RECEIPT) N`; `evidence_storage_key VARCHAR(512) ?`; `signed_or_received_at DATETIME(6) N`; `recorded_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`; `remarks VARCHAR(1000) ?`.
- **Keys/indexes:** PK ID; unique `(physical_signature_id,ticket_id)`; index `(ticket_physical_form_id,recorded_at)`.
- **FKs:** Composite form/ticket; optional signer; recorder.
- **Rules:** A scanned signature needs a storage key; formal receipt can be recorded without one. Accepted evidence and retention remain policy.

### `emergency_authorizations`

- **Purpose/cardinality:** Separately authorized emergency action; a ticket can have many emergency actions, each with ratification events.
- **Columns:** `emergency_authorization_id BIGINT UNSIGNED N AI`; `ticket_id BIGINT UNSIGNED N`; `authorizing_user_id BIGINT UNSIGNED N`; `permission_grant_id BIGINT UNSIGNED N`; `action_description VARCHAR(2000) N`; `justification VARCHAR(2000) N`; `authorized_at DATETIME(6) N`; `ratification_due_at DATETIME(6) ?`; `ratification_status ENUM(PENDING,RATIFIED,REJECTED) N DEFAULT PENDING`.
- **Keys/indexes:** PK ID; unique `(emergency_authorization_id,ticket_id)`; index `(ratification_status,ratification_due_at)`.
- **FKs:** Ticket, authorizer, scoped permission grant.
- **Rules:** Grant scope/code, authorizer eligibility and transition exception are service-validated. Pending status remains visible.

### `emergency_ratifications`

- **Purpose/cardinality:** Append-only ratification decisions/evidence; one authorization has one or more events.
- **Columns:** `emergency_ratification_id BIGINT UNSIGNED N AI`; `emergency_authorization_id BIGINT UNSIGNED N`; `ticket_id BIGINT UNSIGNED N`; `recorded_by_user_id BIGINT UNSIGNED N`; `ratification_outcome ENUM(RATIFIED,REJECTED) N`; `ticket_physical_form_id BIGINT UNSIGNED ?`; `physical_signature_id BIGINT UNSIGNED ?`; `remarks VARCHAR(2000) N`; `recorded_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK ID; index `(emergency_authorization_id,recorded_at)`.
- **FKs:** Composite authorization/ticket, recorder, optional composite form/ticket and signature/ticket.
- **Rules:** Service requires appropriate physical evidence and synchronizes current authorization status; normal closure is blocked while ratification is pending.

### `ticket_work_responsibilities`

- **Purpose/cardinality:** Explicit per-person responsibilities under assignments; one assignment can have many responsibilities.
- **Columns:** `responsibility_id BIGINT UNSIGNED N AI`; `ticket_id BIGINT UNSIGNED N`; `assignment_id BIGINT UNSIGNED N`; `responsible_user_id BIGINT UNSIGNED N`; `responsibility_title VARCHAR(200) N`; `responsibility_details VARCHAR(2000) ?`; `recorded_by_user_id BIGINT UNSIGNED N`; `recorded_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`; `completed_at DATETIME(6) ?`.
- **Keys/indexes:** PK ID; unique `(responsibility_id,ticket_id,responsible_user_id)`; indexes `(responsible_user_id,ticket_id)` and `(responsible_user_id,completed_at)`.
- **FKs:** Composite assignment/ticket; responsible user; recorder.
- **Rules:** Completion is a recorded responsibility event, not ticket closure alone.

### `ticket_work_logs`

- **Purpose/cardinality:** Actual work activity; a responsibility may have many work logs.
- **Columns:** `work_log_id BIGINT UNSIGNED N AI`; `ticket_id BIGINT UNSIGNED N`; `responsibility_id BIGINT UNSIGNED N`; `contributor_user_id BIGINT UNSIGNED N`; `started_at DATETIME(6) N`; `ended_at DATETIME(6) ?`; `work_summary VARCHAR(2000) N`; `recorded_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK ID; indexes `(ticket_id,started_at)` and `(contributor_user_id,ticket_id)`; ended time cannot precede start.
- **FKs:** Composite responsibility/ticket/contributor ensures the contributor is the person assigned that responsibility.
- **Rules:** Counts are derived using distinct ticket/person identities, not mutable counters.

### `user_workload_preferences`

- **Purpose/cardinality:** One current visibility preference per user.
- **Columns:** `user_id BIGINT UNSIGNED N`; `visibility ENUM(PRIVATE,SUMMARY_ONLY,SUMMARY_AND_SELECTED_TICKETS) N DEFAULT PRIVATE`; `updated_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK user ID.
- **FKs:** User.

### `profile_ticket_selections`

- **Purpose/cardinality:** Many-to-many selection of active ticket summaries by users.
- **Columns:** `user_id BIGINT UNSIGNED N`; `ticket_id BIGINT UNSIGNED N`; `selected_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`; `selection_expires_at DATETIME(6) ?`.
- **Keys/indexes:** Composite PK `(user_id,ticket_id)`; index `(ticket_id,selection_expires_at)`.
- **FKs:** User and ticket.
- **Rules:** Visibility level and ordinary ticket authorization still gate disclosure.

### `ticket_wait_intervals`

- **Purpose/cardinality:** Categorized wait periods; a ticket has many intervals.
- **Columns:** `wait_interval_id BIGINT UNSIGNED N AI`; `ticket_id BIGINT UNSIGNED N`; `wait_type ENUM(APPROVAL,PHYSICAL_DOCUMENT,CLARIFICATION,ON_HOLD,OTHER) N`; `started_at DATETIME(6) N`; `ended_at DATETIME(6) ?`; `reason VARCHAR(2000) ?`; `sla_qualifies BOOLEAN N DEFAULT FALSE`; `qualification_policy_note VARCHAR(1000) ?`.
- **Keys/indexes:** PK ID; index `(ticket_id,wait_type,started_at)`; end cannot precede start.
- **FKs:** Ticket.
- **Rules:** Qualification is set only by approved policy; do not silently exclude unapproved intervals.

### `ticket_interruptions`

- **Purpose/cardinality:** Authorized P1-over-P2 work interruptions; a ticket can appear in many historical records as paused or higher priority.
- **Columns:** `interruption_id BIGINT UNSIGNED N AI`; `paused_ticket_id BIGINT UNSIGNED N`; `higher_priority_ticket_id BIGINT UNSIGNED N`; `department_id BIGINT UNSIGNED N`; `technician_user_id BIGINT UNSIGNED N`; `authorizing_hod_user_id BIGINT UNSIGNED N`; `interruption_reason VARCHAR(2000) N`; `post_resolution_delay_reason VARCHAR(2000) ?`; `authorized_at DATETIME(6) N`; `interruption_started_at DATETIME(6) N`; `higher_priority_resolved_at DATETIME(6) ?`; `actual_resumption_at DATETIME(6) ?`; `qualifying_duration_seconds BIGINT UNSIGNED N DEFAULT 0`; `interruption_status ENUM(ACTIVE,COMPLETED,CANCELLED) N DEFAULT ACTIVE`; `sla_adjustment_applied_at DATETIME(6) ?`; `active_paused_ticket_id BIGINT UNSIGNED G`; `active_technician_id BIGINT UNSIGNED G`; `created_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK ID; unique generated active paused ticket and active technician; unique `(interruption_id,paused_ticket_id)`; indexes higher ticket and `(technician_user_id,interruption_started_at)`.
- **FKs:** Composite paused-ticket/receiving-department and higher-ticket/receiving-department; technician, authorizing HOD, department.
- **Rules:** Tickets must be distinct and same receiving department. Completed duration equals actual start-to-resumption seconds; positive post-resolution delay requires a reason. Current assignment, priority ordering and current-HoD authority are transactionally checked.

## Bulk, notifications, exports and system settings

### `approval_batches`

- **Purpose/cardinality:** HoD bulk-preview/action; one parent batch contains multiple per-ticket items, including ineligible or stale selections.
- **Columns:** `approval_batch_id BIGINT UNSIGNED N AI`; `created_by_user_id BIGINT UNSIGNED N`; `department_id BIGINT UNSIGNED N`; `batch_status ENUM(PREVIEW,CONFIRMED,PROCESSING,COMPLETED,PARTIAL,FAILED,CANCELLED) N DEFAULT PREVIEW`; `created_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`; `confirmed_by_user_id BIGINT UNSIGNED ?`; `confirmed_at DATETIME(6) ?`; `completed_at DATETIME(6) ?`; `cancelled_at DATETIME(6) ?`; `cancelled_by_user_id BIGINT UNSIGNED ?`; `cancellation_reason VARCHAR(1000) ?`; `common_remark VARCHAR(2000) ?`.
- **Keys/indexes:** PK ID; index `(department_id,created_at)`.
- **FKs:** Creator, department, optional confirmer and optional cancellation actor.
- **Rules:** Preview/cancellation has no confirmer/time; processing outcomes require a recorded confirmer and timestamp. Cancellation records the actor/time without creating ticket decisions. Parent and per-item state changes are service-transaction controlled.

### `approval_batch_items`

- **Purpose/cardinality:** Per-ticket/stage selection, preview validation and batch outcome; a ticket/stage can be included in later batches but appears once per batch.
- **Columns:** `approval_batch_item_id BIGINT UNSIGNED N AI`; `approval_batch_id BIGINT UNSIGNED N`; `ticket_id BIGINT UNSIGNED N`; `ticket_approval_stage_id BIGINT UNSIGNED N`; `selected_ticket_revision_id BIGINT UNSIGNED N`; `selected_ticket_status ENUM(DRAFT,SUBMITTED,PENDING_HOD_APPROVAL,APPROVED,REJECTED,ASSIGNED,IN_PROGRESS,ON_HOLD,RESOLVED,PENDING_VERIFICATION,CLOSED,REOPENED) N`; `selected_ticket_updated_at DATETIME(6) N`; `selected_priority_code CHAR(2) N`; `selected_stage_status ENUM(PENDING,APPROVED,REJECTED,NOT_REQUIRED) N`; `selected_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`; `preview_result ENUM(ELIGIBLE,INELIGIBLE,STALE) N`; `preview_reason VARCHAR(2000) ?`; `previewed_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`; `outcome ENUM(PENDING,SUCCESS,SKIPPED,FAILED) N DEFAULT PENDING`; `reason VARCHAR(2000) ?`; `approval_decision_id BIGINT UNSIGNED ?`; `processed_at DATETIME(6) ?`.
- **Keys/indexes:** PK ID; unique `(batch_id,ticket_id,stage_id)` and non-null `approval_decision_id`; index `(batch_id,outcome)`.
- **FKs:** Batch; composite stage/ticket; composite selected revision/ticket; selected priority; optional composite decision/ticket/stage.
- **Rules:** Selected status, stage status, priority, revision and ticket-update timestamp preserve the preview basis. Preview distinguishes eligible/ineligible/stale with a reason for the latter two. Pending items have no decision/processing time; success has its own decision; skipped/failed requires a reason. The server revalidates each item immediately before commit and records partial success.

### `notifications`

- **Purpose/cardinality:** Recipient inbox; a user receives many notifications; ticket reference is optional.
- **Columns:** `notification_id BIGINT UNSIGNED N AI`; `recipient_user_id BIGINT UNSIGNED N`; `ticket_id BIGINT UNSIGNED ?`; `notification_type VARCHAR(64) N`; `title VARCHAR(200) N`; `message VARCHAR(2000) N`; `created_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`; `read_at DATETIME(6) ?`.
- **Keys/indexes:** PK ID; indexes `(recipient_user_id,read_at,created_at)` and `(ticket_id,created_at)`.
- **FKs:** Recipient and optional ticket.
- **Rules:** Created transactionally with committed actions; use a durable outbox if external delivery is decoupled.

### `export_jobs`

- **Purpose/cardinality:** One requested report/export; one user can request many jobs, each with audit events.
- **Columns:** `export_job_id BIGINT UNSIGNED N AI`; `requested_by_user_id BIGINT UNSIGNED N`; `export_scope ENUM(ORGANIZATION,DEPARTMENT,OWN_TICKETS,ASSIGNED_WORK) N`; `department_id BIGINT UNSIGNED ?`; `filters JSON N`; `export_status ENUM(REQUESTED,RUNNING,SUCCEEDED,FAILED,CANCELLED) N DEFAULT REQUESTED`; `requested_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`; `completed_at DATETIME(6) ?`; `result_row_count BIGINT UNSIGNED ?`; `failure_reason VARCHAR(2000) ?`.
- **Keys/indexes:** PK ID; indexes `(requested_by_user_id,requested_at)` and `(export_scope,export_status,requested_at)`.
- **FKs:** Requesting user and optional department.
- **Rules:** Role/scope/field validation is performed server-side; spreadsheets are not stored as blobs.

### `export_audit_events`

- **Purpose/cardinality:** Append-only lifecycle/audit stream for export jobs.
- **Columns:** `export_audit_event_id BIGINT UNSIGNED N AI`; `export_job_id BIGINT UNSIGNED N`; `actor_user_id BIGINT UNSIGNED N`; `event_code VARCHAR(48) N`; `outcome VARCHAR(32) N`; `event_details JSON ?`; `happened_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK ID; indexes `(export_job_id,happened_at)` and `(actor_user_id,happened_at)`.
- **FKs:** Job and actor.
- **Rules:** No export success is recorded before job outcome is known; preserve request and result events.

### `system_audit_events`

- **Purpose/cardinality:** General security/admin audit for actions without a ticket-specific history row.
- **Columns:** `system_audit_event_id BIGINT UNSIGNED N AI`; `actor_user_id BIGINT UNSIGNED ?`; `event_code VARCHAR(64) N`; `entity_type VARCHAR(64) N`; `entity_id BIGINT UNSIGNED ?`; `previous_value JSON ?`; `new_value JSON ?`; `remarks VARCHAR(2000) ?`; `happened_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK ID; indexes `(entity_type,entity_id,happened_at)` and `(actor_user_id,happened_at)`.
- **FKs:** Optional actor. Polymorphic entity references intentionally have no FK; validate target existence in the service.

### `system_settings`

- **Purpose/cardinality:** Small non-relational configuration values; each setting key has one current row.
- **Columns:** `setting_key VARCHAR(100) N`; `setting_value JSON N`; `description VARCHAR(500) ?`; `updated_by_user_id BIGINT UNSIGNED ?`; `updated_at DATETIME(6) N DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6)`.
- **Keys/indexes:** PK setting key.
- **FKs:** Optional updater.
- **Rules:** Versioned SLA/approval/document policies use their normalized tables, not opaque JSON settings.

## Status and type fields

- Ticket lifecycle `current_status` and historical statuses include `REOPENED`; legal transitions and actor eligibility are transactional service rules.
- Priority is a separate ordered P1–P4 reference; it is not the Routine/Major/Critical classification.
- Approval stages distinguish requesting-HoD from information-owner-HoD decisions. A receiving authority cannot replace an owner's decision.
- `ticket_sla_snapshots` has one row per ticket after first submission. The snapshot is immutable; submission cycles and revisions reach it through the ticket. `ticket_sla_deadlines.original_base_deadline_at` is separate and immutable; `effective_deadline_at` is recalculated from qualifying authorized adjustments.
- Physical document requirements are per-ticket policy snapshots; digital approval rows are not physical signature evidence.
- Append-only history tables require application/database privilege controls; FK/check constraints alone do not prevent updates or deletes.
