# EITMS Database Design

This directory contains a proposed MySQL 8.0.46 schema and fictional seed data
for EITMS. These scripts have **not** been executed against any MySQL server.
Review them and take an appropriate backup before choosing to run them.

## Project context

The inspected project is a Java 21 Maven WAR using Jakarta Servlet 6.0 and
MySQL Connector/J 9.5. It currently has no database Java code or SQL scripts.
The existing `src/main/resources/db.properties.example` uses the database name
`eitms`; this schema targets the requested database name `eitms_db`. That
existing configuration was intentionally not changed. Reconcile the names
before a future JDBC implementation.

## Table overview

| Table | Purpose and key relationships |
|---|---|
| `departments` | Department identity, active flag and designated HoD. An active department must reference a HoD user in that same department. |
| `roles` | Primary role codes: `ADMIN`, `HOD`, `EMPLOYEE` and `TECHNICIAN`. |
| `users` | Department/role membership, unique employee code and email, optional password hash. A global administrator has no department or employee code; other roles require both. |
| `ticket_categories` | Organisation-wide category codes and labels. |
| `tickets` | Request, lifecycle state, priority, SLA snapshot, resolution and lifecycle timestamps. Requesters are constrained to employees in the ticket's department. |
| `ticket_assignments` | Append-only assignment periods. Assignees must be same-department employees or technicians; assigners must be same-department HoDs. |
| `ticket_approvals` | HoD decision history. A rejected decision requires a reason. |
| `ticket_comments` | Multiple requester-visible or internal comments per ticket. |
| `ticket_attachments` | Attachment metadata and a unique server storage key; file content is stored outside MySQL. |
| `ticket_history` | Append-only ticket event/status history with optional JSON details. |
| `notifications` | User notifications, optionally linked to a ticket, with read timestamps. |
| `system_settings` | JSON-valued settings, including the demonstration SLA targets. |
| `ticket_interruptions` | HoD-authorised technician interruptions, timestamps, status and qualifying duration. |

Entity IDs use unsigned `BIGINT` where appropriate. All tables use InnoDB and
`utf8mb4_0900_ai_ci`. `DATETIME(6)` values are UTC by convention; the SQL scripts
set their own session time zone to UTC. The future application must also use UTC
for JDBC sessions and convert UTC timestamps to IST (`Asia/Kolkata`) only for
display.

## Important constraints and indexes

- Unique keys enforce department/category codes, ticket numbers, user emails
  and non-null employee codes.
- Composite foreign keys enforce same-department requesters, HoD approvers and
  assigners, eligible assignees, interruption participants, comment authors,
  attachment uploaders and ticket-history actors.
- The department's designated HoD reference also enforces that the referenced
  user has the `HOD` role and belongs to that department. A department can be
  inserted inactive while its initial HoD is being provisioned; activating it
  requires its HoD reference.
- Approval, assignment and interruption records enforce that the actor has
  the HoD role in the same department. The application must also compare that
  actor with the department's current `hod_user_id` when authorizing a new
  action; historical rows retain the HoD who performed the action if the
  department's designated HoD later changes.
- Generated-column unique indexes permit no more than one active assignment
  per ticket and one active interruption per paused ticket or technician.
- Indexes cover department/status/date, priority/status, SLA deadlines,
  requester history, assignee work queues, approval history, ticket comments,
  attachments, audit history and notification queues.
- Foreign keys use `RESTRICT`; there are no cascading deletes. Ordinary
  application operations should not delete tickets. Preserve audit records by
  appending events rather than updating or deleting history rows.
- SQL constraints enforce role and department relationships. At runtime, the
  application must additionally verify current ticket state and active
  assignments within transactions; foreign keys alone cannot prove that a
  technician was assigned to both tickets at the instant an interruption began
  or that an otherwise valid HoD is the department's current designated HoD.

## Lifecycle and approval flow

`tickets.status` supports `DRAFT`, `SUBMITTED`, `PENDING_HOD_APPROVAL`,
`APPROVED`, `REJECTED`, `ASSIGNED`, `IN_PROGRESS`, `ON_HOLD`, `RESOLVED`,
`PENDING_VERIFICATION` and `CLOSED`. `tickets.priority` supports P1 through P4.
Each approval decision is a separate `ticket_approvals` row; a rejection needs
a reason. Each assignment is a separate `ticket_assignments` row. To reassign,
close the existing assignment and insert the next assignment in the same
transaction. The HoD, department and eligible assignee relationships are
constrained in the schema. Admin is not part of the ordinary ticket approval
or assignment chain.

## Demonstration SLA values

The seed inserts configurable demonstration targets in minutes:

| Priority | Demonstration target |
|---|---:|
| P1 | 240 minutes (4 hours) |
| P2 | 480 minutes (8 hours) |
| P3 | 1440 minutes (24 hours) |
| P4 | 4320 minutes (72 hours) |

These are illustrative values, not organisational commitments. On submission,
the application should read the configured value, snapshot it into the ticket,
and record both the original `sla_base_deadline_at` and current
`sla_deadline_at`. A later settings change should not rewrite existing ticket
snapshots.

## Authorized interruption and SLA adjustment

`ticket_interruptions` records the paused ticket, higher-priority ticket,
technician, authorizing HoD, authorization/start/resolution/resumption times,
qualifying seconds, and interruption status. `interruption_reason` explains
why the HoD authorized the interruption. The separate
`post_resolution_delay_reason` explains why the technician did not resume the
paused ticket immediately after the higher-priority ticket was resolved. When
actual resumption is later than that resolution, a non-empty delay reason is
required by a table check. Both tickets and both people must be in the same
department; role codes are constrained to technician and HoD respectively.
Only rows with recorded authorization can exist.

The qualifying duration runs from the actual interruption start through actual
resumption, including any time after the higher-priority ticket is resolved:

```text
qualifying_duration_seconds =
    TIMESTAMPDIFF(SECOND, interruption_started_at, actual_resumption_at)

post_resolution_delay_seconds =
    TIMESTAMPDIFF(SECOND, higher_priority_ticket_resolved_at,
                  actual_resumption_at)
```

The post-resolution delay is included in the qualifying duration. If it is
positive, the application records its reason in
`post_resolution_delay_reason`; it remains distinct from the original
`interruption_reason`.

For the demonstration workflow, the application must perform the following
SLA adjustment atomically:

1. Begin a transaction and lock the interruption record.
2. Verify the interruption is `COMPLETED` and
   `sla_adjustment_applied_at` is `NULL`. If it is already non-`NULL`, do not
   apply the adjustment again.
3. Calculate qualifying duration from interruption start through actual
   resumption, and validate/store the post-resolution delay and its reason
   when applicable.
4. Lock the paused ticket and add the qualifying duration to its existing
   `sla_adjustment_seconds`.
5. Recalculate `sla_deadline_at` from the unchanged
   `sla_base_deadline_at` plus the updated cumulative adjustment seconds.
6. Set `ticket_interruptions.sla_adjustment_applied_at`.
7. Record the application in `ticket_history`.
8. Commit the interruption, ticket, and history updates together. Roll back
   the whole transaction on failure.

The interruption table check requires a completed row's qualifying duration
to equal `TIMESTAMPDIFF(SECOND, interruption_started_at, actual_resumption_at)`.
Cancelled interruptions have zero qualifying duration. Only properly
authorized interruptions qualify for SLA protection. The application must use
row locks and the applied-at marker to prevent duplicate adjustments.

The fictional seed interruption starts three hours before its statement's
`UTC_TIMESTAMP(6)`, resolves the P1 two hours before, and resumes the P2
90 minutes before. It therefore has 5,400 qualifying seconds and a
1,800-second post-resolution delay. The seed includes a fictional delay reason
and an applied-at timestamp. The P2 ticket's adjusted deadline is its original
base deadline plus 5,400 seconds.

## Password and seed-data handling

`seed_data.sql` contains only invented demonstration identities using the
reserved `.invalid` domain. It inserts `NULL` into `password_hash`; these users
are deliberately not ready to authenticate. Provision an approved password
hash through a secure setup flow before enabling any account. Never place
plaintext passwords in SQL, source control, or logs.

## Script use and operational cautions

The intended order, when separately approved, is:

1. Review and run `schema.sql`.
2. Review and run `seed_data.sql` once against the intended database.

For example, from a MySQL client, an operator could use
`mysql -u <account> -p < database/schema.sql` and then
`mysql -u <account> -p < database/seed_data.sql`. The schema uses
`CREATE DATABASE IF NOT EXISTS` but does not drop existing databases/tables.
Table creation will fail if a same-named table already exists; inspect an
existing database rather than trying to overwrite it. The seed is a one-time
insert script and is not idempotent.

The audit append-only rule is an application/database-privilege responsibility:
future application credentials should have `SELECT` and `INSERT`, but not
`UPDATE` or `DELETE`, on `ticket_history`. No application authentication,
JDBC connectivity, database deployment, or migration runner is implemented by
these files.
