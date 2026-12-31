# Setora — Technical Documentation

> **Status:** Initial Version (`v0.1`) — This document serves as a baseline technical reference for the Setora platform and will be expanded and updated as the project evolves.

---

## 1. Project Overview

**Setora** is a full-stack appointment booking and business management platform composed of two main applications inside a monorepo:

* **`setora-backend/`** — A Java / Spring Boot REST & WebSocket API backed by PostgreSQL, Liquibase migrations, Stripe billing, email notifications, and DeepL review translation.
* **`setora-frontend/`** — An Angular (with SSR support) single-page application using Tailwind/CSS, Google Maps integration, STOMP WebSockets, and Transloco internationalization (`ro` / `en`).

---

## 2. Local Development Commands

### Prerequisites
* **Java 25** (configured via Gradle toolchain in `setora-backend/build.gradle`)
* **Docker & Docker Compose** (for the local PostgreSQL 16 database)
* **Node.js (v22+)** & **npm (`11.13.0`)**

### 2.1. Clone the Repository
```bash
git clone https://github.com/xByteForge/Setora.git
cd Setora
```

### 2.2. Database & Backend Setup (`setora-backend`)
```bash
cd setora-backend

# 1. Create local environment file from the template
cp .env.example .env

# 2. Start PostgreSQL 16 in Docker
docker compose up -d

# 3. Verify the database container is healthy
docker ps

# 4. Run the Spring Boot backend (runs Liquibase migrations automatically)
./gradlew bootRun
```

Useful backend URLs once running:
* **API Base URL:** `http://localhost:8080`
* **Swagger UI (OpenAPI):** `http://localhost:8080/swagger-ui.html`

Useful backend maintenance & quality commands:
```bash
# Run all backend tests (uses H2 in-memory DB via test profile / Testcontainers)
./gradlew test

# Check formatting (Spotless / Palantir Java Format)
./gradlew spotlessCheck

# Auto-format backend Java code
./gradlew spotlessApply

# Stop PostgreSQL container (keep data)
docker compose down

# Stop PostgreSQL container and wipe database volume
docker compose down -v
```

### 2.3. Frontend Setup (`setora-frontend`)
```bash
cd setora-frontend

# 1. Install dependencies
npm install

# 2. Start Angular dev server with API proxy to localhost:8080
npm start
```

Useful frontend URL & commands:
* **Frontend URL:** `http://localhost:4200` (requests to `/api/*` are proxied to `http://localhost:8080` via `proxy.conf.json`)

```bash
# Build for production (includes SSR server bundle)
npm run build

# Serve the SSR build locally
npm run serve:ssr:setora-frontend

# Run unit tests (Vitest + jsdom)
npm test

# Run Prettier check & ESLint
npm run quality

# Auto-format frontend files
npm run format
```

---

## 3. Technologies & Frameworks

### 3.1. Backend (`setora-backend/build.gradle`)

| Technology / Library | Version | How It Is Applied in Setora |
| :--- | :--- | :--- |
| **Java** | `25` | Primary backend language (Gradle Java Toolchain). |
| **Spring Boot** | `4.1.2` | Core application framework (`spring-boot-starter-webmvc`, `data-jpa`, `validation`, `security`, `websocket`, `mail`, `cache`). |
| **Spring Security & OAuth2 Resource Server** | Managed by Boot `4.1.2` | Stateless JWT-based authentication & role-based authorization (`SecurityConfig`, `JwtStompChannelInterceptor`). |
| **PostgreSQL** | `16-alpine` (Docker) / JDBC driver | Primary relational database for users, businesses, services, employees, schedules, appointments, reviews, and subscriptions. |
| **Liquibase** | Managed by Boot `4.1.2` | Version-controlled database schema migrations (`classpath:db/changelog/db.changelog-master.yaml`), with Hibernate `ddl-auto=validate`. |
| **Springdoc OpenAPI** | `3.2.0` | Auto-generates interactive Swagger UI & OpenAPI 3 specs for all REST controllers. |
| **Stripe Java SDK** | `35.0.0` | Handles business subscription checkout sessions, billing portal, and webhook verification. |
| **DeepL Java SDK** | `1.10.1` | Optional on-demand translation of user reviews (`TRANSLATION_PROVIDER=deepl`). |
| **Caffeine Cache** | Managed by Boot `4.1.2` | In-memory caching for translated reviews (`reviewTranslations`, max 5,000 entries, 7-day TTL). |
| **Lombok** | Managed by Boot `4.1.2` | Reduces boilerplate (`@Getter`, `@Setter`, `@RequiredArgsConstructor`, `@Slf4j`). |
| **JUnit 5, Mockito, Testcontainers, H2, ArchUnit** | Testcontainers `1.21.3`, ArchUnit `1.4.1` | Unit tests, WebMvc slice tests, PostgreSQL container integration tests, and architecture rule enforcement. |
| **Spotless** | `8.8.0` | Enforces consistent Java code formatting using `palantirJavaFormat()`. |

### 3.2. Frontend (`setora-frontend/package.json`)

| Technology / Library | Version | How It Is Applied in Setora |
| :--- | :--- | :--- |
| **Angular** | `^22.2.0` | Core SPA framework using standalone components, signals/RxJS, and View Transitions. |
| **Angular SSR & Express** | `@angular/ssr ^22.2.6`, `express ^5.1.0` | Server-Side Rendering & client hydration (`provideClientHydration()`). |
| **TypeScript** | `~6.0.2` | Strongly typed frontend codebase. |
| **RxJS** | `~7.8.0` | Reactive HTTP calls, state streams, and WebSocket message handling. |
| **@ngneat/transloco** | `^6.0.4` | Runtime internationalization supporting Romanian (`ro`) and English (`en`). |
| **@angular/google-maps** | `^22.3.0` | Interactive map view for business discovery and location selection. |
| **@stomp/stompjs** | `^7.5.0` | STOMP over WebSocket client connecting to `/ws` for real-time in-app notifications. |
| **@lucide/angular** | `^1.71.0` | Consistent vector icon set across the UI. |
| **@photostructure/tz-lookup** | `^11.8.0` | Resolves IANA timezones from geographic coordinates. |
| **country-state-city** | `^3.2.1` | Structured country/state/city selection for business addresses. |
| **Vitest & jsdom** | `^5.0.0` / `^30.0.0` | Fast unit testing for Angular services and components. |
| **ESLint & Prettier** | `^10.14.0` / `^3.10.1` | Static analysis (`angular-eslint`) and automated code formatting. |

---

## 4. Architecture & Design Patterns

### 4.1. Package-by-Feature (Modular Monolith)
Instead of grouping all controllers, services, and repositories globally, `setora-backend` is organized by **business domain** (`appointment`, `auth`, `business`, `employees`, `notification`, `payment`, `preferredBusiness`, `review`, `schedule`, `serviceItem`, `subscription`, `translation`, `user`).
* **Benefit:** High cohesion and low coupling. Each feature module owns its entities, DTOs, services, controllers, and repositories, making it easy for multiple developers to work in parallel and straightforward to extract a module later if needed.

### 4.2. Layered Architecture & DTO/Mapper Pattern
Every feature follows a strict `Controller → Service → Repository` flow, never exposing JPA entities directly in REST responses.
* **Benefit:** Prevents accidental lazy-loading serialization errors (`open-in-view=false`), decouples internal database schema from public API contracts, and keeps validation/business rules isolated in the service layer.

### 4.3. Pessimistic Locking for Concurrency Control
When booking an appointment, `AppointmentService` acquires a `PESSIMISTIC_WRITE` database lock on the target `Employee` row before checking overlapping appointments and saving.
* **Benefit:** Eliminates race conditions (double-booking the exact same time slot) when two clients attempt to book the same employee concurrently.

### 4.4. Transactional Event Listener for Real-Time Notifications
Notifications are persisted inside a transaction and published via Spring application events (`NotificationSaved`), which `LiveNotificationPusher` consumes only **after commit** (`@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`).
* **Benefit:** Guarantees the frontend never receives a WebSocket push for a notification that hasn't been committed to PostgreSQL (or was rolled back), and ensures a WebSocket failure never rolls back the primary business transaction.

### 4.5. Centralized Exception Handling (`@RestControllerAdvice`)
`GlobalExceptionHandler` maps custom domain exceptions (`SlotTakenException`, `InvalidInputException`, `DataConflictException`, etc.) and framework exceptions into a uniform `ApiErrorResponse(code, message, fieldErrors)` payload.
* **Benefit:** Consistent, machine-readable error contracts for the Angular frontend without `try/catch` boilerplate in controllers.

### 4.6. Stateless JWT Security (REST + WebSocket)
HTTP endpoints use Spring Security's OAuth2 Resource Server JWT validation, while WebSocket STOMP connections authenticate via `JwtStompChannelInterceptor` on the `CONNECT` frame.
* **Benefit:** Horizontal scalability without server-side HTTP session state, and unified token-based auth across both REST and real-time channels.

---

## 5. Critical Code Snippets

### 5.1. Concurrency-Safe Appointment Creation
`setora-backend/src/main/java/com/byteforge/setorabackend/appointment/AppointmentService.java`

```java
@Transactional
public AppointmentResponseDto createAppointment(@Valid CreateAppointmentRequestDto request) {
    // ... input & null checks ...

    ServiceItem service = serviceItemService.findById(request.serviceId());
    Employee employee = employeeService.findByIdForUpdate(request.employeeId()); // PESSIMISTIC_WRITE lock

    Business business = service.getBusiness();
    BusinessConsistency.requireEmployeeWorksForService(employee, service);

    if (request.businessId() != null) {
        BusinessConsistency.requireServiceInBusiness(service, request.businessId());
    }

    // ... resolve registered clientId or guest client details ...

    ZoneId timezone = business.getTimezone() != null ? business.getTimezone() : ZoneId.of("Europe/Bucharest");
    ZonedDateTime start = request.date().atTime(request.startTime()).atZone(timezone);
    ZonedDateTime end = start.plusMinutes(service.getDurationMinutes());
    DateTimeUtils.requireAppointmentDateAfterLocalBusinessTime(
            timezone, request.date().atTime(request.startTime()));

    // ... populate Appointment entity ...

    if (existsOverlappingAppointments(appointment)) {
        throw new InvalidStateException("The selected time slot is not available");
    }

    Appointment saved = appointmentRepository.save(appointment);
    return AppointmentMapper.toResponseDto(saved);
}
```

### 5.2. Post-Commit WebSocket Notification Push
`setora-backend/src/main/java/com/byteforge/setorabackend/notification/LiveNotificationPusher.java`

```java
@Slf4j
@Component
@RequiredArgsConstructor
public class LiveNotificationPusher {

    public static final String QUEUE = "/queue/notifications";
    private final SimpMessagingTemplate messagingTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onNotificationSaved(NotificationSaved event) {
        try {
            messagingTemplate.convertAndSendToUser(
                    String.valueOf(event.recipientId()), QUEUE, event.notification());
        } catch (MessagingException e) {
            log.warn("Could not push notification {} to user {}",
                    event.notification().id(), event.recipientId(), e);
        }
    }
}
```

### 5.3. Global REST Exception Handling
`setora-backend/src/main/java/com/byteforge/setorabackend/error/GlobalExceptionHandler.java`

```java
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private ResponseEntity<@NonNull ApiErrorResponse> error(
            HttpStatus status, String code, String message, String fieldErrors) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(code, message, fieldErrors));
    }

    @ExceptionHandler(SlotTakenException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleSlotTaken(SlotTakenException ex) {
        return error(HttpStatus.CONFLICT, "SLOT_TAKEN", ex.getMessage(), "");
    }

    @ExceptionHandler(InvalidInputException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleInvalidInput(InvalidInputException ex) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_INPUT", ex.getMessage(), "");
    }
}
```

### 5.4. Angular Application Configuration (SSR, Routing, i18n)
`setora-frontend/src/app/app.config.ts`

```typescript
export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(
      routes,
      withViewTransitions(),
      withInMemoryScrolling({ anchorScrolling: 'enabled' }),
    ),
    provideClientHydration(),
    provideHttpClient(withFetch()),
    provideTransloco({
      config: {
        availableLangs: ['ro', 'en'],
        defaultLang: getInitialLang(),
        reRenderOnLangChange: true,
        prodMode: !isDevMode(),
      },
      loader: TranslocoHttpLoader,
    }),
    provideApi(),
  ],
};
```
