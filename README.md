# PayDemo - FinTech Wallet & Payment System

A production-grade **Paytm/PhonePe-style** backend built with Spring Boot. Handles user wallets, P2P money transfers, transaction history, scheduled payments, and admin oversight with financial-grade concurrency control and audit trails.

---

## Table of Contents

- [Tech Stack](#tech-stack)
- [Architecture](#architecture)
- [Database Schema](#database-schema)
- [API Endpoints](#api-endpoints)
- [Getting Started](#getting-started)
- [Configuration](#configuration)
- [Key Technical Decisions](#key-technical-decisions)
- [Testing](#testing)
- [Project Structure](#project-structure)
- [Dependencies](#dependencies)

---

## Tech Stack

| Category | Technology |
|----------|-----------|
| Language | Java 17 |
| Framework | Spring Boot 3.4.1 |
| Security | Spring Security 6, JWT (JJWT 0.12.6) |
| Database | PostgreSQL 16 |
| ORM | Spring Data JPA / Hibernate |
| Migrations | Liquibase |
| Rate Limiting | Bucket4j 8.7.0 |
| API Docs | SpringDoc OpenAPI 2.7.0 (Swagger UI) |
| Containerization | Docker, Docker Compose |
| Testing | JUnit 5, Testcontainers 1.20.4, MockMvc |
| Build Tool | Maven 3.9.x |

---

## Architecture

```
com.fintech.paydemo/
├── annotation/       @Auditable, @RateLimit custom annotations
├── aspect/           AOP aspects (audit logging, rate limiting)
├── config/           Spring configs (Security, JWT, Async, Scheduling, OpenAPI, Audit)
├── controller/       6 REST controllers (Auth, Wallet, Transfer, Admin, Notification, Scheduled)
├── dto/
│   ├── request/      RegisterRequest, LoginRequest, SendMoneyRequest, etc.
│   └── response/     ApiResponse<T>, AuthResponse, WalletResponse, etc.
├── exception/        8 custom exceptions + GlobalExceptionHandler
├── model/
│   ├── entity/       7 JPA entities (User, Wallet, Transaction, AuditLog, etc.)
│   └── enums/        Role, TransactionType, TransactionStatus, NotificationType, etc.
├── repository/       7 Spring Data JPA repositories
├── scheduler/        ScheduledTransactionExecutor, DailyLimitResetJob, TokenCleanupJob
├── security/         JwtTokenProvider, JwtAuthenticationFilter, CustomUserDetailsService
└── service/          8 service classes (Auth, Wallet, Transfer, Notification, Audit, etc.)
```

---

## Database Schema

7 tables managed by Liquibase migrations:

```
┌─────────────┐     ┌─────────────┐     ┌──────────────────┐
│    users     │────<│   wallets   │     │   transactions   │
│─────────────│     │─────────────│     │──────────────────│
│ id           │     │ id          │     │ id               │
│ email        │     │ user_id(FK) │     │ reference_id(UUID│
│ password     │     │ balance     │     │ sender_id(FK)    │
│ full_name    │     │ currency    │     │ receiver_id(FK)  │
│ phone        │     │ created_at  │     │ amount           │
│ role         │     │ updated_at  │     │ type             │
│ active       │     └─────────────┘     │ status           │
│ daily_limit  │                         │ description      │
│ daily_trans  │                         │ created_at       │
│ created_at   │                         └──────────────────┘
│ updated_at   │
└──────┬───────┘
       │
       ├────<┌──────────────────┐
       │     │  refresh_tokens  │
       │     │──────────────────│
       │     │ id               │
       │     │ user_id(FK)      │
       │     │ token            │
       │     │ revoked          │
       │     │ expires_at       │
       │     └──────────────────┘
       │
       ├────<┌──────────────────┐
       │     │  notifications   │
       │     │──────────────────│
       │     │ id               │
       │     │ user_id(FK)      │
       │     │ type             │
       │     │ title            │
       │     │ message          │
       │     │ read             │
       │     └──────────────────┘
       │
       ├────<┌──────────────────────────┐
       │     │  scheduled_transactions  │
       │     │──────────────────────────│
       │     │ id                       │
       │     │ sender_id(FK)            │
       │     │ receiver_id(FK)          │
       │     │ amount                   │
       │     │ cron_expression          │
       │     │ next_execution           │
       │     │ status                   │
       │     │ recurring                │
       │     └──────────────────────────┘
       │
       └────<┌──────────────────┐
             │   audit_logs     │
             │──────────────────│
             │ id               │
             │ user_id(FK)      │
             │ action           │
             │ entity_type      │
             │ entity_id        │
             │ old_value(JSON)  │
             │ new_value(JSON)  │
             │ ip_address       │
             └──────────────────┘
```

**Constraints:**
- `wallets.balance >= 0` (CHECK constraint prevents negative balances)
- `users.email` UNIQUE
- `transactions.reference_id` UNIQUE UUID
- `wallets.user_id` UNIQUE (1:1 with users)

---

## API Endpoints

**22 endpoints** across 6 controllers. All responses wrapped in `ApiResponse<T>`.

### Authentication (Public)

| Method | Endpoint | Description | Rate Limit |
|--------|----------|-------------|------------|
| `POST` | `/api/auth/register` | Register a new user account | 5 req/min |
| `POST` | `/api/auth/login` | Login with email and password | 5 req/min |
| `POST` | `/api/auth/refresh` | Refresh access token using refresh token | - |
| `POST` | `/api/auth/logout` | Logout and revoke all refresh tokens | - |

### Wallet (Authenticated - USER)

| Method | Endpoint | Description | Rate Limit |
|--------|----------|-------------|------------|
| `GET` | `/api/wallet` | Get current user's wallet balance | - |
| `POST` | `/api/wallet/add-money` | Add money to wallet | - |

### Transfer (Authenticated - USER)

| Method | Endpoint | Description | Rate Limit |
|--------|----------|-------------|------------|
| `POST` | `/api/transfer/send` | Send money to another user (P2P) | 10 req/min |
| `GET` | `/api/transfer/history` | Get transaction history (filtered, paginated) | 30 req/min |
| `GET` | `/api/transfer/{referenceId}/status` | Poll transaction status by UUID | - |

**History Query Parameters:** `type`, `status`, `from`, `to` (ISO datetime), `page`, `size`

### Notifications (Authenticated - USER)

| Method | Endpoint | Description |
|--------|----------|-------------|
| `GET` | `/api/notifications` | Get notifications (paginated) |
| `GET` | `/api/notifications/unread-count` | Get unread notification count |
| `PUT` | `/api/notifications/{id}/read` | Mark a notification as read |
| `PUT` | `/api/notifications/read-all` | Mark all notifications as read |

### Scheduled Transactions (Authenticated - USER)

| Method | Endpoint | Description |
|--------|----------|-------------|
| `POST` | `/api/scheduled-transactions` | Create a scheduled/recurring payment |
| `GET` | `/api/scheduled-transactions` | List scheduled transactions (paginated) |
| `DELETE` | `/api/scheduled-transactions/{id}` | Cancel a scheduled transaction |

### Admin (Authenticated - ADMIN only)

| Method | Endpoint | Description |
|--------|----------|-------------|
| `GET` | `/api/admin/users` | List all users (paginated) |
| `GET` | `/api/admin/users/{id}` | Get user details by ID |
| `PUT` | `/api/admin/users/{id}/status` | Activate / deactivate a user |
| `PUT` | `/api/admin/users/{id}/daily-limit` | Update user's daily transfer limit |
| `GET` | `/api/admin/transactions` | List all transactions (paginated) |
| `GET` | `/api/admin/audit-logs` | Query audit logs (filtered) |
| `GET` | `/api/admin/dashboard/stats` | Get system dashboard statistics |

---

## Getting Started

### Prerequisites

- **Java 17+** (JDK)
- **Docker** and **Docker Compose** (for PostgreSQL)
- **Maven 3.9+** (or use the included `mvnw` wrapper)

### 1. Clone the repository

```bash
git clone https://github.com/omaherrao25/Fintech-Payment-Demo.git
cd Fintech-Payment-Demo
```

### 2. Start PostgreSQL

```bash
docker-compose up -d postgres
```

### 3. Run the application

```bash
./mvnw spring-boot:run
```

The app starts at **http://localhost:8080**. Liquibase automatically runs all migrations on startup.

### 4. Open Swagger UI

Navigate to **http://localhost:8080/swagger-ui.html** to explore and test all endpoints.

### 5. Seed Admin User

A default admin user is seeded by the migration:

| Field | Value |
|-------|-------|
| Email | `admin@paydemo.com` |
| Password | `Admin@123` |
| Role | ADMIN |

### 6. Quick Test Flow

```bash
# Register a new user
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"fullName":"John Doe","email":"john@example.com","password":"password123"}'

# Login (copy the accessToken from response)
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"john@example.com","password":"password123"}'

# Add money (replace <TOKEN> with your accessToken)
curl -X POST http://localhost:8080/api/wallet/add-money \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"amount":5000,"description":"Initial deposit"}'

# Check wallet balance
curl http://localhost:8080/api/wallet \
  -H "Authorization: Bearer <TOKEN>"
```

### Run with Docker (Full Stack)

```bash
docker-compose up --build
```

This starts both PostgreSQL and the application in containers.

---

## Configuration

All values are configurable via environment variables or `application.yml`.

### Environment Variables

| Variable | Default | Description |
|----------|---------|-------------|
| `DB_HOST` | `localhost` | PostgreSQL host |
| `DB_PORT` | `5432` | PostgreSQL port |
| `DB_NAME` | `paydemo` | Database name |
| `DB_USERNAME` | `paydemo` | Database username |
| `DB_PASSWORD` | `paydemo123` | Database password |
| `JWT_SECRET` | (built-in default) | JWT signing key (min 256-bit) |
| `SERVER_PORT` | `8080` | Application server port |
| `ADMIN_PASSWORD` | `Admin@123` | Seeded admin user password |

### JWT Settings

| Setting | Default |
|---------|---------|
| Access token expiration | 15 minutes |
| Refresh token expiration | 7 days |
| Algorithm | HMAC-SHA256 |

### Connection Pool (HikariCP)

| Setting | Value |
|---------|-------|
| Maximum pool size | 20 |
| Minimum idle connections | 5 |

### Application Defaults

| Setting | Value |
|---------|-------|
| Default daily transfer limit | ₹50,000 |
| Wallet currency | INR |
| Hibernate DDL auto | `none` (Liquibase manages schema) |

### Spring Profiles

| Profile | Purpose |
|---------|---------|
| `default` | Production-ready configuration |
| `dev` | Enables SQL logging and debug-level logs |
| `test` | Uses Testcontainers PostgreSQL for integration tests |

---

## Key Technical Decisions

### 1. Pessimistic Locking for Wallet Updates
```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("SELECT w FROM Wallet w WHERE w.user.id = :userId")
Optional<Wallet> findByUserIdWithLock(Long userId);
```
Uses `SELECT ... FOR UPDATE` to prevent concurrent balance modifications. Correctness over throughput for financial operations.

### 2. Lock Ordering to Prevent Deadlocks
```java
// Always lock lower user ID first
Long firstId = Math.min(sender.getId(), receiver.getId());
Long secondId = Math.max(sender.getId(), receiver.getId());
Wallet firstWallet = walletRepository.findByUserIdWithLock(firstId);
Wallet secondWallet = walletRepository.findByUserIdWithLock(secondId);
```
When two users transfer to each other simultaneously, consistent lock ordering eliminates deadlocks.

### 3. AOP-based Audit Logging
```java
@Auditable(action = AuditAction.TRANSFER_SENT, entityType = "Transaction")
public TransactionResponse sendMoney(SendMoneyRequest request) { ... }
```
The `@Auditable` annotation + `AuditAspect` keeps business logic clean while persisting audit trails asynchronously.

### 4. AOP-based Rate Limiting
```java
@RateLimit(requests = 5, durationSeconds = 60)
public ResponseEntity<ApiResponse<AuthResponse>> login(...) { ... }
```
In-memory Bucket4j token buckets keyed by IP + method. Applied via `@RateLimit` annotation.

### 5. Refresh Token Rotation
On every `/api/auth/refresh` call, the old token is revoked and a new one is issued. If a revoked token is reused (possible token theft), all sessions for that user are invalidated.

### 6. Async Notifications
```java
@Async
@Transactional(propagation = Propagation.REQUIRES_NEW)
public void notifyDebit(User user, ...) { ... }
```
Notification creation runs in a separate thread and transaction, so notification failures never roll back transfers.

### 7. Database Constraint Safety
The `CHECK (balance >= 0)` constraint on the wallets table acts as a final safety net. Even if application-level checks fail, the database will reject negative balances.

---

## Testing

### Run Unit Tests

```bash
./mvnw test -Dtest="*Test" -DfailIfNoTests=false
```

### Run Integration Tests (requires Docker)

Integration tests use **Testcontainers** to spin up a real PostgreSQL 16 instance:

```bash
./mvnw test
```

### Test Coverage

| Test | What It Covers |
|------|---------------|
| `JwtTokenProviderTest` | Token generation, validation, email extraction |
| `AuthServiceTest` | Registration, login, duplicate email handling (mocked) |
| `AuthIntegrationTest` | Full auth flow: register → login → refresh → logout |
| `ConcurrencyIntegrationTest` | 10 concurrent P2P transfers verifying money conservation |

The **Concurrency Integration Test** is particularly important — it runs 10 simultaneous transfers between two users and asserts that the total money in the system is conserved (no lost or duplicated funds).

---

## Project Structure

```
Fintech-Payment-Demo/
├── .env.example                    # Environment variable template
├── .gitignore
├── docker-compose.yml              # PostgreSQL 16 + App services
├── Dockerfile                      # Multi-stage build (JDK → JRE)
├── mvnw / mvnw.cmd                 # Maven wrapper
├── pom.xml                         # Project dependencies
└── src/
    ├── main/
    │   ├── java/com/fintech/paydemo/
    │   │   ├── PayDemoApplication.java
    │   │   ├── annotation/
    │   │   │   ├── Auditable.java
    │   │   │   └── RateLimit.java
    │   │   ├── aspect/
    │   │   │   ├── AuditAspect.java
    │   │   │   └── RateLimitAspect.java
    │   │   ├── config/
    │   │   │   ├── AsyncConfig.java
    │   │   │   ├── AuditConfig.java
    │   │   │   ├── JwtConfig.java
    │   │   │   ├── OpenApiConfig.java
    │   │   │   ├── SchedulingConfig.java
    │   │   │   └── SecurityConfig.java
    │   │   ├── controller/
    │   │   │   ├── AdminController.java
    │   │   │   ├── AuthController.java
    │   │   │   ├── NotificationController.java
    │   │   │   ├── ScheduledTransactionController.java
    │   │   │   ├── TransferController.java
    │   │   │   └── WalletController.java
    │   │   ├── dto/
    │   │   │   ├── request/        (8 request DTOs)
    │   │   │   └── response/       (10 response DTOs)
    │   │   ├── exception/
    │   │   │   ├── GlobalExceptionHandler.java
    │   │   │   └── ...             (8 custom exceptions)
    │   │   ├── model/
    │   │   │   ├── entity/         (7 JPA entities)
    │   │   │   └── enums/          (6 enums)
    │   │   ├── repository/         (7 JPA repositories)
    │   │   ├── scheduler/
    │   │   │   ├── DailyLimitResetJob.java
    │   │   │   ├── ExpiredTokenCleanupJob.java
    │   │   │   └── ScheduledTransactionExecutor.java
    │   │   ├── security/
    │   │   │   ├── CustomUserDetailsService.java
    │   │   │   ├── JwtAuthenticationFilter.java
    │   │   │   ├── JwtTokenProvider.java
    │   │   │   └── SecurityUtils.java
    │   │   └── service/            (8 service classes)
    │   └── resources/
    │       ├── application.yml
    │       ├── application-dev.yml
    │       └── db/changelog/       (8 Liquibase SQL migrations)
    └── test/
        ├── java/com/fintech/paydemo/
        │   ├── integration/
        │   │   ├── BaseIntegrationTest.java
        │   │   ├── AuthIntegrationTest.java
        │   │   └── ConcurrencyIntegrationTest.java
        │   └── service/
        │       ├── AuthServiceTest.java
        │       └── JwtTokenProviderTest.java
        └── resources/
            └── application-test.yml
```

---

## Dependencies

### Runtime Dependencies

| Dependency | Version | Purpose |
|-----------|---------|---------|
| Spring Boot Starter Web | 3.4.1 | REST API framework |
| Spring Boot Starter Data JPA | 3.4.1 | Database access with Hibernate ORM |
| Spring Boot Starter Security | 3.4.1 | Authentication and authorization |
| Spring Boot Starter Validation | 3.4.1 | Bean validation (Jakarta) |
| Spring Boot Starter AOP | 3.4.1 | Aspect-oriented programming |
| Spring Boot Starter Actuator | 3.4.1 | Health checks and monitoring |
| PostgreSQL Driver | (managed) | JDBC driver for PostgreSQL |
| Liquibase Core | (managed) | Database schema migration |
| JJWT API | 0.12.6 | JWT token creation and parsing |
| JJWT Impl | 0.12.6 | JWT implementation |
| JJWT Jackson | 0.12.6 | JWT JSON serialization |
| Bucket4j Core | 8.7.0 | Token-bucket rate limiting |
| SpringDoc OpenAPI UI | 2.7.0 | Swagger UI and API documentation |
| Lombok | (managed) | Boilerplate reduction (compile-time only) |

### Test Dependencies

| Dependency | Version | Purpose |
|-----------|---------|---------|
| Spring Boot Starter Test | 3.4.1 | JUnit 5, Mockito, AssertJ, MockMvc |
| Spring Security Test | (managed) | Security testing utilities |
| Testcontainers | 1.20.4 | Docker-based integration testing |
| Testcontainers PostgreSQL | 1.20.4 | PostgreSQL container for tests |
| Testcontainers JUnit Jupiter | 1.20.4 | JUnit 5 integration for Testcontainers |

### Scheduled Jobs

| Job | Schedule | Description |
|-----|----------|-------------|
| `ScheduledTransactionExecutor` | Every 60 seconds | Executes due scheduled/recurring payments |
| `DailyLimitResetJob` | Midnight daily (`0 0 0 * * *`) | Resets all users' daily transferred amounts |
| `ExpiredTokenCleanupJob` | Every 6 hours (`0 0 */6 * * *`) | Purges expired and revoked refresh tokens |

---

## License

This project is for educational and demonstration purposes.
