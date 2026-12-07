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
- `/tickets/view?id=...` — authorized ticket details and status history.
- `/tickets/new` — validated ticket submission, initial approval-cycle creation, SLA snapshot capture, physical-document requirement snapshot, and notifications.
- `/health/db` — database connection health check.

## Initial administrator credential provisioning

The fictional seeded administrator `admin@eitms.example.invalid` is active but has a `NULL` password hash. Provision it once, after configuring the external database file, by running the built `com.eitms.tools.InitialAdminProvisioner` from an interactive local terminal. The tool refuses database URLs other than local `eitms_v2_validation`, confirms the connected schema, locks the unprovisioned account, verifies its organization-scoped ADMIN role, prompts twice without echo for a BCrypt password, and updates only that account in a transaction. It refuses already provisioned accounts and does not print or store the entered password.

To run it from PowerShell after building:

```powershell
mvn -q -DincludeScope=runtime -Dmdep.outputFile=target\runtime-classpath.txt dependency:build-classpath
$classpath = 'target\classes;' + (Get-Content target\runtime-classpath.txt -Raw).Trim()
& java -cp $classpath com.eitms.tools.InitialAdminProvisioner
```

To verify connectivity without provisioning credentials, add `--check-only`. Never run the utility with a project or configuration targeting `eitms_db`.

Authorization is refreshed from active role assignments and permission grants on protected requests. Department-scoped roles do not grant access to other departments. Ticket reads use server-side visibility checks; state-changing form submissions use POST and CSRF tokens.

This milestone is intentionally limited to login, role-scoped dashboards, ticket listing/detail, and initial submission. Approval decisions, reassignment, technician work updates, physical-evidence uploads, reopening, and closure actions are not enabled.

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

All seeded `password_hash` values are `NULL`. These accounts cannot sign in, and no demo password is provided or generated. Provision credentials through a separate secure administrative process before testing authentication.
