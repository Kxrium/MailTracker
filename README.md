# JKUAT Mail & Package Delivery System

A Spring Boot web application for tracking mail and package deliveries across
a mail-delivery workflow — from dispatch, through in-transit custody
transfers, to OTP-verified collection by the recipient.

## Features

- **Role-based access** for four user types:
  - `REGISTRY_STAFF` — dispatches items, manages custody transfers, priority flags, and disputes
  - `RECIPIENT_STAFF` — verifies OTPs and views delivery status/audit logs
  - `COURIER` — updates in-transit delivery status
  - `RECIPIENT` — the package addressee (no web login; verified via OTP only)
- **OTP verification** for package collection, delivered by email and SMS
- **Custody chain tracking** as a package moves between handlers
- **Dispute handling** for delivery issues
- **Audit logging** of key actions
- **Scheduled jobs** for flagging uncollected packages
- **Reporting dashboard** for registry staff

## Tech stack

- Java 21, Spring Boot 3.3
- Spring Security (form login, role-based authorization)
- Spring Data JPA + MySQL
- Thymeleaf templates
- Spring Mail (Gmail SMTP) for email notifications
- Africa's Talking API for SMS
- Maven

## Getting started

### Prerequisites

- Java 21
- MySQL running locally (or a reachable instance)
- A Gmail account with an [App Password](https://myaccount.google.com/apppasswords) for SMTP
- An [Africa's Talking](https://africastalking.com/) account and API key for SMS

### 1. Configure environment variables

Copy `env.example` to `.env` and fill in your own values:

```bash
cp env.example .env
```

```
DB_URL=jdbc:mysql://localhost:3306/jkuat_maildelivery?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true
DB_USERNAME=root
DB_PASSWORD=your_mysql_password_here

MAIL_USERNAME=your_gmail_address
MAIL_PASSWORD=your_gmail_app_password

AT_USERNAME=your_africastalking_username
AT_API_KEY=your_africastalking_api_key

SEED_ADMIN_EMAIL=admin@example.com
SEED_ADMIN_PASSWORD=ChangeMe123!
SEED_ADMIN_PHONE=+254700000000
```

`.env` is git-ignored and must never be committed. Load it into your shell
environment before running the app (e.g. `export $(cat .env | xargs)` on
Linux/macOS, or configure them as environment variables in your IDE's run
configuration).

### 2. Configure application properties

Copy the template and adjust anything not already covered by environment
variables:

```bash
cp src/main/resources/application.properties.template src/main/resources/application.properties
```

`application.properties` is also git-ignored, since it can contain local
overrides.

### 3. Run the app in VS Code

1. Open the `maildelivery` folder in VS Code (`File → Open Folder...`).
2. Install the **Extension Pack for Java** and **Spring Boot Extension Pack** if prompted — VS Code usually offers these automatically when it detects a Maven/Spring Boot project.
3. Open a terminal in VS Code (`` Ctrl+` `` / `` Cmd+` ``) and run:

   ```bash
   ./mvnw spring-boot:run
   ```

   On Windows, use `mvnw.cmd spring-boot:run` instead.

   > If you get an error about the wrapper jar or `mvnw` not being recognized, regenerate it first:
   > ```bash
   > mvn wrapper:wrapper
   > ```
   > then retry `./mvnw spring-boot:run`. (This requires Maven to already be installed on your machine, just for this one-time regeneration step.)

4. Once it starts, you'll see Spring Boot's startup log ending in something like `Started MaildeliveryApplication in X seconds`.

### 4. Open the web app

Visit **http://localhost:8080** in your browser. Log in with the seed admin credentials from your `.env` (`SEED_ADMIN_EMAIL` / `SEED_ADMIN_PASSWORD`), then change the password immediately.

On first run, a seed admin account (`REGISTRY_STAFF` role) is created using
the `SEED_ADMIN_*` environment variables — **log in and change the password
immediately** if you're running this anywhere beyond your own machine.

### Running tests

```bash
./mvnw test
```

Tests run against an in-memory H2 database and dummy credentials, so no
external services are required.

## Security notes

- Secrets (`.env`, `application.properties`) are git-ignored — only
  `env.example` and `application.properties.template` (with placeholder
  values) are tracked.
- Passwords are stored as BCrypt hashes (`spring.security.crypto`), never
  in plaintext.
- If you fork or self-host this project, rotate any credentials before
  deploying and change the seed admin password on first login.

## Project structure

```
src/main/java/com/jkuat/maildelivery/
├── config/       # Security, app config, initial data seeding
├── controller/   # Web controllers (dispatch, custody, priority, disputes, reports, etc.)
├── model/        # JPA entities
├── repository/   # Spring Data repositories
├── scheduler/    # Scheduled jobs (uncollected package checks)
└── service/      # Business logic (email, SMS, OTP, audit, users)
src/main/resources/
├── templates/    # Thymeleaf views
└── application.properties.template
```

## License

Not yet specified — add a license file if you intend for others to reuse this code.
