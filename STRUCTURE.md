# FoodBridge – Java project structure (MVC, matches the class diagram)

```
FoodBridge/
└── src/
    └── foodbridge/
        ├── Main.java
        │
        ├── models/
        │   ├── users/
        │   │   ├── User.java                     (abstract)
        │   │   ├── Volunteer.java                extends User
        │   │   ├── Donor.java                    extends User
        │   │   ├── Beneficiary.java              extends User
        │   │   └── Admin.java                    extends User
        │   ├── donations/
        │   │   ├── Donation.java                 (abstract) Factory: Product
        │   │   ├── MoneyDonation.java            Factory: ConcreteProduct
        │   │   ├── FoodDonation.java             Factory: ConcreteProduct (contains FoodItem)
        │   │   ├── FoodItem.java
        │   │   ├── MoneyTotals.java
        │   │   ├── Receipt.java
        │   │   ├── DonationProcessingResult.java
        │   │   └── DonationDetails.java          helper (not in diagram)
        │   ├── operations/
        │   │   ├── Event.java
        │   │   ├── EventRegistration.java
        │   │   ├── Notification.java
        │   │   ├── PickupTask.java
        │   │   ├── Distribution.java
        │   │   ├── DonationRequest.java
        │   │   ├── ImpactReport.java
        │   │   ├── GeneratedReport.java
        │   │   ├── VolunteerHours.java
        │   │   ├── AuditLogEntry.java
        │   │   ├── Certificate.java              (abstract) Factory: Product
        │   │   ├── ParticipationCertificate.java Factory: ConcreteProduct
        │   │   └── AchievementCertificate.java   Factory: ConcreteProduct
        │   ├── lookups/                          (CRUD tables, edited by Admin)
        │   │   ├── Area.java
        │   │   ├── DonationStatus.java
        │   │   ├── EventType.java
        │   │   ├── FoodCategory.java
        │   │   └── Unit.java
        │   └── enums/
        │       ├── PickupTaskStatus.java
        │       └── AdminPermission.java
        │
        ├── patterns/
        │   ├── singleton/
        │   │   └── DatabaseManager.java
        │   ├── factory/
        │   │   ├── DonationFactory.java          (abstract) Creator
        │   │   ├── MoneyDonationFactory.java     ConcreteCreator
        │   │   ├── FoodDonationFactory.java      ConcreteCreator
        │   │   ├── CertificateFactory.java       (abstract) Creator
        │   │   ├── ParticipationCertificateFactory.java  ConcreteCreator
        │   │   └── AchievementCertificateFactory.java    ConcreteCreator
        │   ├── strategy/
        │   │   ├── DonationProcessingStrategy.java  (interface)
        │   │   ├── CashStrategy.java
        │   │   ├── CheckStrategy.java
        │   │   ├── OnlineStrategy.java
        │   │   ├── VolunteerMatchingStrategy.java   (interface)
        │   │   ├── SkillMatchStrategy.java
        │   │   ├── AvailabilityMatchStrategy.java
        │   │   ├── PreferenceMatchStrategy.java
        │   │   └── MatchCriteria.java            helper
        │   ├── observer/
        │   │   ├── Subject.java                  (interface)
        │   │   ├── EventObserver.java            (interface)
        │   │   ├── EventPublisher.java           ConcreteSubject
        │   │   ├── NotificationLogger.java       ConcreteObserver
        │   │   └── VolunteerObserver.java        ConcreteObserver
        │   ├── facade/
        │   │   ├── DonationWorkflowFacade.java   Facade (donate and pay, donate food, cancel, expire)
        │   │   └── DonationWorkflowResult.java   helper (returned by donateAndPay)
        │   ├── proxy/
        │   │   ├── EventOperations.java          Subject (interface)
        │   │   ├── EventServiceProxy.java        Protection Proxy
        │   │   ├── AdminOperations.java          Subject (interface)
        │   │   ├── AdminServiceProxy.java        Protection Proxy
        │   │   ├── AccessGuard.java              centralized auth & permission guard
        │   │   └── remote/
        │   │       ├── RemoteAdminServiceProxy.java  gRPC Remote Proxy
        │   │       ├── AdminGrpcServiceImpl.java     gRPC server adapter
        │   │       ├── AdminGrpcServer.java          standalone JVM #2 server
        │   │       └── AdminOperationsFactory.java   local vs gRPC selector
        │   ├── command/
        │   │   ├── Command.java                  (interface)
        │   │   ├── CommandInvoker.java           Invoker (Undo stack + audit_logs)
        │   │   ├── MacroCommand.java             Composite Command (presets + rollback)
        │   │   └── *Command.java                 10 ConcreteCommands
        │   ├── adapter/
        │   │   ├── NotificationChannel.java      Target (interface)
        │   │   ├── InAppNotificationAdapter.java
        │   │   ├── EmailNotificationAdapter.java (+ SmtpEmailGateway)
        │   │   ├── SmsNotificationAdapter.java   (+ SmsProviderClient)
        │   │   └── SocialMediaAdapter.java       (+ SocialMediaSdk)
        │   ├── template/
        │   │   ├── AbstractReportGenerator.java  AbstractClass (Template Method)
        │   │   └── *ReportGenerator.java         5 ConcreteClasses
        │   ├── state/
        │   │   ├── PickupTaskState.java          State (interface)
        │   │   └── Pending/Assigned/PickedUp/Delivered/CancelledState.java
        │   ├── iterator/
        │   │   ├── EventAggregate.java           Aggregate (interface)
        │   │   ├── EventCatalog.java             ConcreteAggregate (List<Event>)
        │   │   ├── VolunteerEventSchedule.java   ConcreteAggregate (List<EventRegistration>)
        │   │   ├── EventIterator.java            Iterator (interface)
        │   │   └── EventList/Upcoming/SkillMatched/RegistrationEventIterator.java
        │   └── decorator/
        │       ├── ReceiptComponent.java         (interface)
        │       ├── BasicReceipt.java             ConcreteComponent
        │       ├── ReceiptDecorator.java         (abstract) Decorator
        │       ├── ThankYouDecorator.java        ConcreteDecorator
        │       ├── TaxInfoDecorator.java         ConcreteDecorator
        │       ├── ReceiptOptions.java           helper
        │       ├── CertificateComponent.java     (interface)
        │       ├── BasicCertificate.java         ConcreteComponent
        │       ├── CertificateDecorator.java     (abstract) Decorator
        │       ├── HoursBreakdownDecorator.java  ConcreteDecorator
        │       └── SignatureDecorator.java       ConcreteDecorator
        │
        ├── services/
        │   ├── AdminService.java
        │   ├── CommunicationService.java         Adapter client
        │   ├── EventService.java                 Observer client + Proxy RealSubject
        │   ├── DonationService.java              Strategy context + Factory client
        │   ├── ReceiptService.java               Decorator client
        │   ├── VolunteerMatchingService.java     Strategy context
        │   ├── CertificateService.java           Factory + Decorator client
        │   ├── VolunteerService.java
        │   └── PickupTaskService.java            State client
        │
        ├── repositories/
        │   ├── Repository.java                   (generic CRUD interface)
        │   ├── AuditLogRepository.java
        │   ├── UserRepository.java
        │   ├── AdminRepository.java
        │   ├── DonationRepository.java
        │   ├── ReceiptRepository.java
        │   ├── PickupTaskRepository.java
        │   ├── DistributionRepository.java
        │   ├── DonationRequestRepository.java
        │   ├── EventRepository.java
        │   ├── EventRegistrationRepository.java
        │   ├── NotificationRepository.java
        │   ├── AreaRepository.java
        │   ├── DonationStatusRepository.java
        │   ├── EventTypeRepository.java
        │   ├── FoodCategoryRepository.java
        │   ├── UnitRepository.java
        │   ├── VolunteerRepository.java
        │   ├── CertificateRepository.java
        │   └── JdbcSupport.java                  shared JDBC helpers
        │
        ├── controllers/
        │   ├── AuthController.java
        │   ├── AdminController.java
        │   ├── UserController.java
        │   ├── VolunteerController.java
        │   ├── DonationController.java
        │   ├── PickupController.java
        │   ├── BeneficiaryController.java
        │   ├── EventController.java
        │   ├── NotificationController.java
        │   ├── ReportController.java
        │   └── LookupController.java
        │
        └── views/
            ├── View.java                         (interface)
            ├── HomeView.java
            ├── SwingSupport.java                 shared Swing helpers
            ├── ModuleView.java                   shared Swing worker and table helpers
            ├── auth/
            │   ├── LoginView.java
            │   ├── RegisterView.java
            │   ├── ProfileView.java
            │   └── NotificationsView.java
            ├── donor/
            │   ├── AddDonationView.java
            │   ├── PayDonationView.java
            │   ├── ReceiptView.java
            │   └── DialogTask.java               runs a controller call on a Swing worker for the donor dialogs
            ├── volunteer/
            │   ├── VolunteerPanelView.java
            │   ├── VolunteerProfileView.java
            │   ├── PickupTasksView.java
            │   ├── EventRegistrationView.java
            │   └── HoursCertificateView.java
            ├── beneficiary/
            │   ├── BeneficiaryProfileView.java
            │   ├── DonationRequestView.java
            │   └── ReceivedDistributionsView.java
            ├── admin/
            │   ├── ManageBeneficiariesView.java
            │   ├── ManageDonationsView.java      admin: filter, view, cancel donations, run expiry check
            │   ├── ManageUsersView.java
            │   ├── AdminPermissionsView.java     single & MacroCommand preset permissions per admin
            │   ├── AuditLogView.java             Command audit_logs + session Undo
            │   ├── BroadcastView.java            multi-channel Adapter broadcasts
            │   ├── ManageEventsView.java
            │   ├── ImpactReportView.java         Template Method report viewer
            │   ├── PickupOversightPanel.java     State pattern pickup task oversight
            │   └── VolunteerAssignmentView.java
            └── lookups/
                ├── AreaView.java
                ├── DonationStatusView.java
                ├── EventTypeView.java
                ├── FoodCategoryView.java
                └── UnitView.java
```

Counts: 33 models + 86 pattern classes + 9 services + 20 repositories + 11 controllers + 41 views + Main = 201 files
(the tree above lists the main classes of each folder, not every file).
Integration and Swing smoke tests live under `tests/`; generated outputs stay under `target/`.

Package name of each file = its folder, e.g. `src/foodbridge/models/users/Donor.java` starts with
`package foodbridge.models.users;`

Rule: views call controllers, controllers call services/repositories, repositories use
`DatabaseManager.getInstance()`. Models never import views or controllers.
