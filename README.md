# Leave Scheduler (KT_LS_015)

An intranet web application that automates leave applications and approvals.
Employees apply for leave, their superior approves or rejects it, everyone involved
gets an e-mail at each step, and leave days are credited automatically every month.

**GitHub:** [MadhavPendyala/Leave_Scheduler](https://github.com/MadhavPendyala/Leave_Scheduler)

**Stack:** Java 25, Spring Boot 3.5, Spring MVC + Thymeleaf, Spring Security,
Spring Data JPA (Hibernate), MySQL (H2 in-memory for quick runs and tests), JavaMail.

---

## 1. Run it

### Option A: quick start, no database needed (H2 in memory)

```bash
./mvnw spring-boot:run      # Windows: mvnw.cmd spring-boot:run
```

Open <http://localhost:8080>. Data is lost when you stop the app.

### Option B: with MySQL (the real setup)

1. Install MySQL 8 and make sure it is running.
2. Set the MySQL connection environment variables:
   ```bash
   export DB_URL="jdbc:mysql://localhost:3306/leave_scheduler?createDatabaseIfNotExist=true&serverTimezone=UTC"
   export DB_USERNAME=root
   export DB_PASSWORD=yourpassword
   ```
   The `leave_scheduler` database is created automatically, and the tables are created
   from the entity classes on first start.
3. Run:
   ```bash
   ./mvnw spring-boot:run
   ```
   or build a jar and run it:
   ```bash
   ./mvnw package
   java -jar target/leave-scheduler-1.0.0.jar
   ```

### Open in an IDE

IntelliJ IDEA / Eclipse / VS Code: open the folder as a Maven project and run
`LeaveSchedulerApplication`. H2 is used by default. To use MySQL, configure `DB_URL`,
`DB_USERNAME`, and `DB_PASSWORD` in the environment.

### Run the tests

```bash
./mvnw test
```

15 tests cover the approval flow, balances, crediting, auto-approval, registration,
password change, and render every page for each role.

---

## 2. Demo accounts

Created automatically on an empty database. Disable demo-user seeding with
`app.seed.demo-users=false` before deploying publicly.

| Role     | E-mail                 | Superior        |
|----------|------------------------|-----------------|
| Admin    | admin@example.com      |                 |
| Manager  | manager@example.com    | Admin           |
| Employee | employee@example.com   | Manager         |

Each starts with 5 days of every leave type, plus the current month's credit.
Turn demo users off with `app.seed.demo-users=false`.

Try it: log in as the employee, apply for leave, log out, log in as the manager,
open **Approvals** and approve it. The e-mails appear in the console log.

---

## 3. Features (mapped to the spec)

| Spec module | What is built |
|---|---|
| **a) Login and registration** | Login by e-mail, self-registration (as Employee, picking a superior), BCrypt passwords, change password on the Profile page. Disabled users cannot log in. |
| **b) Leave schedule** | Dashboard with balance and "available" days per leave type, leave history, apply form (type, from/to dates, reason, contact address, superior's e-mail), withdraw while not yet approved, public holiday calendar. Days are counted as working days: weekends and public holidays are skipped. |
| **c) Leave approvals** | Manager sees applications from their team (or addressed to their e-mail), approves or rejects with a comment (rejection needs a reason). Balance is deducted on approval. Optional automatic approval after N days. |
| **d) Reports** | Applications in a date range filtered by status, with CSV download (opens in Excel); yearly summary per employee of days taken and balance per type; "who is on leave today" on the manager dashboard. Managers see their team, admins see everyone. |
| **e) Administrator** | Add/edit users, roles, superiors, activate/deactivate; correct balances; leave types and crediting policy; add/remove public holidays; run this month's credit by hand. |
| **f) E-mail alerts** | On apply, withdraw, approve, reject and auto-approve: mail to the employee, the superior's e-mail on the form and the employee's manager. Also on monthly credit, registration and password change. |

### Roles

- **EMPLOYEE**: apply, withdraw, see own history and balance, holidays, profile.
- **MANAGER**: everything an employee can do, plus approvals and reports for their team.
- **ADMIN**: everything, for all users, plus the admin screens.

### Leave workflow

```
apply ──► PENDING ──approve──► APPROVED   (days deducted from balance)
             │  └────reject──► REJECTED
             └──────withdraw─► WITHDRAWN  (applicant only, only while pending)
```

Rules checked when applying: dates not in the past, "to" not before "from", no overlap
with another pending/approved leave, at least one working day, and enough
*available* balance (balance minus days already requested in pending applications).

Who can approve: the applicant's manager, a manager whose e-mail was entered as the
superior's e-mail, or any admin. Nobody can approve their own leave.

### Leave crediting policy (assumed)

The spec says crediting is periodic but not how much, so this policy is assumed and
can be changed in **Leave policy** (admin):

| Type   | Credit per month | Maximum balance |
|--------|------------------|-----------------|
| Casual | 1                | 12              |
| Sick   | 1                | 24              |
| Earned | 1.5              | 45              |

The job runs at 00:05 on the 1st of every month (`app.leave.credit-cron`) and also on
start-up in case the server was down on the 1st. Every credit is logged in the
`leave_credits` table with its month, so a month is never credited twice. Each user
gets an e-mail listing what was credited.

---

## 4. Configuration

All in `src/main/resources/application.properties`; each can be overridden by an
environment variable or a `--key=value` argument.

| Property | Default | Meaning |
|---|---|---|
| `spring.datasource.*` | H2 in-memory (`sa`, empty password) | Database connection; set `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` to use MySQL |
| `app.mail.enabled` | `false` | `true` to really send mail; otherwise mail is printed to the log |
| `spring.mail.host/port/username/password` | Gmail SMTP, empty login | SMTP server |
| `app.leave.credit-cron` | `0 5 0 1 * *` | When monthly credit runs |
| `app.leave.credit-on-startup` | `true` | Catch up the current month at start-up |
| `app.leave.auto-approve-after-days` | `0` (off) | Auto-approve pending leave older than N days |
| `app.seed.demo-users` | `true` | Create demo users on an empty database |

### Sending real e-mail (Gmail example)

1. Turn on 2-step verification on the Google account and create an **App password**.
2. Run with:
   ```bash
   export MAIL_ENABLED=true
   export MAIL_USERNAME=you@gmail.com
   export MAIL_PASSWORD=your-16-char-app-password
   export MAIL_FROM=you@gmail.com
   ./mvnw spring-boot:run
   ```
   The demo users have `@example.com` addresses, so register or edit users with real
   addresses to receive the mail.

---

## 5. Project structure

```
src/main/java/com/example/leavescheduler
├── LeaveSchedulerApplication.java   entry point (scheduling + async enabled)
├── config/       SecurityConfig, PasswordConfig, DataInitializer (seed data)
├── model/        User, Role, LeaveType, LeaveBalance, LeaveApplication,
│                 LeaveStatus, Holiday, LeaveCredit       (JPA entities)
├── repository/   Spring Data JPA repositories
├── security/     AppUserDetailsService (login by e-mail), CurrentUser
├── service/      LeaveService (workflow), CreditService (monthly credit),
│                 ScheduledJobs, HolidayService (working-day count),
│                 NotificationService (mail), UserService, LeaveTypeService,
│                 ReportService, form classes
└── web/          MVC controllers: Auth, Home, Leave, Approval, Holiday,
                  Profile, Report, Admin, GlobalModelAdvice (error messages)
src/main/resources
├── application.properties           MySQL config (default)
├── application-dev.properties       H2 in-memory config
├── templates/                       Thymeleaf pages
└── static/css/app.css
```

### Database tables

`users`, `leave_types`, `leave_balances`, `leave_applications`, `holidays`,
`leave_credits`. They are generated by Hibernate (`ddl-auto=update`). For a production
system you would switch to Flyway migrations.

---

## 6. Ideas to extend

- Half-day leave (the `days` column is already decimal).
- Multi-level approval (e.g. Manager → Business Manager → MD) by following the `manager` chain.
- A month-view team calendar.
- Carry-forward / lapse rules at year end.
- A REST API alongside the web pages.
