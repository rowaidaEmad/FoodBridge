# FoodBridge

Food donation management system for a non-profit (CSE336 Major Task, SP 2026).
Donors give food or money, volunteers pick it up and deliver it, beneficiaries receive it,
and an admin manages users, lookup tables, events and impact reports.

> **Status: implemented.** Auth, donations and payments, receipts, beneficiaries, volunteers,
> pickup tasks (State), events & schedules (Observer + Iterator), certificates, multi-channel
> notifications (Adapter), admin permissions, reports (Template Method), lookup tables,
> Protection Proxy + opt-in gRPC Remote Proxy, Command Pattern (Undo + `MacroCommand` + Audit Log),
> Donation Workflow Facade, and the redesigned Swing desktop UI all work end-to-end against PostgreSQL.

## Database (PostgreSQL)

1. Install PostgreSQL and make sure the service is running.
2. Create the database and tables (from this folder). `schema.sql` already includes all tables
   (including `audit_logs` for the Command Pattern) and is safe to run again on an existing database.
   If `psql` is not recognized on Windows, add `C:\Program Files\PostgreSQL\<version>\bin`
   to your PATH and reopen the terminal.
   ```bash
   psql -U postgres -c "CREATE DATABASE nonprofit_db"
   psql -U postgres -d nonprofit_db -f database/schema.sql
   psql -U postgres -d nonprofit_db -f database/seed.sql
   ```
   - **Upgrading an existing database** without recreating it:
     ```bash
     psql -U postgres -d nonprofit_db -f database/phase2_migration.sql
     ```
   - **Full demo dataset (recommended for testing all roles & permissions):**
     `database/seed_full.sql` is idempotent and inserts 8 demo accounts across every role (all password `123456`),
     including `admin@gmail.com` (all 9 permissions), `admin2@gmail.com` (`MANAGE_EVENTS` only),
     donors, volunteers, beneficiaries, donations, events, pickup tasks, and notifications:
     ```bash
     psql -U postgres -d nonprofit_db -f database/seed_full.sql
     ```
   - Or load only the Volunteer module demo tasks and events:
     ```bash
     psql -U postgres -d nonprofit_db -f database/seed_volunteer.sql
     ```
3. Set the connection environment variables (`DB_PASSWORD` is required, the others have defaults):

   | Variable | Default |
   |---|---|
   | `DB_URL` | `jdbc:postgresql://localhost:5432/nonprofit_db` |
   | `DB_USER` | `postgres` |
   | `DB_PASSWORD` | *(none — your postgres password)* |

   PowerShell (current window only): `$env:DB_PASSWORD = "your-password"`.
   Permanently: `setx DB_PASSWORD "your-password"`, then restart VS Code.

`database/schema.sql` is a proposed schema: `User` and `Donation` subclasses use a shared table plus
one subtype table each. Verify it with the team before building the other repositories.
`ImpactReport` is computed and has no table.

## Run

The project uses **Maven** (`pom.xml`) to download the PostgreSQL JDBC driver. Sources stay in `src/`.

**VS Code:** install JDK 17+ and the **Extension Pack for Java**, open this folder, wait for the
Maven import to finish, then open `src/foodbridge/Main.java` → **Run** (or F5 → "Run FoodBridge").

**Command line** (needs Maven installed):
```
mvn compile exec:java
```

Running opens the **Login** window. Use **Create account** to register as a Donor, Volunteer or
Beneficiary (saved in PostgreSQL), then log in. Admin accounts are not created from the screen. To make
one, register a Donor with the email below, then run this in `psql`:
```sql
DELETE FROM donors WHERE user_id = (SELECT id FROM users WHERE email = 'admin@demo.local');
UPDATE users SET role = 'ADMIN' WHERE email = 'admin@demo.local';
INSERT INTO admins(user_id) SELECT id FROM users WHERE email = 'admin@demo.local';
```

## MVC layers

```
View ──▶ CommandInvoker (Admin mutations) ──▶ Controller ──▶ Protection Proxy ──▶ Service ──▶ Repository ──▶ DatabaseManager (Singleton) ──▶ PostgreSQL
                                                         └─▶ Repository (for simple modules with no service)
```
Rule: views only talk to controllers (and `CommandInvoker` for undoable/audited admin actions); models never import views or controllers.

Models, patterns and services follow the class diagrams (`FoodBridge Class Diagram.svg` and `docs/class-diagram`). Repositories,
controllers and views are the MVC layer around them.
`DonationDetails` and `ReceiptOptions` are small helper classes for the untyped `details`/`request`
and `options` parameters in the diagram. `PickupTaskStatus` is an enum for `PickupTask.status`, and `AdminPermission` defines canonical admin permission keys.

## Packages

| Package | Contents |
|---|---|
| `models.users` | `User` (abstract), `Volunteer`, `Donor`, `Beneficiary`, `Admin` |
| `models.donations` | `Donation` (abstract), `MoneyDonation`, `FoodDonation`, `FoodItem`, `MoneyTotals`, `Receipt`, `DonationProcessingResult`, `DonationDetails` |
| `models.operations` | `Event`, `EventRegistration`, `Notification`, `PickupTask`, `Distribution`, `DonationRequest`, `ImpactReport`, `GeneratedReport`, `VolunteerHours`, `AuditLogEntry`, `Certificate` (abstract), `ParticipationCertificate`, `AchievementCertificate` |
| `models.lookups` | CRUD lookup tables: `Area`, `DonationStatus`, `EventType`, `FoodCategory`, `Unit` |
| `models.enums` | `PickupTaskStatus`, `AdminPermission` |
| `patterns.singleton` | `DatabaseManager` |
| `patterns.factory` | `DonationFactory` (Creator), `MoneyDonationFactory`, `FoodDonationFactory`; `CertificateFactory` (Creator), `ParticipationCertificateFactory`, `AchievementCertificateFactory` |
| `patterns.strategy` | `DonationProcessingStrategy`, `CashStrategy`, `CheckStrategy`, `OnlineStrategy`; `VolunteerMatchingStrategy`, `SkillMatchStrategy`, `AvailabilityMatchStrategy`, `PreferenceMatchStrategy`, `MatchCriteria` |
| `patterns.observer` | `Subject`, `EventObserver`, `EventPublisher`, `NotificationLogger`, `VolunteerObserver` |
| `patterns.decorator` | `ReceiptComponent`, `BasicReceipt`, `ReceiptDecorator`, `ThankYouDecorator`, `TaxInfoDecorator`, `ReceiptOptions`; `CertificateComponent`, `BasicCertificate`, `CertificateDecorator`, `HoursBreakdownDecorator`, `SignatureDecorator` |
| `patterns.proxy` | `EventOperations`, `EventServiceProxy`, `AdminOperations`, `AdminServiceProxy`, `AccessGuard` + `patterns.proxy.remote` (`RemoteAdminServiceProxy`, `AdminGrpcServiceImpl`, `AdminGrpcServer`, `AdminOperationsFactory`) |
| `patterns.facade` | `DonationWorkflowFacade`, `DonationWorkflowResult` |
| `patterns.adapter` | `NotificationChannel`, `NotificationMessage`, `DeliveryReceipt`, `InAppNotificationAdapter`, `EmailNotificationAdapter` (`SmtpEmailGateway`), `SmsNotificationAdapter` (`SmsProviderClient`), `SocialMediaAdapter` (`SocialMediaSdk`) |
| `patterns.template` | `AbstractReportGenerator`, `BeneficiaryImpactReportGenerator`, `DistributionActivityReportGenerator`, `FoodDemandReportGenerator`, `RequestStatusReportGenerator`, `NotificationDeliveryReportGenerator` |
| `patterns.state` | `PickupTaskState`, `PendingState`, `AssignedState`, `PickedUpState`, `DeliveredState`, `CancelledState` |
| `patterns.iterator` | `EventAggregate`, `EventCatalog`, `VolunteerEventSchedule`, `EventIterator`, `EventListIterator`, `UpcomingEventIterator`, `SkillMatchedEventIterator`, `RegistrationEventIterator` |
| `patterns.command` | `Command`, `CommandInvoker`, `MacroCommand`, `UpdateEventCommand`, `CancelEventCommand`, `MarkAttendanceCommand`, `AnnounceEventCommand`, `ToggleUserActiveCommand`, `GrantPermissionCommand`, `RevokePermissionCommand`, `AssignVolunteerCommand`, `UnassignVolunteerCommand`, `DecideRequestCommand` |
| `services` | `EventService` (Observer client + Proxy RealSubject), `AdminService` (Proxy RealSubject), `CommunicationService` (Adapter client), `ReceiptService` (Decorator client), `DonationService` (Strategy context + Factory client), `VolunteerMatchingService` (Strategy context), `CertificateService` (Factory + Decorator client), `VolunteerService`, `PickupTaskService` (State client) |
| `repositories` | `Repository<T>` + one repository per model and lookup table, `VolunteerRepository`, `CertificateRepository`, `AuditLogRepository`, `JdbcSupport` (shared JDBC helpers) |
| `controllers` | `Auth`, `Admin`, `User`, `Volunteer`, `Donation`, `Pickup`, `Beneficiary`, `Event`, `Notification`, `Report`, `Lookup` |
| `views.*` | `View`, `UITheme`, `Dialogs`, `WindowManager`, `ModuleView`, `HomeView`, `BackBar`, `DatePicker`, `SwingSupport` + screens in `auth`, `donor`, `volunteer`, `beneficiary`, `admin` (including `AuditLogView`, `BroadcastView`, `ManageDonationsView`, `PickupOversightPanel`), `lookups` |

## Implemented Design Patterns → where they live

| Pattern / Item | Location |
|---|---|
| Class diagram | `FoodBridge Class Diagram.svg`, `docs/class-diagram/foodbridge-class-diagram.png` |
| Strategy | `patterns/strategy` + `services/DonationService`, `services/VolunteerMatchingService` |
| Observer | `patterns/observer` + `services/EventService` |
| Decorator | `patterns/decorator` + `services/ReceiptService`, `services/CertificateService` |
| Factory | `patterns/factory` + `services/DonationService`, `services/CertificateService` |
| Singleton | `patterns/singleton/DatabaseManager` |
| Command | `patterns/command` (`Command`, `CommandInvoker`, `MacroCommand`, 10 concrete commands) + `repositories/AuditLogRepository`, `views/admin/AuditLogView` |
| Adapter | `patterns/adapter` (`NotificationChannel`, 4 channel adapters + adaptees) + `services/CommunicationService`, `views/admin/BroadcastView` |
| Facade | `patterns/facade` (`DonationWorkflowFacade`, `DonationWorkflowResult`) + `controllers/DonationController`, `views/admin/ManageDonationsView` |
| Template Method | `patterns/template` (`AbstractReportGenerator` + 5 concrete report generators) + `controllers/ReportController`, `views/admin/ImpactReportView` |
| Iterator | `patterns/iterator` (`EventAggregate`, `EventCatalog`, `VolunteerEventSchedule`, `EventIterator`, 4 concrete iterators) + `ManageEventsView`, `EventRegistrationView` |
| State | `patterns/state` (`PickupTaskState` + 5 concrete states) + `models/operations/PickupTask`, `services/PickupTaskService`, `views/admin/PickupOversightPanel` |
| Proxy | `patterns/proxy` (`EventOperations`, `EventServiceProxy`, `AdminOperations`, `AdminServiceProxy`, `AccessGuard`) + `patterns/proxy/remote` (gRPC Remote Proxy) |
| MVC | `models` / `views` / `controllers` |
| CRUD lookup tables | `docs/volunteer-crud-matrix.md` |

## Protection Proxy & Access Control

Administrative and event operations enforce active session authentication, role checks, and fine-grained
`AdminPermission` keys via the **Protection Proxy** layer (`patterns/proxy`):

- **`EventOperations` / `EventServiceProxy` / `EventService`:** `EventController(AuthController)` always wraps `EventService` behind `EventServiceProxy`.
  - Event mutations (`create`, `update`, `cancelEvent`, `reopenEvent`, `announceChange`) require `MANAGE_EVENTS`.
  - Registration/attendance admin operations (`listRegistrationsForEvent`, `markAttendance`, `revertAttendance`) require `MANAGE_EVENTS` or `MANAGE_VOLUNTEERS`.
  - Volunteers may register/view only their own registrations.
- **`AdminOperations` / `AdminServiceProxy` / `AdminService`:** `AdminController(AuthController)` always wraps `AdminService` behind `AdminServiceProxy`.
  - `addPermission` / `removePermission` require `MANAGE_PERMISSIONS` (and block revoking your own `MANAGE_PERMISSIONS`).
  - `getPermissions` allows reading your own permissions or requires `MANAGE_PERMISSIONS` for other admins.
- **`AccessGuard`:** Centralizes active-user, admin-role, self-or-admin, and permission verification across `EventServiceProxy`, `AdminServiceProxy`, `UserController` (`MANAGE_USERS`), and `LookupController` (`MANAGE_LOOKUPS`).
- **Remote Proxy over gRPC (`patterns/proxy/remote`, opt-in):**
  - `src/proto/admin_operations.proto` defines the gRPC contract for `AdminOperations`.
  - `RemoteAdminServiceProxy` implements `AdminOperations` over HTTP/2 + Protocol Buffers, allowing Protection Proxy (`AdminServiceProxy`) and Remote Proxy (`RemoteAdminServiceProxy`) to stack cleanly.
  - Leave `REMOTE_ADMIN_HOST` unset for normal local execution, or run `AdminGrpcServer` in Terminal 1 (`mvn compile exec:java -Dexec.mainClass=foodbridge.patterns.proxy.remote.AdminGrpcServer`) and launch Swing in Terminal 2 with `REMOTE_ADMIN_HOST=localhost mvn exec:java`. See [REQUIREMENTS.md](REQUIREMENTS.md) for full dependency and VPS details.

## Command Pattern (Undo Stack & Audit Log)

State-changing administrative actions are encapsulated as `Command` objects and executed through a session-shared `CommandInvoker` (`patterns/command`):

- **Undoable Commands:**
  - Events: `UpdateEventCommand` (snapshots full prior `Event`), `CancelEventCommand` (reopens via `reopenEvent`), `MarkAttendanceCommand` (transactionally restores attendance status and deducts credited `volunteer_hours` via `revertAttendance`).
  - **Users & Permissions:** `ToggleUserActiveCommand`, `GrantPermissionCommand`, `RevokePermissionCommand`, plus **`MacroCommand`** (atomic role-preset grant/revoke with automatic partial-failure rollback and transaction-style `BEGIN` / sub-commands / `COMMITTED` or `ROLLED_BACK` audit logging in `AdminPermissionsView`).
  - **Volunteer Pickups & Beneficiaries:** `AssignVolunteerCommand`, `UnassignVolunteerCommand`, `DecideRequestCommand`.
- **Non-Undoable Audited Command:** `AnnounceEventCommand` (`isUndoable() = false`) logs broadcasts to `audit_logs` without entering the Undo stack (sent announcements cannot be unsent).
- **Proxy + Command Collaboration:** Every command delegates to a Proxy-protected controller. If `AccessGuard` throws `SecurityException`, the command is never pushed onto `undoStack` and no `EXECUTE` row is saved to `audit_logs`.
- **Persistence & UI:** Every successful `execute()` and `undoLast()` persists an `EXECUTE` or `UNDO` row to PostgreSQL `audit_logs` via `AuditLogRepository`. Admins have **Undo** controls across management screens plus a dedicated **Audit log & Undo** view (`AuditLogView`).

## Additional Phase 2 Patterns (Adapter, Template Method, State, Iterator)

- **Communication Adapter (`patterns/adapter`):** `CommunicationService` delivers notifications uniformly across `InAppNotificationAdapter`, `EmailNotificationAdapter` (`SmtpEmailGateway`), `SmsNotificationAdapter` (`SmsProviderClient`), and `SocialMediaAdapter` (`SocialMediaSdk`), wired into `BroadcastView` and `NotificationsView`.
- **Reporting Template Method (`patterns/template`):** `AbstractReportGenerator` defines the report lifecycle (`fetchData` → `calculateStatistics` → `buildReportRows` → `summary` → `getFooter`) with 5 concrete generators (`BeneficiaryImpact`, `DistributionActivity`, `FoodDemand`, `RequestStatus`, `NotificationDelivery`), wired into `ImpactReportView`.
- **Pickup Lifecycle State (`patterns/state`):** `PickupTask` delegates state transitions (`assign`, `decline`, `pickUp`, `deliver`, `cancel`) to `PendingState`, `AssignedState`, `PickedUpState`, `DeliveredState`, and `CancelledState`, synced with donation statuses and surfaced in `PickupOversightPanel`.
- **Event Schedule Iterator (`patterns/iterator`):** `EventAggregate` (`createIterator`, `createUpcomingIterator`) is implemented by `EventCatalog` (`List<Event>`, plus `createSkillMatchedIterator(Volunteer)`) and `VolunteerEventSchedule` (`List<EventRegistration>`), producing `EventListIterator`, `UpcomingEventIterator`, `SkillMatchedEventIterator`, and `RegistrationEventIterator` for `ManageEventsView` and `EventRegistrationView`.

### Proxy, Command & Phase 2 Verification

Using the cross-platform (Linux & Windows) isolated-PostgreSQL runner:

```bash
python3 tests/run-proxy-tests.py --test-class EventServiceProxyTest --module proxy
python3 tests/run-proxy-tests.py --test-class AdminServiceProxyTest --module adminproxy
python3 tests/run-proxy-tests.py --test-class UserAndLookupAccessTest --module userlookup
python3 tests/run-proxy-tests.py --test-class CommandPatternTest --module command
python3 tests/run-proxy-tests.py --test-class RemoteAdminProxyTest --module remoteproxy
python3 tests/run-proxy-tests.py --test-class CommunicationAdapterTest --module adapter
python3 tests/run-proxy-tests.py --test-class DonationFacadeTest --module donationfacade
python3 tests/run-proxy-tests.py --test-class PickupTaskStateTest --module state
```

And standalone Iterator unit tests:
```bash
mvn -q compile && javac --release 17 -cp "target/classes:$(cat target/runtime.cp)" -d target/iterator-classes tests/IteratorPatternTest.java && java -cp "target/iterator-classes:target/classes:$(cat target/runtime.cp)" IteratorPatternTest
```

The same runner also executes the other suites on Linux or Windows (for example `--test-class MergedWorkflowTest --module merged --gui`, `--test-class BeneficiaryModuleTest --module beneficiary --gui`, `--test-class ReceiptModuleTest --module receipt --gui`).

## Desktop GUI Architecture

All Swing screens share a cohesive zero-dependency UI layer under `src/foodbridge/views/`:
- **`UITheme`:** Centralized colors, typography, cards, styled inputs/tables, blue-hover workspace tile buttons, and live orange unread-count notification badges.
- **`Dialogs`:** Consistent parent-centered modal error, warning, confirmation, prompt, and success dialogs.
- **`WindowManager`:** Prevents duplicate windows (singleton module/dialog tracking), manages focus/centering, and closes all child windows cleanly on logout.

## Suggested module split

| Module | Files |
|---|---|
| Users & auth | `models/users`, `UserRepository`, `AuthController`, `UserController`, `views/auth` (Login, Register, Profile), `ManageUsersView` |
| Donations (Factory + Strategy + Facade) | `models/donations` (minus Receipt), `patterns/factory`, `patterns/strategy`, `patterns/facade`, `DonationService`, `DonationRepository`, `DonationController`, `AddDonationView`, `PayDonationView`, `ManageDonationsView` |
| Receipts (Decorator) | `Receipt`, `patterns/decorator`, `ReceiptService`, `ReceiptRepository`, `ReceiptView` |
| Events & notifications (Observer) | `Event`, `EventRegistration`, `Notification`, `patterns/observer`, `EventService`, their repositories, `EventController`, `NotificationController`, event/notification views |
| Pickups, beneficiaries & reports | `PickupTask`, `Distribution`, `DonationRequest`, `ImpactReport`, their repositories, `PickupController`, `BeneficiaryController`, `ReportController`, `views/volunteer/PickupTasksView`, `views/beneficiary`, `ImpactReportView` |
| Lookups & database (Singleton) | `models/lookups`, `DatabaseManager`, `Repository<T>`, lookup repositories, `LookupController`, `views/lookups` |
| Volunteers (Strategy, Factory, Decorator, Observer) | `Volunteer`, `PickupTask`, `Event`, `EventRegistration`, `Notification`, `VolunteerHours`, the certificate classes, their patterns, services, repositories and controllers, `views/volunteer`, `VolunteerAssignmentView`, `NotificationsView` |

## Donation workflows (Facade)

`DonationWorkflowFacade` (`patterns/facade`) is one entry point for the donation workflows that span several
subsystems. It only calls them in the right order; the rules (only Posted donations can be paid or cancelled,
a money donation must be paid before it has a receipt) stay in the services and models.

| Call | What it does |
|---|---|
| `donateAndPay(details, options)` | Creates a money donation, pays it (Strategy), creates the receipt and builds its text (Decorator), notifies the donor (Adapter, IN_APP). Returns a `DonationWorkflowResult`. A declined payment leaves the donation Posted; a receipt failure after a successful payment still counts as paid. |
| `donateFood(details)` | Creates a food donation (this opens its PENDING pickup task) and notifies the donor. |
| `cancelDonation(id, donorId)` / `adminCancel(id)` | Cancels a Posted donation, cancels a food donation's open pickup task (`PickupTaskRepository.cancelOpenTaskForDonation`), and notifies the donor, the volunteer who had accepted the task and the beneficiary the delivery was planned for. If the task cannot be cancelled the donation is put back and the call fails. A donation a volunteer has already picked up (status *Picked up*) or delivered (*Delivered*) can no longer be cancelled or expire. |
| `expireOverdueDonations()` | Marks Posted food donations whose expiry date is before today as Expired, cancels their open pickup tasks and notifies the donor, volunteer and beneficiary. No scheduler: it runs when the admin opens **Manage donations** (first load) or clicks **Run expiry check**, and when a donor opens **My donations**. |

Pickup and delivery keep the donation status in step: marking a task picked up sets the donation to *Picked up*, delivering it sets *Delivered* (and tells the beneficiary). Expired donations are hidden from the beneficiary delivery list.

Screens: **Add donation** (money tab: *Donate & Pay* with receipt options; food tab) and **My donations** call the
facade through `DonationController`. Admins get **Manage donations** (filter by status/type, view details, cancel
Posted donations, run the expiry check) and shows a totals line (money received and money awaiting payment) plus a **Donor totals** button (what each donor has paid). It needs the `MANAGE_DONATIONS` permission. Money is only recorded: the app does not track spending or a fund balance. Donor screens run their
database calls on Swing workers (`DialogTask`).

Run the isolated facade tests (same prerequisites as the other runners):

```powershell
py tests/run-donation-facade-tests.py
```

## Receipts (Decorator)

Donors can open **My donations (pay / cancel)**, select a donation and click **Receipt**.
Money donations must be paid first; cancelled donations cannot receive a receipt. Food donations
include their item details. Opening a receipt again reuses its saved number and issue date.

The receipt window lets the donor independently select a thank-you message and tax information.
`ReceiptService` wraps `BasicReceipt` in `ThankYouDecorator`, `TaxInfoDecorator`, or both, according
to `ReceiptOptions`. Formatting choices do not modify the saved receipt. Tax information is a
general recordkeeping note; the application has no tax deduction or food valuation rules.
Receipt database operations run on a Swing worker.

Run the workflows that join donations, pickups, events and accounts (same prerequisites as beneficiary verification):

```powershell
py tests/run-merged-tests.py
py tests/run-merged-tests.py --gui
```

Run the isolated receipt database tests (same prerequisites):

```powershell
py tests/run-receipt-tests.py
py tests/run-receipt-tests.py --gui
```

For only the decorator checks, after compiling the application to `target/receipt-classes`:

```powershell
javac --release 17 -cp target/receipt-classes -d target/receipt-classes tests/ReceiptDecoratorTest.java
java -cp target/receipt-classes ReceiptDecoratorTest
```

## Beneficiary module

After login, beneficiaries can open **My profile**, **My requests**, and **Received distributions**.
Admins can open **Manage beneficiaries** (beneficiary list, request approval/rejection, delivery
recording) and **Impact reports**. Admin accounts must already exist; registration does not create them.
Load `database/seed.sql` for the food categories and units used by request forms.

The module keeps the existing schema and domain relationships. Requests start as `PENDING` and
admins can decide each request once as `APPROVED` or `REJECTED`. Approval and delivery are independent:
recording a distribution does not automatically fulfil a request. Delivery forms select existing food
donations and optionally a volunteer. Beneficiaries can only read their own requests and deliveries.
Database operations in these screens run on Swing workers, and logout closes module windows.

Distribution quantity remains the existing donation-level scalar. Item/unit allocation and inventory
deduction are not implemented; mixed-item donations remain supported by `FoodDonation`. Reports count
distinct beneficiary accounts as households served and count delivery records per volunteer over an
inclusive date range. Unassigned deliveries count in delivery totals but have no volunteer row.
Meals display as **N/A**, because no meal-count/conversion rule has been defined.

### Beneficiary verification

With Python 3.9+, JDK 17+, PostgreSQL tools and the Maven-cached PostgreSQL JDBC jar available, run:

```powershell
python tests/run-beneficiary-tests.py
python tests/run-beneficiary-tests.py --gui
```

The runner creates a fresh PostgreSQL cluster under `target/beneficiary-verification`, loads the
existing schema and lookup seeds, runs integration assertions, then stops and deletes that cluster.
It overrides database settings only for its Java child process and never uses the application database.
`--gui` also exercises real Swing screens and writes GUI captures under that target directory.
Use `--postgres-bin` or `--jdbc-jar` to supply tools installed elsewhere; `--help` lists the options.
