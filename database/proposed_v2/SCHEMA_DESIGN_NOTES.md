# EITMS proposed v2 — schema design notes

## Status and safe use

This is a fresh MySQL 8.0.46 schema proposal based on the approved architecture,
not an implementation or migration. The DDL and seed data have not been
executed, and no database was accessed. The schema contains 50 InnoDB tables.
It creates `eitms_db` if absent, does not drop objects, and is not an
idempotent migration: use only against an intentionally prepared fresh
database after independent review. The fictional seed script assumes the
schema has already been created and must not be rerun against populated data.

The seed contains invented identities, email addresses, requests, history and
configuration only. It has no password hashes, no login-ready accounts and no
real SLA commitments. Its 48-calendar-hour P3 baseline, differing
request-type/priority examples and `TICKET_SUBMITTED` clock-start event are
illustrative seed configuration, not production policy. All persisted
`DATETIME(6)` values are UTC by convention.

## Model and cardinality decisions

- **Identity and authorization:** `users` is the stable person/account record.
  `roles` and `permissions` are catalogues. `user_role_assignments` is the
  many-to-many user/role junction and `permission_grants` records scoped
  action authority. Each assignment is organization- or department-scoped;
  separate records allow multiple roles and different permissions by
  department without widening access implicitly. Receiving-processing staff
  use a scoped permission, not a fifth primary role. Revocation preserves
  history and does not delete the user or prior ticket activity.
- **Tickets and departments:** each `tickets` row has one requesting
  department FK and one non-null receiving department FK. This gives exactly
  one receiving department per ticket. `ticket_department_owners` separately
  associates zero or more information-owning departments with a ticket
  (many-to-many). A service transaction must prevent an owner department from
  being treated as or overriding the requester/receiver, and must require all
  configured owner decisions before receiving-department processing.
- **Content and approvals:** a ticket has one or more immutable
  `ticket_revisions`. Each `approval_cycles` row references exactly one
  revision and a versioned approval policy. A cycle has one or more concrete
  `ticket_approval_stages`; decisions are separate records and retain actor,
  scoped role assignment, result, remark and time. Information-owner decisions
  are represented independently by participant-linked stages. New revisions
  and cycles do not erase rejection reasons or prior decisions.
- **Assignments and contribution:** tickets have assignment history, with at
  most one current assignment enforced by a generated-column unique key.
  `ticket_work_responsibilities` records an individual's defined
  responsibility under an assignment; `ticket_work_logs` references that
  same responsible user and ticket. This supports distinct-ticket handled
  counts and person-specific completion evidence without treating department
  closure as personal completion. Reopening retains earlier resolution rows.
- **Physical documentation and emergencies:** policy versions/rules feed a
  per-ticket `ticket_document_requirements` snapshot. Forms are versioned and
  tied to a ticket revision; physical signatures/receipts are separate
  records tied to the same ticket and form. Emergency authorizations,
  permission grants and ratification events are distinct. A Critical ticket
  may be digitally approved while the normal-work gate remains pending.
- **SLA:** policy versions contain targets by request type and priority.
  Each submitted ticket gets exactly one `ticket_sla_snapshots` row, unique
  by ticket and tied to the exact target tuple and ticket request-type/priority
  tuple. A draft may have no snapshot; the first-submission transaction must
  create the snapshot and one `ticket_sla_deadlines` row atomically.
  Resubmissions, approval cycles and reopen events continue to reference that
  same snapshot. The original base deadline is retained; authorized
  `ticket_sla_adjustments` are append-only and the effective deadline is a
  projection of the base plus qualifying adjustments. Adjustment insert,
  cumulative amount/deadline update, interruption state and audit/history
  event must commit or roll back together.
- **Interruption:** `ticket_interruptions` references the paused and higher
  priority tickets and records authorization, start, higher-priority
  resolution, actual resumption, separate post-resolution delay reason and
  qualifying duration. Its duration ends at actual resumption, not at the
  higher-priority ticket's resolution. A unique nullable interruption FK and
  idempotency key prevent duplicate SLA adjustments.
- **Bulk approvals:** a batch parent moves from preview to confirmation and
  processing; each item stores selected ticket revision/status/update time,
  priority and stage status, plus preview eligibility/staleness and reason.
  The parent records its creator, confirming HoD and (if cancelled) cancelling
  user separately.
  The selected revision and ticket-update time let the server detect changes
  since selection. A confirmation does not make items atomic as a group:
  each eligible item is revalidated and processed through the individual
  approval service; each success has its own decision and notification, while
  skipped/failed items retain reasons. A cancelled preview has no approval
  decisions.
- **Sharing, notification and exports:** one workload preference per user
  controls private, summary-only or summary-plus-selected-ticket sharing;
  selections are an expiring user/ticket junction. Notifications are
  recipient-specific. Export jobs record the requested scope/filter and have
  one-to-many audit events. Scope and field-level redaction are enforced by
  the server, not trusted from a caller-supplied filter.

## Integrity and enforcement boundaries

### Enforced structurally in the DDL

- InnoDB foreign keys use restrictive deletes to preserve referenced history.
- Unique keys prevent duplicate ticket numbers, revisions, scoped active
  assignments/grants, owner departments per ticket, one active HOD grant per
  department, one current assignment per ticket, one SLA snapshot per ticket,
  duplicate interruption/idempotency adjustments, and reuse of one approval
  decision by multiple batch items.
- Composite foreign keys tie approval decisions to their ticket/stage, work
  logs to the responsible user/ticket, forms/signatures/ratifications to the
  same ticket, batch items to their selected revision/ticket and their
  decision's exact stage, and assignments to the ticket's one receiving
  department.
- Checks enforce simple row-local requirements such as valid scope/null
  combinations, rejection remarks, document requirement/signature counts,
  date order, positive SLA targets and interruption duration consistency.
- `ticket_sla_deadlines.ticket_id` is both the primary key and FK to the unique
  ticket snapshot, giving at most one deadline row per snapshot.

### Must be enforced by authorized transactional services

Foreign keys and `CHECK` constraints cannot enforce all cross-row/business
rules. The application must, under appropriate row locks and least-privilege
credentials:

1. Require exactly one initial SLA snapshot and deadline when first submitting
   a ticket. The unique key gives **at most** one; it cannot require a child
   row for every submitted parent.
2. Keep the original snapshot, original deadline, revisions, approval
   decisions, resolution details/closure events and audit history intact.
   Verification fields may change only through explicit audited transitions.
   Only the effective deadline projection may be recalculated. Use separate
   database privileges for append-only tables and tightly controlled update
   access for projection/workflow rows.
3. Check current account status, assignment/grant validity, role code, scope,
   department, effective dates and the actor's authorization at the time of
   action. `valid_until` does not change a generated active-grant key by
   itself; an expiry/revocation process must set `revoked_at` transactionally
   before a replacement grant can occupy the same unique scope.
4. Require the active HoD, requester, owner approver and processing
   permission to match their ticket/department scope. A department grant
   never implies organization-wide access. Ensure active departments have
   their required authorized HoD.
5. Prevent assignment/work-start for a ticket whose required physical
   documentation is still pending, except for a separately authorized
   emergency action. Keep pending emergency ratification visible and enforce
   configured closure/ratification policy.
6. Require every mandatory approval stage to be satisfied before approval
   completion/receiving-department processing; never let a receiver override
   an information owner's refusal.
7. Enforce legal lifecycle transitions, mandatory reopen reasons,
   requester notifications, preserved resolution/closure history, and
   configurable reopen SLA treatment without resetting the original
   snapshot/deadline.
8. For a batch, record its preview, require explicit confirmation, compare
   ticket/stage snapshots to current values, show every eligibility reason,
   revalidate immediately before each commit, call the same approval service
   as an individual decision, and preserve partial success. Cancellation
   changes no ticket or decision.
9. Count handled and completed work as distinct tickets from genuine
   assignment/responsibility records; do not inflate counts for reassignment,
   repeated completion or reopening. Keep HoD approvals separate from work
   contribution.
10. Compute and authorize export scope and allowed fields on the server,
    exclude protected fields from ordinary users, and record request,
    completion/failure, actor, scope and outcome in audit events.
11. Apply least-privilege storage access, attachment validation, retention,
    encryption, session/identity security, audit access restrictions and
    notification delivery controls.

Use one database transaction for each lifecycle/approval/assignment action
and its associated state projection, history, notification record and audit
record where feasible. If delivery is decoupled, use a durable outbox/event
so a committed notification is not silently lost.

## Policy decisions intentionally not embedded

The schema allows configuration and records decisions without deciding these
organizational policies:

- The exact production target for each request-type/priority exception to the
  approved 48-calendar-hour default, the clock-start event, stop/pause
  qualification and any authorized priority-specific overrides. Calendar
  hours include weekends and holidays; do not convert the default to working
  hours.
- Which Major request types require physical forms, required signature
  counts, evidence/retention periods, acceptable formal receipt evidence and
  form-generation/retention procedures.
- Emergency-authorizing roles/persons, scope, ratification deadline,
  ratifier eligibility, overdue escalation and whether closure is blocked
  until ratification.
- Reopening SLA adjustment policy, if any; it must not overwrite the initial
  snapshot or automatically reset the original deadline.
- Which revised requests are material enough to invalidate prior approvals,
  and whether requester resubmission after rejection is permitted in each
  category.
- Exact role-granting authority, delegation/acting-HoD rules and department
  lifecycle/HoD coverage.
- Profile visibility defaults and permitted selected-ticket fields;
  exportable columns by role, retention and redaction rules; notification
  channels and retention.
- Attachment/form evidence retention, permitted storage location, file-size
  limits and legal/audit retention obligations.

These are policy/configuration inputs, not unresolved structural choices
about multiple scoped roles, one receiver per ticket or one immutable initial
SLA snapshot per ticket.

## Seed data notes

`seed_data.sql` supplies fictional examples of multiple scoped roles, a
Critical ticket with digital approval but a pending physical gate, an
emergency exception awaiting ratification, a ratified emergency, a
cross-department request with two independent owner approvals, rejected
resubmission, reopening with preserved resolution, an interruption through
actual resumption, a mixed-success/stale bulk batch, work contributions,
notifications, scoped export audit and system audit. Sample accounts have
`password_hash = NULL`; provision credentials through a secure identity
workflow, never by copying a seed value.

Static review is not a substitute for executing the DDL against the target
MySQL version in an isolated test database. Such execution was explicitly
outside the scope of this proposal.
