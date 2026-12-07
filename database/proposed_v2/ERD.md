# EITMS proposed v2 — entity relationship diagram

This diagram corresponds to the tables in `schema.sql` (50 tables). It is a
fresh-design proposal; the script has not been executed. Mermaid ER
cardinalities show the FK direction. In particular, each ticket row contains
one non-null requesting and receiving department FK; the receiving department
is exactly one per ticket. Information owners are a separate one-to-many
association. A draft can have no SLA snapshot; after first submission it must
have exactly one, enforced operationally in the submission transaction and
uniquely by `uq_initial_sla_snapshot_ticket`.

```mermaid
erDiagram
    DEPARTMENTS {
        BIGINT department_id PK
        VARCHAR department_code UK
        VARCHAR department_name
    }
    USERS {
        BIGINT user_id PK
        BIGINT home_department_id FK
        VARCHAR employee_code UK
        VARCHAR email UK
        VARCHAR account_status
    }
    ROLES {
        VARCHAR role_code PK
        BOOLEAN is_primary_role
    }
    USER_ROLE_ASSIGNMENTS {
        BIGINT role_assignment_id PK
        BIGINT user_id FK
        VARCHAR role_code FK
        VARCHAR scope_type
        BIGINT department_id FK
        DATETIME assigned_at
        DATETIME revoked_at
    }
    PERMISSIONS {
        VARCHAR permission_code PK
    }
    PERMISSION_GRANTS {
        BIGINT permission_grant_id PK
        BIGINT user_id FK
        VARCHAR permission_code FK
        VARCHAR scope_type
        BIGINT department_id FK
        DATETIME granted_at
        DATETIME revoked_at
    }
    TICKET_REQUEST_TYPES {
        BIGINT request_type_id PK
        VARCHAR type_code UK
    }
    TICKET_CATEGORIES {
        BIGINT category_id PK
        VARCHAR category_code UK
    }
    TICKET_CLASSIFICATIONS {
        VARCHAR classification_code PK
    }
    TICKET_PRIORITIES {
        CHAR priority_code PK
        TINYINT priority_rank UK
    }
    SLA_POLICY_VERSIONS {
        BIGINT sla_policy_version_id PK
        VARCHAR policy_code
        INT version_number
    }
    SLA_POLICY_TARGETS {
        BIGINT sla_target_id PK
        BIGINT sla_policy_version_id FK
        BIGINT request_type_id FK
        CHAR priority_code FK
        INT target_seconds
    }
    TICKETS {
        BIGINT ticket_id PK
        VARCHAR ticket_number UK
        BIGINT requesting_department_id FK
        BIGINT receiving_department_id FK
        BIGINT requester_user_id FK
        BIGINT request_type_id FK
        BIGINT category_id FK
        VARCHAR classification_code FK
        CHAR priority_code FK
        VARCHAR current_status
    }
    TICKET_REVISIONS {
        BIGINT ticket_revision_id PK
        BIGINT ticket_id FK
        INT revision_number
        VARCHAR revision_kind
        BIGINT created_by_user_id FK
    }
    TICKET_DEPARTMENT_OWNERS {
        BIGINT owner_participant_id PK
        BIGINT ticket_id FK
        BIGINT department_id FK
        BOOLEAN approval_required
    }
    TICKET_SLA_SNAPSHOTS {
        BIGINT sla_snapshot_id PK
        BIGINT ticket_id FK_UQ
        BIGINT sla_policy_version_id FK
        BIGINT sla_target_id FK
        BIGINT request_type_id FK
        CHAR priority_code FK
        INT target_seconds
        DATETIME captured_at
    }
    TICKET_SLA_DEADLINES {
        BIGINT ticket_id PK_FK
        DATETIME original_base_deadline_at
        DATETIME effective_deadline_at
        BIGINT cumulative_adjustment_seconds
    }
    TICKET_SLA_ADJUSTMENTS {
        BIGINT sla_adjustment_id PK
        BIGINT ticket_id FK
        BIGINT interruption_id FK_NULL
        CHAR idempotency_key UK
        BIGINT adjustment_seconds
    }
    APPROVAL_POLICY_VERSIONS {
        BIGINT approval_policy_version_id PK
        VARCHAR policy_code
        INT version_number
    }
    APPROVAL_POLICY_STAGES {
        BIGINT approval_policy_stage_id PK
        BIGINT approval_policy_version_id FK
        VARCHAR stage_code
        VARCHAR approver_scope
    }
    APPROVAL_CYCLES {
        BIGINT approval_cycle_id PK
        BIGINT ticket_id FK
        BIGINT ticket_revision_id FK
        BIGINT approval_policy_version_id FK
        INT cycle_number
    }
    TICKET_APPROVAL_STAGES {
        BIGINT ticket_approval_stage_id PK
        BIGINT approval_cycle_id FK
        BIGINT ticket_id FK
        BIGINT approval_policy_stage_id FK
        BIGINT owner_participant_id FK_NULL
        BIGINT department_id FK
    }
    TICKET_APPROVAL_DECISIONS {
        BIGINT approval_decision_id PK
        BIGINT ticket_approval_stage_id FK
        BIGINT ticket_id FK
        BIGINT approver_user_id FK
        BIGINT actor_role_assignment_id FK_NULL
        VARCHAR decision
    }
    TICKET_ASSIGNMENTS {
        BIGINT assignment_id PK
        BIGINT ticket_id FK
        BIGINT department_id FK
        BIGINT assignee_user_id FK
        BIGINT assignee_role_assignment_id FK
        BIGINT assigned_by_user_id FK
        DATETIME ended_at
    }
    TICKET_STATUS_HISTORY {
        BIGINT ticket_history_id PK
        BIGINT ticket_id FK
        BIGINT actor_user_id FK_NULL
        VARCHAR event_code
        VARCHAR previous_status
        VARCHAR new_status
        DATETIME happened_at
    }
    TICKET_RESOLUTIONS {
        BIGINT resolution_id PK
        BIGINT ticket_id FK
        BIGINT assignment_id FK
        BIGINT resolved_by_user_id FK
        DATETIME resolved_at
    }
    TICKET_COMMENTS {
        BIGINT comment_id PK
        BIGINT ticket_id FK
        BIGINT author_user_id FK
        VARCHAR visibility
        DATETIME created_at
    }
    TICKET_ATTACHMENTS {
        BIGINT attachment_id PK
        BIGINT ticket_id FK
        BIGINT uploaded_by_user_id FK
        VARCHAR storage_key UK
        CHAR sha256_hex
    }
    PHYSICAL_DOCUMENT_POLICY_VERSIONS {
        BIGINT document_policy_version_id PK
        VARCHAR policy_code
        INT version_number
    }
    PHYSICAL_DOCUMENT_POLICY_RULES {
        BIGINT document_policy_rule_id PK
        BIGINT document_policy_version_id FK
        BIGINT request_type_id FK
        VARCHAR classification_code FK
        BOOLEAN physical_document_required
    }
    PHYSICAL_FORM_TEMPLATES {
        BIGINT form_template_id PK
        VARCHAR template_code UK
    }
    PHYSICAL_FORM_TEMPLATE_VERSIONS {
        BIGINT form_template_version_id PK
        BIGINT form_template_id FK
        INT version_number
        VARCHAR template_storage_key UK
    }
    TICKET_DOCUMENT_REQUIREMENTS {
        BIGINT ticket_id PK_FK
        BIGINT document_policy_rule_id FK_NULL
        BOOLEAN physical_document_required
        VARCHAR gate_status
    }
    TICKET_PHYSICAL_FORMS {
        BIGINT ticket_physical_form_id PK
        BIGINT ticket_id FK
        BIGINT ticket_revision_id FK
        BIGINT form_template_version_id FK
        VARCHAR storage_key UK
    }
    TICKET_PHYSICAL_SIGNATURES {
        BIGINT physical_signature_id PK
        BIGINT ticket_id FK
        BIGINT ticket_physical_form_id FK
        BIGINT signer_user_id FK_NULL
        BIGINT recorded_by_user_id FK
        VARCHAR evidence_type
    }
    EMERGENCY_AUTHORIZATIONS {
        BIGINT emergency_authorization_id PK
        BIGINT ticket_id FK
        BIGINT authorizing_user_id FK
        BIGINT permission_grant_id FK
        VARCHAR ratification_status
    }
    EMERGENCY_RATIFICATIONS {
        BIGINT emergency_ratification_id PK
        BIGINT emergency_authorization_id FK
        BIGINT ticket_id FK
        BIGINT ticket_physical_form_id FK_NULL
        BIGINT physical_signature_id FK_NULL
        BIGINT recorded_by_user_id FK
    }
    TICKET_WORK_RESPONSIBILITIES {
        BIGINT responsibility_id PK
        BIGINT ticket_id FK
        BIGINT assignment_id FK
        BIGINT responsible_user_id FK
        DATETIME completed_at
    }
    TICKET_WORK_LOGS {
        BIGINT work_log_id PK
        BIGINT ticket_id FK
        BIGINT responsibility_id FK
        BIGINT contributor_user_id FK
        DATETIME started_at
    }
    USER_WORKLOAD_PREFERENCES {
        BIGINT user_id PK_FK
        VARCHAR visibility
    }
    PROFILE_TICKET_SELECTIONS {
        BIGINT user_id PK_FK
        BIGINT ticket_id PK_FK
        DATETIME selection_expires_at
    }
    TICKET_WAIT_INTERVALS {
        BIGINT wait_interval_id PK
        BIGINT ticket_id FK
        VARCHAR wait_type
        BOOLEAN sla_qualifies
        DATETIME started_at
        DATETIME ended_at
    }
    TICKET_INTERRUPTIONS {
        BIGINT interruption_id PK
        BIGINT paused_ticket_id FK
        BIGINT higher_priority_ticket_id FK
        BIGINT department_id FK
        BIGINT technician_user_id FK
        BIGINT authorizing_hod_user_id FK
        BIGINT qualifying_duration_seconds
    }
    APPROVAL_BATCHES {
        BIGINT approval_batch_id PK
        BIGINT created_by_user_id FK
        BIGINT department_id FK
        VARCHAR batch_status
        DATETIME created_at
        BIGINT confirmed_by_user_id FK_NULL
        DATETIME confirmed_at
        DATETIME cancelled_at
    }
    APPROVAL_BATCH_ITEMS {
        BIGINT approval_batch_item_id PK
        BIGINT approval_batch_id FK
        BIGINT ticket_id FK
        BIGINT ticket_approval_stage_id FK
        BIGINT selected_ticket_revision_id FK
        VARCHAR selected_ticket_status
        DATETIME selected_ticket_updated_at
        CHAR selected_priority_code FK
        VARCHAR selected_stage_status
        VARCHAR preview_result
        VARCHAR preview_reason
        BIGINT approval_decision_id FK_NULL
        VARCHAR outcome
    }
    NOTIFICATIONS {
        BIGINT notification_id PK
        BIGINT recipient_user_id FK
        BIGINT ticket_id FK_NULL
        DATETIME created_at
        DATETIME read_at
    }
    EXPORT_JOBS {
        BIGINT export_job_id PK
        BIGINT requested_by_user_id FK
        BIGINT department_id FK_NULL
        VARCHAR export_scope
        JSON filters
    }
    EXPORT_AUDIT_EVENTS {
        BIGINT export_audit_event_id PK
        BIGINT export_job_id FK
        BIGINT actor_user_id FK
        VARCHAR event_code
    }
    SYSTEM_AUDIT_EVENTS {
        BIGINT system_audit_event_id PK
        BIGINT actor_user_id FK_NULL
        VARCHAR entity_type
        BIGINT entity_id
    }
    SYSTEM_SETTINGS {
        VARCHAR setting_key PK
        JSON setting_value
        BIGINT updated_by_user_id FK_NULL
    }

    DEPARTMENTS ||--o{ USERS : home_department
    USERS ||--o{ USER_ROLE_ASSIGNMENTS : receives
    ROLES ||--o{ USER_ROLE_ASSIGNMENTS : grants
    DEPARTMENTS o|--o{ USER_ROLE_ASSIGNMENTS : scopes
    USERS ||--o{ PERMISSION_GRANTS : receives
    PERMISSIONS ||--o{ PERMISSION_GRANTS : names
    DEPARTMENTS o|--o{ PERMISSION_GRANTS : scopes
    USERS ||--o{ USER_ROLE_ASSIGNMENTS : grants_or_revokes
    USERS ||--o{ PERMISSION_GRANTS : grants_or_revokes

    TICKET_REQUEST_TYPES ||--o{ SLA_POLICY_TARGETS : configures
    TICKET_PRIORITIES ||--o{ SLA_POLICY_TARGETS : configures
    SLA_POLICY_VERSIONS ||--|{ SLA_POLICY_TARGETS : contains
    DEPARTMENTS ||--o{ TICKETS : requested_from
    DEPARTMENTS ||--o{ TICKETS : received_by
    USERS ||--o{ TICKETS : requests
    TICKET_REQUEST_TYPES ||--o{ TICKETS : classifies
    TICKET_CATEGORIES ||--o{ TICKETS : categorizes
    TICKET_CLASSIFICATIONS ||--o{ TICKETS : classifies
    TICKET_PRIORITIES ||--o{ TICKETS : prioritizes
    TICKETS ||--|{ TICKET_REVISIONS : has_revisions
    USERS ||--o{ TICKET_REVISIONS : authors
    TICKETS ||--o{ TICKET_DEPARTMENT_OWNERS : has_information_owners
    DEPARTMENTS ||--o{ TICKET_DEPARTMENT_OWNERS : owns_information

    TICKETS ||--o| TICKET_SLA_SNAPSHOTS : has_one_initial_snapshot
    SLA_POLICY_VERSIONS ||--o{ TICKET_SLA_SNAPSHOTS : source_policy
    SLA_POLICY_TARGETS ||--o{ TICKET_SLA_SNAPSHOTS : source_target
    USERS ||--o{ TICKET_SLA_SNAPSHOTS : captures
    TICKET_SLA_SNAPSHOTS ||--o| TICKET_SLA_DEADLINES : establishes
    TICKET_SLA_DEADLINES ||--o{ TICKET_SLA_ADJUSTMENTS : adjusted_by
    TICKET_INTERRUPTIONS o|--o| TICKET_SLA_ADJUSTMENTS : adjustment_source
    USERS ||--o{ TICKET_SLA_ADJUSTMENTS : applies

    APPROVAL_POLICY_VERSIONS ||--|{ APPROVAL_POLICY_STAGES : contains
    TICKETS ||--o{ APPROVAL_CYCLES : has_cycles
    TICKET_REVISIONS ||--o{ APPROVAL_CYCLES : evaluated_in
    APPROVAL_POLICY_VERSIONS ||--o{ APPROVAL_CYCLES : selected_for_cycle
    APPROVAL_CYCLES ||--|{ TICKET_APPROVAL_STAGES : snapshots
    APPROVAL_POLICY_STAGES ||--o{ TICKET_APPROVAL_STAGES : source_rule
    TICKET_DEPARTMENT_OWNERS o|--o{ TICKET_APPROVAL_STAGES : owner_stage
    DEPARTMENTS ||--o{ TICKET_APPROVAL_STAGES : responsible_department
    TICKET_APPROVAL_STAGES ||--o{ TICKET_APPROVAL_DECISIONS : records
    USERS ||--o{ TICKET_APPROVAL_DECISIONS : decides
    USER_ROLE_ASSIGNMENTS o|--o{ TICKET_APPROVAL_DECISIONS : authority_at_decision

    TICKETS ||--o{ TICKET_ASSIGNMENTS : assigned_over_time
    USERS ||--o{ TICKET_ASSIGNMENTS : assignee
    USER_ROLE_ASSIGNMENTS ||--o{ TICKET_ASSIGNMENTS : assignment_authority
    TICKETS ||--o{ TICKET_STATUS_HISTORY : history
    USERS o|--o{ TICKET_STATUS_HISTORY : acts
    TICKETS ||--o{ TICKET_RESOLUTIONS : resolved_over_time
    TICKET_ASSIGNMENTS ||--o{ TICKET_RESOLUTIONS : work_assignment
    USERS ||--o{ TICKET_RESOLUTIONS : resolves
    USERS o|--o{ TICKET_RESOLUTIONS : verifies
    TICKETS ||--o{ TICKET_COMMENTS : has
    USERS ||--o{ TICKET_COMMENTS : writes
    TICKETS ||--o{ TICKET_ATTACHMENTS : has
    USERS ||--o{ TICKET_ATTACHMENTS : uploads

    PHYSICAL_DOCUMENT_POLICY_VERSIONS ||--|{ PHYSICAL_DOCUMENT_POLICY_RULES : contains
    TICKET_REQUEST_TYPES ||--o{ PHYSICAL_DOCUMENT_POLICY_RULES : applies_to
    TICKET_CLASSIFICATIONS ||--o{ PHYSICAL_DOCUMENT_POLICY_RULES : applies_to
    PHYSICAL_FORM_TEMPLATES ||--|{ PHYSICAL_FORM_TEMPLATE_VERSIONS : versions
    TICKETS ||--o| TICKET_DOCUMENT_REQUIREMENTS : snapshots_gate
    PHYSICAL_DOCUMENT_POLICY_RULES o|--o{ TICKET_DOCUMENT_REQUIREMENTS : source_rule
    TICKETS ||--o{ TICKET_PHYSICAL_FORMS : generates
    TICKET_REVISIONS ||--o{ TICKET_PHYSICAL_FORMS : represents
    PHYSICAL_FORM_TEMPLATE_VERSIONS ||--o{ TICKET_PHYSICAL_FORMS : renders
    TICKET_PHYSICAL_FORMS ||--o{ TICKET_PHYSICAL_SIGNATURES : evidenced_by
    USERS o|--o{ TICKET_PHYSICAL_SIGNATURES : signs
    USERS ||--o{ TICKET_PHYSICAL_SIGNATURES : records
    TICKETS ||--o{ EMERGENCY_AUTHORIZATIONS : emergency_actions
    USERS ||--o{ EMERGENCY_AUTHORIZATIONS : authorizes
    PERMISSION_GRANTS ||--o{ EMERGENCY_AUTHORIZATIONS : authorizes_scope
    EMERGENCY_AUTHORIZATIONS ||--o{ EMERGENCY_RATIFICATIONS : ratified_by_events
    TICKET_PHYSICAL_FORMS o|--o{ EMERGENCY_RATIFICATIONS : evidence_form
    TICKET_PHYSICAL_SIGNATURES o|--o{ EMERGENCY_RATIFICATIONS : evidence_signature
    USERS ||--o{ EMERGENCY_RATIFICATIONS : records

    TICKETS ||--o{ TICKET_WORK_RESPONSIBILITIES : allocates
    TICKET_ASSIGNMENTS ||--o{ TICKET_WORK_RESPONSIBILITIES : assigns
    USERS ||--o{ TICKET_WORK_RESPONSIBILITIES : responsible_person
    TICKET_WORK_RESPONSIBILITIES ||--o{ TICKET_WORK_LOGS : supported_by
    USERS ||--o{ TICKET_WORK_LOGS : contributes
    USERS ||--o| USER_WORKLOAD_PREFERENCES : chooses
    USERS ||--o{ PROFILE_TICKET_SELECTIONS : selects
    TICKETS ||--o{ PROFILE_TICKET_SELECTIONS : selected_for_profile
    TICKETS ||--o{ TICKET_WAIT_INTERVALS : waits
    TICKETS ||--o{ TICKET_INTERRUPTIONS : paused_ticket
    TICKETS ||--o{ TICKET_INTERRUPTIONS : higher_priority_ticket
    USERS ||--o{ TICKET_INTERRUPTIONS : technician
    USERS ||--o{ TICKET_INTERRUPTIONS : authorizing_hod
    DEPARTMENTS ||--o{ TICKET_INTERRUPTIONS : same_department

    APPROVAL_BATCHES ||--|{ APPROVAL_BATCH_ITEMS : contains
    TICKETS ||--o{ APPROVAL_BATCH_ITEMS : individually_processed
    TICKET_APPROVAL_STAGES ||--o{ APPROVAL_BATCH_ITEMS : stage
    TICKET_REVISIONS ||--o{ APPROVAL_BATCH_ITEMS : selected_revision
    TICKET_PRIORITIES ||--o{ APPROVAL_BATCH_ITEMS : selected_priority
    TICKET_APPROVAL_DECISIONS o|--o| APPROVAL_BATCH_ITEMS : successful_decision
    USERS ||--o{ APPROVAL_BATCHES : creates
    USERS o|--o{ APPROVAL_BATCHES : confirms
    USERS o|--o{ APPROVAL_BATCHES : cancels
    DEPARTMENTS ||--o{ APPROVAL_BATCHES : scoped_to
    USERS ||--o{ NOTIFICATIONS : receives
    TICKETS o|--o{ NOTIFICATIONS : about
    USERS ||--o{ EXPORT_JOBS : requests
    DEPARTMENTS o|--o{ EXPORT_JOBS : optional_scope
    EXPORT_JOBS ||--o{ EXPORT_AUDIT_EVENTS : audited_by
    USERS ||--o{ EXPORT_AUDIT_EVENTS : acts
    USERS o|--o{ SYSTEM_AUDIT_EVENTS : acts
    USERS o|--o{ SYSTEM_SETTINGS : updates
```

`USER_ROLE_ASSIGNMENTS` and `PERMISSION_GRANTS` retain revocation history;
their generated-column unique indexes prevent duplicate current grants in the
same scope and enforce at most one current HOD assignment per department.
Cross-row eligibility (including same-ticket owner, current grant scope,
current HoD, gate completion and the sole receiver relationship) is also
validated transactionally by the service.
