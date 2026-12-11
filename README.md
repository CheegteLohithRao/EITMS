# EITMS

Enterprise Internal Ticket Management System (EITMS) is a Java 21 Jakarta Servlet/JSP application packaged as a Maven WAR for Tomcat 10.1 and MySQL 8.

## Requirements

- JDK 21
- Apache Maven 3.9+
- Apache Tomcat 10.1
- MySQL 8.0

## External database configuration

The application reads `db.properties` from an external file. It checks these locations in order:

1. The path in the JVM property `eitms.db.properties`.
2. The path in the environment variable `EITMS_DB_PROPERTIES`.
3. `%USERPROFILE%\.eitms\db.properties`.

Copy `src/main/resources/db.properties.example` to `%USERPROFILE%\.eitms\db.properties` and set `db.url`, `db.username`, and `db.password`. The example points at the isolated `eitms_v2_validation` database. Do not put real credentials in the project or commit the external file. The application does not create, drop, or seed databases.

On Windows, run the configuration helper from a local PowerShell terminal. It writes the external file for the existing local validation database and prompts for the MySQL username and hidden password:

```powershell
.\tools\configure-database.ps1
```

The password is necessarily stored in the external properties file so Tomcat can connect. Restrict access to your Windows account and do not copy this file into the project.

The `database/proposed_v2/` scripts are design inputs and are not executed by the application or Maven build. Use only a database that has already been provisioned and validated for this project.

## Build and deployment

Run:

```powershell
mvn clean package
```

Deploy `target/EITMS.war` to Tomcat and open `http://localhost:8080/EITMS/`.

## Implemented routes

- `/login` and `/logout` — BCrypt password verification, session rotation, CSRF validation, and sign-out.
- `/dashboard` — role-scoped dashboard totals, HoD pending approvals, and technician assignments.
- `/tickets` — paginated ticket list with status, priority, and subject/reference filters.
- `/tickets/view?id=...` — authorized ticket details, approval/assignment history, and technician workflow details.
- `/tickets/new` — validated ticket submission, initial approval-cycle creation, SLA snapshot capture, physical-document requirement snapshot, and notifications.
- `/approvals`, `/tickets/decision`, and `/tickets/bulk-decision` — department-scoped HoD approval queue, individual POST decisions, and independently validated bulk POST decisions (up to 50 per request).
- `/technician` — technician dashboard with own assignment counts, priority/SLA indicators, and recent work activity.
- `/technician/tickets` — paginated, filtered queue of the logged-in technician's active assignments.
- `/technician/action` — CSRF-protected POST actions to accept assignments, start work, record work logs, place/resume holds, and submit resolutions.
- `/health/db` — database connection health check.

Technicians cannot approve, assign, close tickets, or alter SLA deadlines. Resolution attachments are not implemented; resolution text is retained in ticket history. Requester verification and ticket closure remain separate later workflow stages.

## Seeded account credential provisioning

If the seeded administrator account is unprovisioned, run `com.eitms.tools.InitialAdminProvisioner` from an interactive local terminal after configuring the external database file. It refuses database URLs other than local `eitms_v2_validation`, confirms the connected schema, locks the unprovisioned account, verifies its organization-scoped ADMIN role, prompts twice without echo for a BCrypt password, and updates only that account in a transaction. It refuses already provisioned accounts and does not print or store the entered password.

To run it from PowerShell after building:

```powershell
mvn -q '-DincludeScope=runtime' '-Dmdep.outputFile=target\runtime-classpath.txt' dependency:build-classpath
$classpath = 'target\classes;' + (Get-Content target\runtime-classpath.txt -Raw).Trim()
& java -cp $classpath com.eitms.tools.InitialAdminProvisioner
```

To verify connectivity without provisioning credentials, add `--check-only`. Never run the utility with a project or configuration targeting `eitms_db`.

Authorization is refreshed from active role assignments and permission grants on protected requests. Department-scoped roles do not grant access to other departments. Ticket reads use server-side visibility checks; state-changing form submissions use POST and CSRF tokens.

### Seeded technician credential provisioning

The local `com.eitms.tools.SeededTechnicianProvisioner` utility is restricted to the active `ops.tech@eitms.example.invalid` account in the local `eitms_v2_validation` schema. If that account has no password yet, run the utility from an interactive local terminal; it checks the active department-scoped technician role, prompts twice without echo, hashes a new password with BCrypt, and changes only an unprovisioned account. It refuses an already provisioned account and does not read or display an existing password. Add `--check-only` to verify the local database target without provisioning.

```powershell
mvn -q '-DincludeScope=runtime' '-Dmdep.outputFile=target\runtime-classpath.txt' dependency:build-classpath
$classpath = 'target\classes;' + (Get-Content target\runtime-classpath.txt -Raw).Trim()
& java -cp $classpath com.eitms.tools.SeededTechnicianProvisioner --check-only
```

For actual provisioning, run the same command without `--check-only`. Use a local terminal with an interactive console; do not put passwords in command arguments, chat, source files, or project configuration.

### Seeded HoD credential provisioning

If `ops.hod@eitms.example.invalid` is unprovisioned, `com.eitms.tools.SeededHodProvisioner` verifies that the target is the local `eitms_v2_validation` database, checks the active department-scoped HoD role, and provisions only an account whose password hash is still null. It prompts twice without echo and does not display or store the entered password.

```powershell
mvn -q '-DincludeScope=runtime' '-Dmdep.outputFile=target\runtime-classpath.txt' dependency:build-classpath
$classpath = 'target\classes;' + (Get-Content target\runtime-classpath.txt -Raw).Trim()
& java -cp $classpath com.eitms.tools.SeededHodProvisioner --check-only
```

For actual provisioning, run the same command without `--check-only` in a local terminal with an interactive console. Never put passwords in command arguments, chat, source files, or project configuration.

## Seed accounts

The fictional accounts in `database/proposed_v2/seed_data.sql` are:

- `admin@eitms.example.invalid`
- `ops.hod@eitms.example.invalid`
- `ops.employee@eitms.example.invalid`
- `ops.tech@eitms.example.invalid`
- `multi.role@eitms.example.invalid`
- `finance.hod@eitms.example.invalid`
- `finance.employee@eitms.example.invalid`
- `technology.hod@eitms.example.invalid`
- `technology.employee@eitms.example.invalid`
- `technology.tech@eitms.example.invalid`
- `people.hod@eitms.example.invalid`
- `people.employee@eitms.example.invalid`

Seed data does not provide demo passwords. Use the account-specific interactive provisioners for eligible unprovisioned seeded accounts before testing authentication; never assume or share a seeded password.
