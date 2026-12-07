# EITMS Requirements and Architecture Specification

**Status:** Authoritative requirements baseline for fresh database design; implementation approval is separate.  
**Product:** Enterprise Internal Ticket Management System (EITMS)  
**Audience:** Product reviewers, future implementation agents, developers and testers.

## How to read this document

- **Confirmed requirement** means explicitly required for the product.
- **Configurable policy** means an administrator-controlled value or workflow rule; a default must not be mistaken for an organisation-wide commitment.
- **Implementation recommendation** means a design approach intended to satisfy the requirements while preserving the approved stack.
- **Open decision** means the requirement is not sufficiently specified to implement without a product or organisational decision.

The requirements in this document define desired behaviour. The current project files describe only the initial deployment baseline and are not, by themselves, proof that a feature has been implemented.

## 1. Product overview and objectives

EITMS is a single-organisation internal request and ticket-management application serving multiple departments. It must support ordinary departmental support, approval and assignment workflows, cross-department requests, priority-based work reallocation, physical approval records, workload visibility, auditability and role-scoped reporting.

### Objectives

1. Provide one traceable record for each request from draft or submission through verification and closure.
2. Keep requesting, receiving/processing and information-owning department responsibilities distinct.
3. Enforce department and role permissions on the server for every read and state-changing action.
4. Preserve approval, assignment, work, document, interruption and audit history.
5. Make configured SLA targets and authorised adjustments explainable and reproducible.
6. Support a local, offline demonstration after dependencies and application assets have been installed.

### Out of scope for the initial specification

- Replacing the approved Java/JSP/Servlet, JDBC, Maven, Tomcat or MySQL stack.
- Introducing Spring Boot, React, Angular, Node.js, PHP, MongoDB or Docker.
- Deciding organisation-specific approval authorities, emergency authorities, disclosure rules or final SLA values that have not been supplied.
- Treating fictional seed identities or demonstration SLA values as real organisational data or commitments.

## 2. Confirmed architecture and technology stack

### Confirmed stack

- Java JDK 21.
- JSP and Jakarta Servlets using Jakarta EE 10 APIs.
- Apache Tomcat 10.1.
- MySQL 8.0.46 and JDBC.
- Maven.
- MVC architecture with DAO and service layers.
- Bootstrap 5, HTML, CSS and JavaScript.
- BCrypt password hashing.
- Git/GitHub, VS Code and GitHub Copilot Agent Mode.

The application must remain usable without a live external asset service during an offline demonstration. Package required front-end assets locally.

### Recommended application layers

1. **Presentation:** JSP views, shared layout fragments, accessible HTML and locally packaged Bootstrap assets.
2. **Web/controller:** Jakarta Servlets for request routing, validation entry points, authentication checks and response selection.
3. **Service:** Transactional use cases and authorization rules; this is the authoritative location for workflow transitions and cross-record policy validation.
4. **DAO/repository:** Prepared JDBC statements, explicit transaction boundaries and row locking where required.
5. **Database:** MySQL/InnoDB schema with foreign keys, indexes, constrained status/role data and append-only history conventions.

JSP should render prepared view data and should not contain business rules or database access. State changes use POST requests and redirect/forward only after the service has reported its committed outcome.

## 3. Role-permission matrix

All permissions below are enforced server-side. Hiding a link or button is not authorization.
The columns describe role capabilities, not mutually exclusive user account types: a user may hold multiple authorized role assignments, each constrained to its assigned organizational or department scope.

| Capability | ADMIN | HOD | EMPLOYEE | TECHNICIAN |
|---|---|---|---|---|
| Manage departments, users and role assignments | Organisation-wide | No | No | No |
| Configure categories, approval policies and SLA settings | Organisation-wide | No | No | No |
| Submit and track own requests | Optional only if separately authorized; not an approval bypass | As an employee only if separately assigned that capability | Own requests | No, unless separately authorized as requester |
| View/manage departmental tickets | Organisation-wide only where permitted by policy | Own department | Own tickets and permitted progress | Assigned tickets and permitted work history |
| Approve/reject ordinary departmental requests | No ordinary approval authority by virtue of ADMIN | Own department and approval stage only | No | No |
| Assign/reassign ticket work | No ordinary departmental assignment authority | Own department; eligible technicians or employees | No | No |
| Perform assigned work and record resolution | No by virtue of ADMIN | Only if separately assigned eligible work | Only if separately assigned eligible work | Assigned tickets |
| Authorize workload interruption | No by virtue of ADMIN | Own department, subject to policy | No | Participates; does not authorize own interruption |
| Verify resolution/reopen with reason | No by virtue of ADMIN | Own department | No; may provide follow-up or verification feedback if enabled | No |
| View organisation-wide reports/audit | As permitted by policy | No; own-department scope | Own-ticket scope | Assigned/work scope |
| Export reports | Organisation-wide data permitted by policy | Own department | Own tickets/history | Assigned work/resolution/workload |
| Control workload-profile visibility | Own profile | Own profile | Own profile | Own profile |

The table shows role capabilities at their maximum applicable scope. For example, ADMIN capabilities are organisation-wide only when the user has an explicit organization-scoped assignment or permission; a department-scoped assignment remains limited to that department.

### Scoped role and permission assignments

- A user may hold multiple authorized assignments among ADMIN, HOD, EMPLOYEE and TECHNICIAN. Assignments are separate from the user identity and are scoped to an organization or a department as appropriate.
- Department-scoped assignments authorize only that department. They do not imply organisation-wide access; organization-wide capabilities require an explicit organization-scoped assignment or permission.
- A user may have different role assignments or permissions in different departments, subject to authorization. A request is authorized only when a current grant covers the action and target scope. Effective permissions are evaluated on the server; multiple assignments do not bypass department checks, combine into unrestricted access or elevate a department grant to organization-wide access.
- Receiving-department processing personnel are not a fifth primary role. Represent their authority as specific permission grants assigned to authorized users within the receiving department.
- Add, revoke or expire assignments without deleting the user or historical ticket, approval, assignment or work records. Preserve assignment history and the actor/time for changes.

## 4. Ticket types, classification and priority

These are separate dimensions and must not be conflated.

### Request type

- Incident
- Service Request
- Access Request
- Change Request
- Information Request
- Cross-Department Request

### Classification

- Routine
- Major
- Critical

### Priority

- P1 — Critical
- P2 — High
- P3 — Medium
- P4 — Low

Examples supplied as requirements: password resets, new-user additions and system logout/account issues are normally routine; a departmental system installation may be major; major infrastructure failure may be critical. Operational impact can make an otherwise routine request critical.

**Configurable policy:** Admin configures request types, categories, classification rules and approval requirements. Priority remains distinct from classification. Classification rules may recommend a priority, but the final priority-setting/override authority and audit requirements need policy confirmation.

## 5. Standard ticket lifecycle

The normal lifecycle is:

`Draft → Submitted → Pending HoD Approval → Approved or Rejected → Assigned → In Progress ↔ On Hold → Resolved → Pending Verification → Closed`

`REOPENED` is an explicit lifecycle state. A reopened ticket proceeds to
`IN_PROGRESS` when its previous assignment remains valid, or to `ASSIGNED`
when a new assignment is required.

### Required transition controls

| Current state | Allowed next state/action | Authority and requirements |
|---|---|---|
| DRAFT | SUBMITTED | Requester submits complete required information. |
| SUBMITTED | PENDING_HOD_APPROVAL | Service records the submission and required approval stages. |
| PENDING_HOD_APPROVAL | APPROVED | Each mandatory approval has succeeded; eligible HoD only. |
| PENDING_HOD_APPROVAL | REJECTED | Authorized HoD decision with a non-empty reason. |
| APPROVED | ASSIGNED | HoD directly assigns an eligible employee or technician in the relevant department. |
| ASSIGNED | IN_PROGRESS | Assigned worker starts work; record work-start time. |
| IN_PROGRESS | ON_HOLD | Permitted worker action with a reason and waiting category. |
| ON_HOLD | IN_PROGRESS | Work resumes; close the corresponding wait interval. |
| IN_PROGRESS | RESOLVED | Assigned worker records resolution details and time. |
| RESOLVED | PENDING_VERIFICATION | Resolution is presented for HoD verification. |
| PENDING_VERIFICATION | CLOSED | HoD verifies resolution; record closure time. |
| RESOLVED or CLOSED | REOPENED | HoD action with a mandatory reason; append history and notify the requester. |
| REOPENED | IN_PROGRESS | Previous assignment is still active, eligible and valid for this ticket. |
| REOPENED | ASSIGNED | A new or replacement assignment is required; HoD assigns within the relevant department. |
| REJECTED | DRAFT | Only when resubmission is enabled by organisational policy; begin a new submission revision. |
| DRAFT (resubmission revision) | SUBMITTED | Create a new approval cycle; never overwrite or silently reuse the rejected cycle. |

The table is a constrained baseline, not permission for arbitrary status updates. Implement a transition service that validates current state, actor, department, required fields and policy before updating the ticket and appending history in one transaction. Rejections, assignments/reassignments, holds, resolution, verification and reopening require corresponding reason/detail records where specified.

### Reopening and resubmission records

- An HoD may reopen a `RESOLVED` or `CLOSED` ticket only with a non-empty reason. Record the actor, time, prior status, reason and `REOPENED` event in ticket history, and notify the requester.
- Preserve every previous resolution detail, closure event and approval decision. A later resolution is a new resolution event/version; it must not replace the earlier record. Reopening does not erase the ticket’s approval cycles.
- Return to `IN_PROGRESS` only if the previous assignment is still active, the assignee remains eligible and the assignment still belongs to this ticket and department. Otherwise use `ASSIGNED`; the HoD creates a new assignment record before work resumes.
- SLA handling after reopening is a separate configurable policy. Never automatically reset or overwrite the original base SLA deadline; record any approved reopen adjustment separately.
- If policy permits a rejected request to be revised and resubmitted, retain the same ticket identity and create a new submission revision and approval cycle linked to it. Keep the original rejection and reason immutable. Record new decisions against the new cycle; prior approvals are not reused for a materially changed scope. Treat any explicitly approved reuse for unchanged scope as a separately auditable policy decision.
- Every revision and resubmission references the ticket's one initial SLA snapshot. Resubmission does not create another snapshot, change the original deadline or reset the original SLA commitment.
- Reopening likewise retains the same initial SLA snapshot and original deadline; any separately authorized interruption adjustment remains distinct from both.

Rejected-ticket resubmission availability remains configurable by organisational policy; the relationship and versioning behavior above applies whenever resubmission is enabled.

Track distinct acknowledgement, approval, assignment, work-start, resolution, verification and closure timestamps. Record technician progress and requester follow-up as separate events/comments; do not infer them from the current status alone.

## 6. Cross-department requests and approvals

Model these separately:

- Requesting department and requester.
- Receiving/processing department and its authorised processing personnel.
- Every information-owning department whose information or resources are involved.
- Requesting HoD.
- Each information-owning HoD.
- Every independent approval requirement and its stage.

### Required workflow

1. An employee submits from their requesting department.
2. The requesting HoD approval is obtained.
3. Each required information-owning department independently approves or refuses its disclosure/resource stage.
4. The receiving authority processes only after all mandatory approvals succeed.
5. A refusal by an information-owning department cannot be overridden by the receiving authority.
6. Each approval and refusal is independently auditable and not overwritten by another department’s decision.

Admin configures whether non-sensitive/public information needs an information-owner approval. Do not assume the receiving department’s HoD must approve every request. A HoD may act only for their own department.

**Implementation recommendation:** Represent department participation explicitly (requesting, receiving, information-owning) and link each approval requirement to its responsible department and stage. Snapshot the policy requirements on the ticket so later policy changes do not rewrite old decisions.

Each ticket has exactly one receiving/processing department, distinct from its requesting department, and may have multiple information-owning departments. Each required information-owner approval is an independent stage and decision history. The receiving department may process only after every mandatory approval succeeds and cannot override an information-owning department's refusal. The initial design does not support multiple receiving departments for one ticket.

**Open decisions:** Define information sensitivity/public categories and what happens when one owner’s approval is pending while another owner has refused. The scoped-grant model is confirmed; who may issue, approve, revoke or expire those grants remains an operational policy decision.

## 7. HoD approval centre and bulk approval

### Approval centre

Provide a pending-work list with ticket number, subject, department, priority, age, approval stage and critical/physical-document indicators. Include search, filters, critical-request visibility and a detail view showing information needed for a decision.

### Bulk approval rules

1. **Selection:** The HoD selects multiple tickets from the approval queue. Retain the versions/state tokens shown to the HoD so later changes can be detected; selection itself changes no ticket.
2. **Validation:** The server independently validates each ticket’s current HoD/department authority, status, approval stage, required information, stage-specific physical-document obligations and additional departmental approvals. Detect changes since the queue was loaded. Display each item as eligible or ineligible with a specific reason. Pending physical documents do not by themselves block a digital approval stage; they block only the later transitions defined by the physical-document gate.
3. **Review and confirmation:** Show a preview of every selected ticket, its stage, priority, eligibility and any special requirement (including additional department approvals and physical forms). Show exact eligible and ineligible counts. Require explicit final HoD confirmation. Cancellation makes no changes and creates no approval batch.
4. **Processing:** After confirmation, record a parent batch and item records. Revalidate each eligible ticket immediately before its own commit; do not process stale or ineligible tickets. Process each ticket independently with the same approval service as individual approval, preserving partial success. A common batch remark never substitutes for a mandatory ticket-specific remark.
5. **Results:** Display successful, skipped and failed items separately with a reason for every skipped or failed item. Record the parent batch, each outcome, individual approval history and notifications. Report success only after that item’s transaction commits.

Use conceptual `approval_batches` and `approval_batch_items` records. Persist them only after explicit confirmation; process each item in its own transaction while linking it to the batch. Preserve partial outcomes rather than rolling back unrelated successful approvals.

**Configurable policy/open decision:** Define the maximum batch size and whether common remarks are available. Any policy-required ticket-specific remark remains mandatory even when a common remark is entered.

## 8. SLA rules and deadline calculations

### Confirmed policy direction

- The default target for most tasks is **48 calendar hours**, including weekends and holidays.
- Admin configures targets by priority and request type.
- Do not apply 48 hours indiscriminately to every ticket.
- Do not invent final organisation-specific priority targets.
- Capture exactly one immutable initial SLA snapshot per ticket when it is first submitted. It records the applicable SLA policy/version, the priority and request-type inputs, and the target.
- All later submission revisions, approval cycles, resubmissions and reopenings retain that same snapshot. They must not create or substitute another snapshot.
- Later administrative policy changes do not alter an existing ticket's snapshot.
- Identify and report overdue tickets.

### Deadline model

Store UTC timestamps. Keep the initial policy snapshot, the original/base deadline, and interruption adjustments as distinct data. Record the original deadline derived from the initial snapshot and applicable clock-start rule; preserve it unchanged and traceably. Record authorized interruption adjustments separately. Derive the effective adjusted deadline as:

```text
effective_adjusted_deadline =
    original_base_deadline
    + sum(qualifying authorized SLA-adjustment durations)
```

The original deadline and snapshot are immutable after initial submission. Qualifying interruption durations are recorded separately and included in the sum. Any separately authorized reopen-SLA adjustment, if enabled by policy, must also be recorded as its own qualifying adjustment. An adjusted deadline is a derived/current value, not a replacement for the original deadline or snapshot.

For workload interruptions, qualifying duration is:

```text
TIMESTAMPDIFF(SECOND, interruption_started_at, actual_resumption_at)
```

The interval includes time after the P1 resolution until the P2 work actually resumes. Record the post-resolution delay separately as the difference between P1 resolution and actual resumption; require its reason when resumption is later. Do not count unauthorised delays as SLA protection.

### Separate clocks and waiting periods

Track acknowledgement, approval, assignment, work start, resolution, verification and closure separately. Track time awaiting approval, physical signatures, requester clarification and authorized interruptions as distinct intervals with start/end, category and reason.

**Open decision:** The supplied requirements do not specify which approval, signature, clarification or other waiting intervals pause or extend SLA. Admin-configurable qualification policy is required; until approved, report these intervals separately and do not silently exclude them from elapsed calendar time.

**Open decisions:** Confirm the SLA clock-start event and whether separate acknowledgement/approval targets are needed. The snapshot is captured on first submission; a later priority/type or policy change does not replace it or create a new initial snapshot.

On reopening, do not create a new SLA snapshot or reset the original base deadline. Any additional time after reopening follows a separately configured, audited reopen-SLA policy and is recorded separately from the initial snapshot and authorized interruption adjustments.

## 9. Physical form and signature workflow

- Routine requests are normally submitted and processed online; this does not automatically require a physical signature.
- Major-request signatures apply only to request types or policies configured by Admin.
- Critical requests require physical HoD signatures and a printable form.
- The form includes ticket reference, requester and department, description, justification, impact, priority, risk information and relevant approval/signature sections.
- Record generated form versions; never silently overwrite an earlier version.
- Record signed-form upload or signature receipt against the ticket.
- Digital HoD approval is supported but does not erase critical physical documentation requirements.

### Critical-document gate

1. The employee submits the online Critical ticket; it enters the HoD approval queue.
2. The HoD may review and digitally approve or reject it. This digital decision is recorded as an approval decision and is not a physical signature.
3. After digital approval, generate and retain the formal printable form version.
4. Obtain the required physical HoD signatures and scan the signed form or formally record its receipt. Store physical signature/receipt events separately from digital approval decisions and link them to the form version and ticket.
5. Only after all mandatory physical documentation is recorded may the normal ticket proceed to assignment and work.

While required physical documentation is outstanding, block `APPROVED → ASSIGNED` and block `ASSIGNED → IN_PROGRESS`. A later work start after a hold or reopen is also blocked while the gate is outstanding. The HoD may still review and digitally approve/reject a Critical ticket while documentation is pending. Rejection does not require the ticket to pass the physical gate.

For a selected Major request, apply the same gate only when the effective, snapshotted Admin policy requires it. Routine requests do not require physical signatures by default.

### Emergency exception

An authorized emergency action may begin before physical documentation is complete, but only through a separately recorded emergency path. This exception does not mark the physical-document gate complete or silently convert an emergency action into an ordinary approval/assignment. Record the authorizing person, justification, time, affected ticket and emergency status. Keep the pending physical ratification status visible; obtain and record the required physical form/signature and ratification afterward. Do not allow normal closure while required emergency ratification remains outstanding.

Emergency authority, permissible actions and ratification deadline are configurable policies requiring organisational approval. The person/role permitted to record ratification must also be configured; do not infer it from the emergency authorizer.

**Implementation recommendation:** Store generated form versions, checksums/storage keys, generation actor/time, signature/receipt events and scanned-file metadata separately from ticket comments. Keep uploaded bytes in controlled file storage, not in ordinary ticket text.

**Open decisions:** Define accepted signature/receipt evidence, retention period, who may mark receipt, and the versioning/format rules for printable forms.

## 10. Emergency handling

For an emergency critical incident, an authorized person may take necessary action before physical paperwork is complete. Record emergency justification, authorizing person, time, affected ticket and subsequent physical ratification status. Keep emergency authorization distinct from ordinary approval and physical ratification.

Do not infer who has emergency authority. Make the authority configurable only after the organisation approves the role/person scope, permissible actions, ratification deadline and escalation when ratification is absent.

## 11. Workload interruption and SLA protection

### Confirmed interruption behavior

For a HoD-authorized P1 interruption of a technician’s P2 work:

- Put the paused ticket On Hold and record its requester notification.
- Record both ticket IDs, department, technician, authorizing HoD, authorization reason/time, actual interruption start, P1 resolution and actual P2 resumption.
- `interruption_reason` explains why the HoD authorized the interruption.
- `post_resolution_delay_reason` separately explains why resumption did not happen immediately after P1 resolution; capture it whenever resumption is later.
- Qualifying SLA protection runs from actual interruption start through actual resumption.
- Notify the requester again when work resumes.
- Keep technician active-work time separate from SLA-protection time.
- Support multiple historical interruptions and prevent duplicate SLA adjustment.

Example from the requirement: P2 paused at 1:00 PM, P1 resolved at 2:00 PM, P2 resumed at 2:30 PM. Qualifying duration is **90 minutes** and post-resolution delay is **30 minutes**.

The existing SQL contains `post_resolution_delay_reason`, `sla_adjustment_applied_at`, actual start-to-resumption duration enforcement, and a seed example. These are current database artifacts, not proof that the application behavior is implemented.

### Required atomic adjustment

1. Begin a transaction and lock the interruption row.
2. Verify it is completed, authorized, and `sla_adjustment_applied_at` is null. If already applied, do not apply again.
3. Calculate qualifying duration from interruption start to actual resumption; validate and retain any post-resolution delay and reason.
4. Lock the paused ticket and add this duration to its cumulative authorized `sla_adjustment_seconds`.
5. Recalculate its adjusted deadline from the unchanged original base deadline plus the updated cumulative seconds.
6. Set `sla_adjustment_applied_at`.
7. Record the action in ticket history and create the required requester notification.
8. Commit all changes together; roll back the whole transaction on failure.

**Implementation recommendation:** Also lock/check the P1 and active assignment records before authorizing an interruption. Verify the authorizer is the department’s currently designated HoD, the P1 is actually higher priority, and the same technician is eligible/currently assigned as required. Keep status, assignments, interruption, SLA and notification updates consistent under concurrent requests.

## 12. Personnel workload and contribution profiles

Every employee, HoD and technician has a profile preference with visibility:

- Private.
- Summary only.
- Summary plus selected active-ticket descriptions.

Users control their own sharing level and selected tickets. A displayed ticket may show only optional reference, short subject/description, department, optional priority and status. Never expose full descriptions, attachments, requester contact details, internal comments or confidential information through a profile. Normal ticket access controls still apply.

### Counting rules

- **Handled:** Count distinct ticket identities on which the person had a genuine recorded assignment or responsible work activity. Count a ticket at most once per person, regardless of reassignment or repeated activity. Keep assignment evidence distinguishable from work actually performed.
- **Ongoing:** Count tickets currently assigned to the person that are not terminal (`CLOSED` or `REJECTED`). An assigned-but-not-started ticket may count as ongoing; show assigned and actively-in-progress subtotals separately where useful.
- **Personally completed:** Count distinct ticket identities for which the person personally completed an assigned responsibility and that completion was recorded. Do not increment the same person's count again because the ticket was reopened and completed again. If multiple technicians each completed separately recorded responsibilities, each may receive an individual contribution count. Department closure alone does not count as a technician's personal completion.
- **HoD statistics:** Show approvals handled separately from tickets personally worked on or completed. Departmental ticket totals are not personal contribution counts.

Derive these measures from assignment history and work logs, not manually maintained counters. A new assignment or work event must not duplicate a person/ticket count.

**Implementation recommendation:** Add work-log/activity intervals and a user profile preference/selection entity. Show HoDs workload counts on the assignment screen to support fair assignment.

**Open decisions:** Define how collaborative work responsibilities are distinguished in work logs and how long selected public ticket summaries remain visible. The distinct-ticket counting and no-repeat-after-reopen rules above are fixed.

## 13. Excel export permissions and report catalogue

Exports must be genuine `.xlsx` files, use a Java library compatible with the approved stack, and obey the same access controls as the application.

| Role | Maximum default scope |
|---|---|
| ADMIN | Organisation-wide information permitted by policy |
| HOD | Own-department tickets, approvals, workload and interruption records |
| EMPLOYEE | Own tickets and history |
| TECHNICIAN | Assigned tickets, work logs, resolutions and workload |

Report catalogue:

- Ticket register; pending and overdue tickets.
- Department and priority statistics.
- Approval/rejection register.
- SLA compliance and adjustment register.
- Technician workload.
- Physical form/signature register.
- Cross-department requests and approvals.
- Workload interruptions.
- Audit trail and system activity.

Support permitted filters such as date range, department, priority, status and request type. Log export actor, scope, filters, timestamp and outcome. Do not expose confidential fields to an unauthorized role.

**Implementation recommendation:** Evaluate Apache POI as a Java `.xlsx` library candidate; it is not currently listed in the inspected `pom.xml` and would require separate dependency approval/change. Do not introduce a JavaScript server runtime.

## 14. Notifications and audit requirements

Notifications are internal to EITMS initially; paid email, SMS and WhatsApp are not required.

Notify affected users for relevant submission, approval/rejection, assignment/reassignment, progress/follow-up, hold/resumption, resolution/verification, closure/reopening and interruption events. The paused-ticket requester receives notices when interruption begins and work resumes. Each notification must be generated from a committed business action or transactionally outboxed so a failed action is not reported as successful.

Audit records include actor, action, UTC timestamp, previous/new state, remarks and relevant entity references. Record role/permission grant creation and revocation, approvals/rejections, assignments, form versions/signatures, emergency authorization/ratification, bulk batch/item outcomes, interruptions/SLA adjustments and exports.

Ticket history must be append-only through application logic and database privileges. Keep general system/export/admin audit events available even when no ticket is involved; ticket-specific history alone is insufficient for those events.

## 15. Security requirements

- BCrypt for password hashing; never store or log plaintext passwords.
- Enforce session timeout and secure cookie configuration appropriate to deployment.
- CSRF protection for state-changing requests; POST for state changes.
- JDBC prepared statements; no user-controlled SQL concatenation.
- Escape output by context to prevent XSS.
- Prevent IDOR by checking ownership, role and department on every request.
- Authorize every operation server-side, including exports and file downloads.
- Restrict uploads by size/type, generate storage names, store outside executable web paths, and enforce download authorization.
- Use transactions for multi-record changes; use row locks and idempotency for concurrent approval, assignment, interruption and SLA updates.
- Protect secrets and local configuration from source control.
- For non-local deployments, use TLS and production-grade credential management. Local demonstration settings must not be treated as production security configuration.

## 16. Proposed database entities and relationships

### Existing core entities and current-state limit

The project currently contains 13 SQL tables: `departments`, `roles`, `users`, `ticket_categories`, `tickets`, `ticket_assignments`, `ticket_approvals`, `ticket_comments`, `ticket_attachments`, `ticket_history`, `notifications`, `system_settings` and `ticket_interruptions`.

The current schema’s department/role composite constraints are useful for single-department tickets, but its one-role-per-user structure does not meet the approved multiple-scoped-role requirement. The corrected interruption table records the interruption, post-resolution delay reason and SLA-applied timestamp. The current schema is not sufficient for the full model below: in particular, it does not yet include `REOPENED`, scoped role/permission assignments, submission/approval cycles, cross-department approval stages, the one-snapshot-per-ticket SLA model, physical-document gates, emergency ratification, bulk batches, work logs, profile preferences or export audit. Treat the following as the target conceptual model for fresh schema design, not as existing implementation or SQL.

### Entity purposes and cardinalities

| Entity or relationship | Cardinality and responsibility |
|---|---|
| Departments and users | One department has many departmental users; each non-global user belongs to their department. A department has one designated current HoD; the HoD is a user in that department. A user’s role grant is represented separately from the user identity. |
| Roles and user role assignments | Users and roles have a many-to-many relationship through user-role assignment records. A user may hold multiple assignments, including different roles and scopes, when authorized. Each assignment is organization-scoped or department-scoped as appropriate, has its own lifecycle/audit history, and can be added, revoked or expired without changing the user or deleting ticket activity. |
| Scoped permission grants | One user can have many permission grants; each grant names one specific permission and its organization or department scope. Department-scoped grants apply only within that department. Receiving-department processing authority is a specific scoped permission, not a fifth primary role. Revocation preserves the grant history. |
| Department HoD | Each department has exactly one designated current HoD at activation; the HoD must have an HOD role assignment scoped to that department. Historical approval actions retain their actual actor if the designation changes. A user's assignments in other departments remain separately scoped and do not widen this HoD authority. |
| Tickets and requesters | Each ticket has exactly one requester and one requesting department; one requester can create many tickets. The requester must be an employee entitled to submit for that department. |
| Ticket type, category, classification and priority | Each ticket references one request type, category and classification and has one priority. Each configured type/category/classification/policy can be referenced by many tickets. Keep the four dimensions independent. |
| Ticket department participants | Each ticket has exactly one requesting department, exactly one distinct receiving/processing department, and zero or more information-owning departments. A department participates in many tickets. Represent these roles distinctly in ticket-department participant records; enforce one requester and one receiver per ticket, while allowing multiple owner participants. The initial workflow does not support multiple receiving departments on one ticket. |
| SLA policy and initial ticket snapshot | One versioned SLA policy can be referenced by many ticket snapshots. Each ticket has exactly one immutable initial SLA snapshot, captured when first submitted and recording the applicable policy/version and target. The ticket also retains its original/base deadline separately and unchanged. |
| Submission revisions and approval cycles | One ticket has one or more ordered submission revisions and approval cycles; each revision/cycle belongs to exactly one ticket, and each cycle references the revision it evaluates. Every revision/cycle references the same initial SLA snapshot through its ticket; there is no cycle-owned snapshot, and resubmission/reopening never creates or substitutes one. Previous rejection and decision records remain linked to their original cycle. |
| SLA adjustments | A ticket can have many separately recorded authorized SLA adjustments. Interruption adjustments link to their qualifying interruption and paused ticket; any reopen-SLA adjustment, if enabled by policy, is separately identified. Keep every adjustment and its application history separate from the initial snapshot and original deadline. Derive the effective adjusted deadline from the unchanged original deadline plus qualifying authorized adjustments; an idempotency marker and transaction protect each application. |
| Approval cycles, stages and decisions | A ticket has one or more approval cycles; each cycle references the submission version it evaluates. A cycle has one or more required stages. Each stage belongs to a responsible department/participant and has separately retained decision events by an authorized actor. Previous cycles and decisions are never overwritten. |
| Information-owning departments and approvals | A ticket can have many information-owning departments, and each department can own information on many tickets. Each required owner approval is an independent stage/decision linked to that owner’s participant record; one owner’s decision cannot replace or override another’s. |
| Ticket assignments | A ticket has many assignment-history records; each assignment has one assignee and one assigning HoD. A user can appear in many assignment records in either role. At most one current assignment per ticket is allowed. Reassignment closes the prior assignment and appends a new one. |
| Physical form versions and signatures | A ticket has zero or more generated physical-form versions. Each version has zero or more required signature/receipt records; each record references its form version, signer/recorder and time. Digital approval decisions are separate records and do not satisfy physical signature requirements. |
| Emergency authorizations and ratification | A ticket has zero or more emergency authorization events. Each event references its authorizer, justification and time and has one or more subsequent ratification/documentation events or an explicitly visible pending state. Emergency authorization is distinct from ordinary approval and physical ratification. |
| Approval batches and items | One confirmed batch has many individual items; each item references one ticket and the applicable approval cycle/stage, with its own status, actor, result and reason. A ticket may appear in later batches, but only once per same batch/stage selection. |
| Ticket comments, attachments and history | A ticket has many comments, attachment metadata records, state/history events and resolution events. Each event has its actor where applicable. These records remain associated with the ticket and are not cascaded away by ordinary deletion. |
| Resolution and closure history | A ticket can have multiple resolution/reopen/closure cycles. Retain each resolution’s details and actor/time as an immutable event/version; retain each closure event. Current ticket fields may be projections, not replacements for the historical record. |
| Workload interruptions | Each interruption references exactly one paused ticket, one higher-priority ticket in the same department, one technician and one authorizing HoD. A ticket may appear in many interruption records over time. Preserve start, higher-priority resolution, actual resumption, qualifying duration, post-resolution delay reason and SLA-applied marker. |
| Users and work logs | A ticket and user have a many-to-many work relationship through work-log/activity records. Each work log belongs to one ticket and one user and may reference the assignment under which the work occurred. Assignment does not itself fabricate active-work time. |
| Users and workload preferences | Each user has one current workload-sharing preference. A user can select many active tickets for limited display, and a ticket may be selected by many users, through explicit selection records. |
| Ticket wait intervals | A ticket has zero or more categorized waiting intervals (approval, physical signature, clarification, authorized interruption, etc.). Each interval records start/end, category, reason and the policy decision on whether it qualifies for SLA adjustment. |
| Notifications | A user receives many notifications; a notification may reference one ticket or be system-wide. Delivery/read state is retained independently from the event that caused it. |
| Excel export jobs and audit | A user requests many export jobs. Each job records scope and filters and has one or more audit events for request, outcome and any retry. Each audit event belongs to one job and records actor/time/result; job scope must be validated against role permissions. |
| General audit events | A user may produce many system/admin audit events. An event may reference a ticket, export, batch or other entity; ticket history remains the ticket-specific audit stream. |

### Integrity and authorization boundaries

- **Foreign keys:** Enforce entity existence, user-role and scoped-permission grant ownership/scope, ticket/requester and department consistency, participant ownership, approval-stage ownership, assignment/assignee relationships, form/signature ownership, work-log links, interruption ticket/user references, and batch/export children. Historical rows use restrictive deletion behavior.
- **Unique constraints:** Enforce user email and employee-code uniqueness, prevent duplicate active user/role/scope or user/permission/scope grants, enforce one initial SLA snapshot per ticket, ordered revision/cycle/form versions within their parent, unique stage keys within a cycle, one item per ticket/stage in a batch, one preference per user, and at most one current assignment per ticket.
- **Transactions:** Couple each state transition with ticket history and notifications; each approval decision with its stage/cycle; each assignment change with its prior assignment end; each emergency action with its event; each bulk item independently; and each qualifying SLA adjustment with the ticket deadline and audit updates.
- **Application authorization:** Check current role and permission grants, their scope, current designated HoD, department scope, owner-specific approval authority, physical-document gate, emergency grant, active assignment, bulk item eligibility/staleness and export row/field scope. A grant in one department never authorizes organization-wide access. Foreign keys cannot express these time-sensitive policy checks by themselves.
- **SLA calculation:** Use the ticket's one immutable initial policy snapshot and UTC timestamps. Preserve the original deadline; only approved qualifying intervals affect the effective deadline. Idempotency markers and transaction locks prevent duplicate adjustment.

No SQL is generated by this conceptual model. Exact physical schema and migrations follow after review of this specification and resolution of schema-shaping decisions.

## 17. Dashboard and page/module inventory

### Shared

- Authentication/session entry and access-denied/error pages.
- Notifications list and unread count.
- Ticket search/detail pages constrained to authorized scope.
- Profile and workload visibility preferences.

### ADMIN dashboard/modules

- Organisation summary and configurable reports.
- Department/user/role management.
- Scoped role-assignment and permission-grant administration with assignment history.
- Request type/category/classification and approval policy configuration.
- SLA policy/settings and audit access.
- Organisation-wide export and system configuration, subject to policy.

### HOD dashboard/modules

- Own-department ticket queue and critical/overdue indicators.
- Approval centre, ticket details and bulk approval preview, confirmation and results.
- Department assignment/reassignment and workload counts.
- Verification/reopen queue, including the selected return-to-work assignment path.
- Critical/Major physical-document gate status, emergency authorization and pending ratification.
- Rejected-request revision/approval-cycle history.
- Physical documentation and cross-department approval status.
- Interruption register and department reports.

### EMPLOYEE dashboard/modules

- Own drafts, submitted/in-progress/closed tickets and permitted progress.
- New request, comments/follow-up, attachment upload and notifications.
- Required physical-document status and cross-department approval progress.
- Rejection reason, resubmission revision and approval-cycle history.
- Own workload profile controls and permitted exports.

### TECHNICIAN dashboard/modules

- Assigned ticket queue, priority/status and due indicators.
- Start/hold/resume/progress/resolution actions.
- Authorized interruption participation and active-work history.
- Workload profile controls and permitted exports.

Dashboards show only scoped data. Use the same service-level authorization as detail pages and exports.

## 18. Configurable policies and unresolved organisational decisions

### Configurable policies

- SLA targets by priority and request type; default 48 calendar hours for most tasks.
- SLA treatment after a ticket is reopened, without resetting its original base deadline.
- Request types, categories, classification rules and approval requirements.
- Additional information-owner approval based on sensitivity/public status.
- Major-request physical-signature requirements.
- Cross-department processing permissions and receiving-authority scope.
- Emergency-authority scope and ratification workflow after organisational approval.
- Permitted profile visibility and export report scope, within the confirmed role boundaries.

### Decisions required before corresponding implementation

1. Who may issue, approve, revoke or expire department-scoped processing permission grants.
2. Information sensitivity/public categories and what happens when one owner’s approval is pending while another owner has refused.
3. SLA clock-start event; whether acknowledgement/approval have separate SLA targets; and which approval, signature, clarification or other waiting intervals qualify for extension.
4. Final SLA target matrix by priority/request type and the configurable SLA treatment after reopen. Existing seed SLA values are illustrative only.
5. Emergency authorizers, permissible emergency actions, who may ratify, and the ratification deadline.
6. Accepted physical signature/receipt evidence, retention, required Major request selections and form-version rules.
7. Whether requester confirmation is an additional verification signal; HoD verification remains the required authority in the standard workflow.
8. How collaborative work responsibilities are identified in work logs and how long selected profile summaries remain visible.
9. Bulk approval maximum size and whether common remarks are available; mandatory ticket-specific remarks remain required where policy says so.
10. Attachment policy, retention, file size and allowed types.
11. Export-specific retention, sensitive-field policy and audit retention.
12. Database identity/configuration naming reconciliation before JDBC implementation.

Multiple scoped roles per user, department-specific permission grants, exactly one receiving department per ticket, and exactly one initial SLA snapshot per ticket are confirmed design requirements, not open decisions. The reopen/resubmission paths, Critical physical-document gate, bulk confirmation process and profile count definitions are specified in §§5, 7, 9 and 12. Other configurable policy values may be populated after schema design, but must be approved before the affected workflow is enabled. Do not invent organisational values.

## 19. Implementation phases and dependencies

1. **Policy and data-model approval:** Use the approved scoped-role, single-receiving-department and one-initial-SLA-snapshot relationships in §16. Reconcile the current schema with those requirements and with request types/classification, cross-department participants/approvals, approval cycles, physical gates, emergency ratification, bulk batches, waits, work logs, profiles and export auditing. Resolve remaining operational policies before enabling affected features; other configurable policy values may be loaded from versioned configuration.
2. **Foundation and authorization:** Establish MVC packages, connection/configuration handling, BCrypt authentication, session/CSRF controls, scoped role/permission and department enforcement, DAO/service transaction conventions.
3. **Administration/reference data:** Department/user/role management and configurable request types, categories, approval and SLA policies.
4. **Single-department lifecycle:** Draft/submission/revision, approval cycles, HoD approval/rejection, direct assignment/reassignment, work updates, hold/resume, resolution, verification, reopen/return-to-work, comments, notifications and audit.
5. **Physical and emergency workflow:** Critical/Major document gates, form versions/signature records, explicit emergency action and later ratification.
6. **Interruption and SLA protection:** Authorized interruption, complete timing/reason data, atomic idempotent adjustment, work-time separation, notifications and register.
7. **Cross-department and approval centre:** Independent department stages, explicit bulk preview/confirmation, per-item processing and batch outcomes.
8. **Workload profiles:** Work logs, privacy preferences, distinct contribution calculations and assignment workload view.
9. **Dashboards and exports:** Role-scoped metrics and genuine `.xlsx` reports with export audit.
10. **Verification and demonstration readiness:** Unit/service, DAO/database integration, authorization, workflow, concurrency/idempotency, physical-gate, privacy, upload, export and end-to-end testing; package assets for offline operation.

Do not begin a dependent phase while its policy or schema decisions remain unresolved. Database scripts must be reviewed separately; this specification task does not authorize executing SQL.

## 20. Acceptance criteria for later testing

### Roles and access

- Each role is denied actions outside its confirmed scope at the server, including direct URL/ID manipulation.
- One user can hold multiple authorized role assignments, including assignments in different departments; a department-scoped assignment cannot grant organisation-wide access.
- Receiving-department processing authority is granted as a specific scoped permission, not a fifth primary role. Adding or removing a grant does not alter identity or erase historical ticket activity.
- HOD access is restricted to their department; admin is not implicitly inserted into ordinary approval.
- An HOD cannot approve another department’s stage; a receiving authority cannot override an information owner’s refusal.

### Classification and workflow

- Request type, category, classification and priority are stored/displayed as separate dimensions.
- Every state transition is validated against the approved transition map; invalid transitions leave ticket and history unchanged.
- Rejection and reopen actions require reasons.
- Assignment/reassignment history remains queryable and records the HoD, eligible assignee and timestamps.
- Work activity is distinguishable from assignment history.
- Reopening a `RESOLVED` or `CLOSED` ticket as an HoD requires a reason, appends history, notifies the requester and preserves previous resolution, closure and approval records.
- A reopened ticket returns to `IN_PROGRESS` only when its prior assignment remains valid; otherwise it returns to `ASSIGNED` for a new assignment.
- Reopen does not reset the original SLA deadline; the configured reopen policy is separately recorded.
- Reopening retains the ticket’s original SLA snapshot and does not create another snapshot.
- If rejected-ticket resubmission is enabled, it creates a new revision and approval cycle on the same ticket identity; the original rejection/reason remains queryable, prior decisions are not silently reused, and the initial SLA snapshot/deadline is unchanged.

### Cross-department and bulk approval

- Requesting, receiving and each information-owning department are represented separately.
- Each ticket has exactly one receiving/processing department; the initial workflow does not support multiple receiving departments on a ticket.
- Multiple required approvals are independent and auditable; processing begins only after all mandatory approvals.
- A refusal by an information-owning department cannot be overridden by the receiving authority.
- Bulk preview shows every selected ticket, approval stage, priority, eligibility result, specific ineligibility reason and exact eligible/ineligible counts.
- A Critical ticket eligible for digital approval is not marked ineligible solely because its downstream physical-document gate remains pending.
- Bulk processing requires explicit HoD confirmation; cancellation causes no changes.
- Each item is revalidated immediately before commit. Stale/ineligible items are not processed; successes, skips and failures are reported separately with reasons.
- Bulk records include parent batch and per-ticket outcomes; each successful item gets its own approval history and notification. Common remarks do not replace mandatory ticket-specific remarks.

### SLA and interruptions

- Exactly one initial SLA snapshot is captured per ticket on first submission and records the applicable policy/version and target.
- Submission revisions, approval cycles, resubmissions and reopenings all reference that same snapshot; none creates or replaces it.
- Later administrative SLA policy changes do not alter an existing ticket's snapshot.
- The original deadline remains separately traceable and unchanged; the effective deadline is derived from it plus qualifying authorized SLA adjustments. Interruption adjustments use start-to-actual-resumption duration; any separately authorized reopen adjustment remains independently recorded.
- Calendar-hour calculations include weekends/holidays unless an explicitly approved policy says otherwise.
- Start, P1 resolution and actual resume timestamps are preserved in UTC.
- Qualifying interruption seconds equal `TIMESTAMPDIFF(SECOND, interruption_started_at, actual_resumption_at)`.
- A post-resolution delay is separately measurable, has its distinct reason when positive, and is included in qualifying duration.
- Only authorized interruptions qualify; unauthorized delay does not alter the deadline.
- The original base deadline is unchanged; the effective adjusted deadline equals the base deadline plus the sum of qualifying authorized SLA adjustments.
- Concurrent/retried application cannot apply the same interruption twice; applied-at marker, ticket deadline, cumulative seconds and history commit atomically.
- Technician active-work time and SLA-protection time are reported separately.

### Physical and emergency workflow

- Critical tickets may be digitally approved/rejected while physical documentation is pending, but normal assignment and work-start transitions are blocked until required physical signatures and signed-form scan/receipt are recorded.
- Digital approvals and physical signature/receipt events are distinct records linked to the ticket and form version.
- Routine tickets do not require physical signatures by default; selected Major tickets are gated only when configured.
- The emergency path records authorizer, justification and time, allows only configured emergency action before paperwork completion, visibly remains pending ratification, and blocks normal closure until required physical ratification is recorded.

### Workload and exports

- Handled/ongoing/completed counts follow §12 definitions and are distinct per person/ticket; reassignment and reopening do not cause duplicate completion counts.
- Assigned-but-not-started work can appear as ongoing and is distinguishable from active work.
- HoD approval totals are reported separately from personal ticket-work/completion totals.
- Employees can export only their own permitted tickets/history; HoD, Technician and Admin exports stay within their specified scopes.
- Every export records user, scope, filters, timestamp and outcome; direct URL or parameter changes cannot broaden export access.

### Profiles and security

- Public/summary profile visibility never exposes protected ticket fields or bypasses ticket permissions.
- Exports are valid `.xlsx`, role-scoped and filter-aware.
- CSRF, XSS, IDOR, upload restrictions, prepared statements, session and transaction protections are tested.
- Notifications, audit and export outcomes do not claim success before transaction success.
- Local demonstration works without a runtime dependency on external asset services.

## Current project findings and conflicts

The project was inspected before writing this specification:

- `pom.xml` is a Java 21 Maven WAR with Jakarta Servlet API 6.0, JSP API 3.1, JSTL 3.0, MySQL Connector/J 9.5.0 and `jbcrypt` 0.4. No Java source files were present in the inspected tree.
- `src/main/webapp/WEB-INF/web.xml` targets Jakarta Servlet 6.0, sets `index.jsp` as the welcome page, uses a 30-minute session timeout and sets the session cookie HttpOnly.
- `src/main/webapp/index.jsp` is a static deployment homepage, not an implemented application module.
- Root `README.md` says Maven 3.9+ and MySQL 8+; these are broader than the specified environment versions Maven 3.10.2 and MySQL 8.0.46.
- `src/main/resources/db.properties.example` names database `eitms`; `database/schema.sql` and `database/seed_data.sql` use `eitms_db`. Reconcile before JDBC implementation. The example also uses local-development connection options and must not be treated as production security configuration.
- Existing seed data has P1 240, P2 480, P3 1440 and P4 4320 demonstration minutes. These must not be treated as final organisation-specific commitments; the new policy direction is a 48-calendar-hour default for most tasks with configurable targets by priority and request type.
- The existing 13-table schema does not yet model the specified `REOPENED` state, request type/classification rules, submission/approval cycles, multiple cross-department approval stages, physical form/signature versions, emergency ratification, bulk approval batches, categorized waiting intervals, work logs, profile preferences or export audit. The current approval schema assumes same-department approval. These gaps require approved schema design before their features are implemented.
- `pom.xml` does not currently list Bootstrap or an Excel export library. Bootstrap assets should be packaged locally for offline operation; any Excel library dependency requires a later approved implementation change.

No existing SQL, Java source, Maven configuration, deployment configuration or database setting was modified to produce this specification.
