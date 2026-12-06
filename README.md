# DOKit – Document Intelligence Platform

A production-grade, event-driven microservices platform for automated document ingestion, text extraction, readability & keyword analytics, and A4 PDF report generation — built with **Java 21**, **Spring Boot 3.4**, **Spring Cloud Gateway**, **Apache Tika**, **Apache PDFBox**, and **React 18 + TypeScript**.

DOKit lets authenticated users upload **PDF, DOCX, and TXT** files, tracks every document through an auditable processing pipeline, generates formatted PDF intelligence reports, and delivers success/failure notifications.

It is engineered to run seamlessly **both locally without Docker** (H2 databases, local filesystem storage, `@Async` REST event dispatch, and in-memory caching/rate-limiting) **and in Docker/production** (`SPRING_PROFILES_ACTIVE=docker` with PostgreSQL 16, Apache Kafka, Redis 7, and MinIO S3).

---

## ✅ What Has Been Built (Project Scope & Implemented Features)

| Area | Implemented Components & Capabilities |
|------|----------------------------------------|
| **Shared Contracts (`common`)** | Shared `ApiResponse<T>` and `PagedResponse<T>` wrappers, status/file/Kafka/header constants, 4 domain event models (`DocumentUploadedEvent`, `DocumentProcessingStartedEvent`, `DocumentProcessedEvent`, `DocumentFailedEvent`), and global exception handlers |
| **API Gateway (`api-gateway` `:8080`)** | Reactive Spring Cloud Gateway routing to all 5 backend services, CORS configuration, `JwtAuthGatewayFilter` (validating Bearer JWTs & forwarding `X-User-Id`, `X-User-Email`, `X-User-Role`), and `RateLimitGatewayFilter` (fixed-window `120 req/min` limiter backed by Redis or in-memory map) |
| **Authentication (`auth-service` `:8081`)** | User registration & login (`BCrypt` hashing), JWT access + refresh token issuance, `/api/auth/me` profile lookup, and logout token blacklisting (`InMemoryTokenBlacklistService` / `RedisTokenBlacklistService`) |
| **File Ingestion (`file-upload-service` `:8082`)** | Multipart upload validation (`.pdf`, `.docx`, `.txt`, MIME check, `<= 10 MB` limit, filename sanitization), storage in `documents` bucket (`LocalStorageService` with path-traversal protection / `MinioStorageService`), and event publishing |
| **Metadata & Audit (`metadata-service` `:8083`)** | Per-user document CRUD, status/search filtering & pagination, dashboard KPI summary stats, full `DocumentHistory` status audit timeline, `ProcessedEvent` table for event idempotency, and cache eviction |
| **Intelligence Pipeline (`processing-service` `:8084`)** | Multi-format text extraction (PDFBox for PDF, UTF-8 for TXT, Apache Tika `AutoDetectParser` for DOCX), `DocumentStatsService` (pages, words, characters, lines, paragraphs, sentences, reading time, top 8 keywords, 3-sentence extractive summary), `PdfReportService` (A4 PDF report generation), 3x retry loop with backoff, and manual reprocessing (`/retry`) |
| **Notifications (`notification-service` `:8085`)** | Idempotent `SUCCESS` and `FAILURE` notification creation from processing events, unread count badge API, mark-read, mark-all-read, and delete operations |
| **React Dashboard (`dokit-frontend` `:5173`)** | Enterprise light TypeScript + Vite SPA with login/register screen, automatic JWT refresh on `401`, drag-and-drop file upload, 2.5s auto-polling while documents are in flight, KPI summary cards, Document Detail Modal (Analytics & Summary, Extracted Text, Audit History), PDF report download, retry/delete actions, and notification drawer |
| **Automation & Testing** | Dual-mode `application.yml` + `application-docker.yml` profiles, `docker-compose.yml` + `init-databases.sql` + per-service `Dockerfile`, Windows PowerShell scripts (`start-all.ps1`, `stop-all.ps1`, `verify-e2e.ps1`), and JUnit 5 + Mockito tests across all 7 backend modules |

---

## 🏗️ System Architecture

### Visual System Architecture

![DOKit System Architecture](docs/system-architecture.svg)

### ASCII Architecture Overview (Universal Text View)

```text
+-------------------------------------------------------------------------------------------------------+
|                                            1. CLIENT LAYER                                            |
|   React 18 + TypeScript Dashboard (http://localhost:5173)                                             |
|   • Drag & Drop Upload  • Auto JWT Refresh  • 2.5s Live Polling  • Analytics Modal  • Notifications   |
|   • Vite Proxy: /api/**  --->  http://127.0.0.1:8080                                                  |
+-------------------------------------------------------------------------------------------------------+
                                                   |
                                    HTTP + Bearer JWT (/api/**)
                                                   v
+-------------------------------------------------------------------------------------------------------+
|                                       2. EDGE & SECURITY LAYER                                        |
|   API Gateway — Spring Cloud Gateway WebFlux (:8080)                                                  |
|   • Public Bypass: /api/auth/register, /api/auth/login, /api/auth/refresh, /actuator/health           |
|   • JwtAuthGatewayFilter  : validates JWT and injects X-User-Id, X-User-Email, X-User-Role            |
|   • RateLimitGatewayFilter: fixed-window 120 req/min (Redis in Docker | ConcurrentHashMap locally)    |
+-------------------------------------------------------------------------------------------------------+
        |                      |                        |                       |                  |
  /api/auth/**      /api/documents/upload/**    /api/documents/**      /report,/text,/retry   /api/notifications/**
        v                      v                        v                       v                  v
+-------------------------------------------------------------------------------------------------------+
|                                        3. MICROSERVICES LAYER                                         |
|                                                                                                       |
|  +-----------------+   +-----------------+   +-----------------+   +-----------------+   +----------+ |
|  | Auth Service    |   | File Upload     |   | Metadata        |   | Processing      |   | Notif    | |
|  | (:8081)         |   | (:8082)         |   | (:8083)         |   | (:8084)         |   | (:8085)  | |
|  | • Register/Login|   | • PDF/DOCX/TXT  |   | • CRUD & Search |   | • PDFBox & Tika |   | • Alerts | |
|  | • BCrypt & JWT  |   | • <= 10 MB      |   | • Audit History |   | • NLP Stats/Key |   | • Unread | |
|  | • Token         |   | • Store Raw     |   | • Idempotency   |   | • A4 PDF Report |   | • Idem-  | |
|  |   Blacklist     |   | • Emit Uploaded |   | • Cache Evict   |   | • 3x Retry Loop |   |   potent | |
|  +-----------------+   +-----------------+   +-----------------+   +-----------------+   +----------+ |
+-------------------------------------------------------------------------------------------------------+
        |                   |            |          ^     |    |          |        |          ^      |
        |                   |            v          |     |    v          |        |          |      |
        v                   |     +----------------------------------+    |        |          |      |
        |                   |     |          EVENT PIPELINE          |    |        |          |      |
        |                   |     |  Local : Async REST (@Async)     |----+--------+----------+      |
        |                   |     |  Docker: Apache Kafka Topics     |    |        |                 |
        |                   |     |   - document.uploaded            |    |        |                 |
        |                   |     |   - document.processing          |    |        |                 |
        |                   |     |   - document.processed           |    |        |                 |
        |                   |     |   - document.failed              |    |        |                 |
        |                   |     +----------------------------------+    |        |                 |
        v                   v                             v               v        v                 v
+-------------------------------------------------------------------------------------------------------+
|                            4. DATA, OBJECT STORAGE & CACHE LAYER (DUAL-MODE)                          |
|                                                                                                       |
|  +----------------------------------+  +-----------------------------+  +---------------------------+ |
|  | Databases (Per-Service)          |  | Object Storage              |  | Cache & Rate Store        | |
|  | Local : H2 File-Backed           |  | Local : LocalStorageService |  | Local : ConcurrentMap /   | |
|  | Docker: PostgreSQL 16            |  | Docker: MinIO S3 (:9000)    |  |         In-Memory Map     | |
|  |  • auth_db                       |  |  • documents/{user}/{doc}   |  | Docker: Redis 7 (:6379)   | |
|  |  • metadata_db (+ audit trail)   |  |  • reports/.../report.pdf   |  |  • Rate-limit counters    | |
|  |  • notification_db               |  |  • reports/.../extracted.txt|  |  • JWT blacklist & cache  | |
|  +----------------------------------+  +-----------------------------+  +---------------------------+ |
+-------------------------------------------------------------------------------------------------------+
```

### Interactive Mermaid Architecture

```mermaid
flowchart TB
    subgraph CLIENT["Client Layer"]
        UI["React + TypeScript Dashboard (:5173)\nVite /api Proxy"]
    end

    subgraph GATEWAY["Edge Layer"]
        GW["API Gateway (:8080)\nSpring Cloud Gateway\nCORS + JWT Filter + Fixed-Window Rate Limiter"]
    end

    subgraph SERVICES["Microservices Layer"]
        AUTH["Auth Service (:8081)\nRegister, Login, JWT, Blacklist"]
        UPLOAD["File Upload Service (:8082)\nPDF / DOCX / TXT Validation"]
        META["Metadata Service (:8083)\nCRUD, Audit History, Idempotency"]
        PROC["Processing Service (:8084)\nApache Tika, NLP Stats, PDFBox Reports"]
        NOTIF["Notification Service (:8085)\nUser Alerts & Read Tracking"]
    end

    subgraph DATA["Data, Messaging & Storage Layer"]
        AUTH_DB[("auth_db\nPostgreSQL / H2")]
        META_DB[("metadata_db\nPostgreSQL / H2")]
        NOTIF_DB[("notification_db\nPostgreSQL / H2")]
        CACHE["Cache & Rate-Limit Store\nRedis / In-Memory"]
        STORAGE["Object Storage\nMinIO / Local Filesystem"]
        BUS["Event Pipeline\nApache Kafka / Async REST Dispatch"]
    end

    UI -->|HTTP + Bearer JWT| GW

    GW -->|/api/auth/**| AUTH
    GW -->|/api/documents/upload/**| UPLOAD
    GW -->|/api/documents/**| META
    GW -->|/api/documents/*/report,text,retry| PROC
    GW -->|/api/notifications/**| NOTIF

    GW -.->|Rate Limit Counters| CACHE

    AUTH --> AUTH_DB
    AUTH -.->|Token Blacklist| CACHE

    UPLOAD -->|Store Original File| STORAGE
    UPLOAD -->|Publish document.uploaded| BUS

    BUS -->|Consume Uploaded| META
    BUS -->|Consume Uploaded| PROC

    PROC -->|Read File & Store Report PDF| STORAGE
    PROC -->|Publish processing / processed / failed| BUS
    PROC -.->|Fetch Metadata on Retry| META

    META --> META_DB
    META -.->|Metadata & Summary Cache| CACHE

    BUS -->|Consume Processed / Failed| META
    BUS -->|Consume Processed / Failed| NOTIF

    NOTIF --> NOTIF_DB
```

### Microservices Overview

| Service | Port | Database | Responsibilities |
|---------|------|----------|------------------|
| **API Gateway** | `8080` | — | Central routing, JWT validation & header propagation, CORS, fixed-window rate limiting (`120 req/min`) |
| **Auth Service** | `8081` | `auth_db` | User registration, BCrypt auth, JWT access/refresh tokens, logout blacklist |
| **File Upload Service** | `8082` | — | File validation (PDF/DOCX/TXT, `<= 10 MB`), MinIO/local storage, upload event publishing |
| **Metadata Service** | `8083` | `metadata_db` | Document CRUD, search/filtering/pagination, status audit history, idempotency, caching |
| **Processing Service** | `8084` | — | Async text extraction (PDFBox/Tika/UTF-8), NLP stats/keywords/summary, A4 PDF report generation, retries |
| **Notification Service** | `8085` | `notification_db` | Success/failure user notifications, unread counts, idempotent event handling |
| **React Dashboard** | `5173` | — | TypeScript UI for uploads, live status polling, insights, PDF reports, retries & alerts |

### Dual-Mode Infrastructure Design

| Capability | Default Local Mode (No Docker Required) | Docker Mode (`SPRING_PROFILES_ACTIVE=docker`) |
|---|---|---|
| **Database** | H2 file-backed per-service (`~/.dokit/data/*` or `.dokit-runtime/data/*`) | PostgreSQL 16 (`auth_db`, `metadata_db`, `notification_db`) |
| **Object Storage** | `LocalStorageService` (`~/.dokit/storage` or `.dokit-runtime/storage`) | `MinioStorageService` (MinIO S3 `documents` & `reports` buckets) |
| **Event Pipeline** | `LocalAsyncEventPublisher` + `@Async` REST dispatch | Apache Kafka (`document.uploaded`, `document.processing`, `document.processed`, `document.failed`) |
| **Caching & Rate Limit** | `ConcurrentMapCacheManager` + in-memory rate limit/blacklist | Redis 7 (`RedisCacheManager`, `ReactiveStringRedisTemplate`) |

---

## 🔄 Project Workflow (How DOKit Works End-to-End)

### Visual Workflow Diagram

![DOKit End-to-End Workflow](docs/workflow.svg)

### A. Workflow Overview at a Glance

```text
  [1. Sign In / JWT] ──> [2. API Gateway Security] ──> [3. Upload & Store Raw File]
                                                                    |
                                                     (Returns 201 Created immediately)
                                                                    v
  [6. Live UI Polling] <── [5. Metadata & Alerts] <── [4. Async Extraction, NLP & PDF Report]
```

The platform decouples **fast user interactions** (authentication, file upload, querying metadata) from **CPU-intensive document processing** (text parsing, statistical analysis, PDF report rendering) using an event-driven pipeline. As a result, uploads return `201 Created` immediately while extraction runs asynchronously in the background.

---

### B. Detailed Functional Workflows

#### 1. User Onboarding, Authentication & Session Security
- **Registration & Login (`:5173` -> `:8080` -> `:8081`)**:
  1. On `AuthPage`, the user submits either registration (`POST /api/auth/register`) or sign-in (`POST /api/auth/login`).
  2. `auth-service` normalizes the email to lowercase, hashes passwords using **BCrypt**, persists the user in `auth_db`, and returns an **access token** + **refresh token** pair.
  3. The frontend saves both tokens in `localStorage` and attaches `Authorization: Bearer <accessToken>` to every protected request.
- **Automatic Refresh & Logout**:
  - If any protected API call returns `401 Unauthorized`, the frontend client (`dokit-frontend/src/services/api.ts`) automatically triggers a single deduplicated `POST /api/auth/refresh` call and retries the failed request seamlessly.
  - Clicking **Logout** calls `POST /api/auth/logout`, adding the active JWT to `TokenBlacklistService` (`InMemoryTokenBlacklistService` locally or `RedisTokenBlacklistService` in Docker mode) so revoked tokens cannot be reused.

#### 2. Edge Gateway Validation, Header Propagation & Rate Limiting
Every request from the browser goes through Vite's `/api` proxy (or directly to `http://localhost:8080`) into `api-gateway`:
1. **Public Bypass**: `/api/auth/register`, `/api/auth/login`, `/api/auth/refresh`, and `/actuator/health` pass without a Bearer token.
2. **JWT Verification (`JwtAuthGatewayFilter`)**: All other routes require a valid signed JWT. Once validated, the gateway strips any client-supplied identity headers (preventing spoofing) and injects trusted downstream headers:
   - `X-User-Id`
   - `X-User-Email`
   - `X-User-Role`
3. **Rate Limiting (`RateLimitGatewayFilter`)**: Enforces a fixed-window limit of **120 requests per minute** per `X-User-Id` (or IP address) and attaches `X-RateLimit-Limit` and `X-RateLimit-Remaining` response headers. Exceeding the limit returns `429 Too Many Requests`.

#### 3. Document Upload & Storage
1. The user drags and drops a file (or clicks **Upload Document**) on the dashboard, sending `POST /api/documents/upload` as `multipart/form-data`.
2. `FileUploadService` (`:8082`) validates:
   - Non-empty file payload
   - Size `<= 10 MB` (`FileConstants.MAX_FILE_SIZE`)
   - Extension in `{pdf, docx, txt}` and allowed MIME type
   - Filename sanitization (strips directory prefixes and unsafe characters)
3. Generates a UUID `documentId` and stores the raw file in the `documents` bucket at `{userId}/{documentId}/{sanitizedFileName}` (in `.dokit-runtime/storage` / `~/.dokit/storage` locally, or MinIO in Docker).
4. Emits a `DocumentUploadedEvent` and immediately responds `201 Created` with `status: UPLOADED`.

#### 4. Dual-Mode Event Dispatch (`DocumentUploadedEvent`)
The exact same domain event flows through different transports depending on how the project is executed:
- **Local Standalone Mode (`spring.kafka.enabled=false`, default)**:
  1. `LocalAsyncEventPublisher` first sends a synchronous REST POST to `metadata-service` (`/api/documents/internal/events/uploaded`) so the new document record (`UPLOADED`) appears on the dashboard immediately.
  2. It then calls `processing-service` (`/api/processing/internal/events/uploaded`) asynchronously on the `uploadTaskExecutor` thread pool so the upload endpoint returns without waiting for extraction.
- **Docker / Kafka Mode (`spring.kafka.enabled=true`)**:
  - `KafkaDocumentEventPublisher` publishes `DocumentUploadedEvent` to Kafka topic `document.uploaded`. Both `metadata-service` and `processing-service` consume the topic independently via their own consumer groups.

#### 5. Asynchronous Text Extraction, NLP Analytics & PDF Report Generation
Inside `processing-service` (`:8084`), `DocumentProcessingService` executes the intelligence pipeline:
1. **Deduplication & Start Notification**: Checks `processedEventIds` to skip duplicate `eventId` deliveries, then emits `DocumentProcessingStartedEvent` so `metadata-service` updates status to `PROCESSING`.
2. **Fault-Tolerant Retry Loop**: Executes up to **3 attempts** (`dokit.processing.max-retries: 3`) with linear backoff (`500 ms * attempt`).
3. **Format-Aware Text Extraction (`TextExtractionService`)**:
   - `.pdf` -> **Apache PDFBox** (`Loader.loadPDF` + `PDFTextStripper`) with exact PDF page count.
   - `.txt` -> UTF-8 decoding with estimated page count (~300 words/page).
   - `.docx` -> **Apache Tika** (`AutoDetectParser` + `BodyContentHandler`) with estimated page count.
4. **Statistical & NLP Analysis (`DocumentStatsService`)**:
   - Counts words, characters (with and without spaces), lines, paragraphs, sentences, and estimated reading time (`ceil(words / 200.0)` minutes).
   - Computes word frequencies (excluding stopwords and short tokens `< 3` chars) to extract the **top 8 keywords**.
   - Scores sentences by average term frequency (with a `1.25x` lead-sentence boost) and selects the top 3 sentences in original order as an **extractive summary**.
5. **Report Generation & Artifact Storage (`PdfReportService`)**:
   - Renders a formatted multi-section A4 **PDF intelligence report** (overview, extracted statistics, keywords & summary, and extracted text preview up to 2,500 chars).
   - Saves `{userId}/{documentId}/report.pdf` and `{userId}/{documentId}/extracted.txt` into the `reports` storage bucket.
6. **Outcome Event Dispatch**:
   - **Success**: Emits `DocumentProcessedEvent` with all metrics, keywords, summary, and storage keys.
   - **Failure (after 3 attempts)**: Emits `DocumentFailedEvent` with `errorMessage` and `retryCount`.

#### 6. Idempotent Metadata Persistence, Cache Eviction & Notifications
- **`metadata-service` (`:8083`)**:
  - Verifies `eventId` against its `ProcessedEvent` table before applying changes (preventing duplicate history rows on redelivery).
  - Transitions status to `COMPLETED` (persisting metrics, keywords, summary, `reportObjectKey`, `extractedTextKey`) or `FAILED` (persisting `errorMessage` and `retryCount`).
  - Appends a timestamped record to `DocumentHistory` and evicts `documents` and `documentSummary` cache entries.
- **`notification-service` (`:8085`)**:
  - Also deduplicates by `eventId` via `ProcessedEvent` and creates either a `SUCCESS` notification (with page/word/read-time summary) or a `FAILURE` alert (with retry count and error message).

#### 7. Live Dashboard Polling, Inspection, Retry & Deletion
1. **Auto-Polling (`DashboardPage`)**: Whenever any document in the visible list has status `UPLOADED` or `PROCESSING`, the UI polls documents, KPI stats, and notifications every **2.5 seconds** and automatically stops polling once all items settle into `COMPLETED` or `FAILED`.
2. **Inspection (`DocumentModal`)**: Clicking the eye icon opens three tabs:
   - **Analytics & Summary**: Mini metric cards, keyword chips, and extractive summary.
   - **Extracted Text**: Fetches `GET /api/documents/{id}/text` directly from `reports` storage.
   - **Audit History**: Renders the full `DocumentHistory` timeline (`UPLOADED` -> `PROCESSING` -> `COMPLETED`/`FAILED`).
3. **Download Report**: Clicking Download streams `dokit-report-{id}.pdf` from `GET /api/documents/{id}/report`.
4. **Manual Retry / Reprocess**: Clicking Retry (`POST /api/documents/{id}/retry`) fetches the document snapshot from `metadata-service`'s internal endpoint (`/api/documents/internal/{id}`), increments `retryCount`, and re-runs the async pipeline.
5. **Delete**: `DELETE /api/documents/{id}` removes metadata and audit history and evicts user summary caches.

---

### C. Document Status Lifecycle & State Transitions

```text
  [Client Upload] ──> UPLOADED ──(queued)──> PROCESSING ──(success)──> COMPLETED
                                                 |  ^                      |
                                         (3x retries|failed)               |
                                                 v  |                      |
                                               FAILED <---(POST /retry)----+
```

| Transition | Trigger | Recorded By |
|---|---|---|
| `— -> UPLOADED` | Raw file stored & `DocumentUploadedEvent` received | `MetadataService.createDocument` |
| `UPLOADED -> PROCESSING` | `DocumentProcessingService` starts extraction (`DocumentProcessingStartedEvent`) | `MetadataService.markProcessing` |
| `PROCESSING -> COMPLETED` | Text extracted, stats computed, `report.pdf` + `extracted.txt` saved (`DocumentProcessedEvent`) | `MetadataService.updateCompleted` |
| `PROCESSING -> FAILED` | All 3 extraction/report attempts throw an error (`DocumentFailedEvent`) | `MetadataService.updateFailed` |
| `FAILED / COMPLETED -> PROCESSING` | User triggers manual retry (`POST /api/documents/{id}/retry`) | `DocumentProcessingService.retryDocument` |

### D. Document Processing Sequence Diagram (Mermaid)

```mermaid
sequenceDiagram
    actor User
    participant UI as React Dashboard
    participant GW as API Gateway (:8080)
    participant Upload as File Upload (:8082)
    participant Store as MinIO / Local Storage
    participant Bus as Kafka / Async REST
    participant Meta as Metadata (:8083)
    participant Proc as Processing (:8084)
    participant Notif as Notification (:8085)

    User->>UI: Drop PDF / DOCX / TXT file
    UI->>GW: POST /api/documents/upload (Bearer JWT)
    GW->>GW: Validate JWT & Rate Limit -> Inject X-User-Id
    GW->>Upload: Forward multipart upload
    Upload->>Store: Persist raw document
    Upload->>Bus: Emit DocumentUploadedEvent
    Bus->>Meta: Record status = UPLOADED + Audit History
    Upload-->>UI: 201 Created (documentId)

    Bus->>Proc: Trigger async extraction pipeline
    Proc->>Meta: Status -> PROCESSING
    Proc->>Store: Read file -> PDFBox/Tika extract -> PDFBox report.pdf
    Proc->>Store: Save report.pdf & extracted.txt

    alt Processing Succeeds (within max 3 retries)
        Proc->>Bus: Emit DocumentProcessedEvent
        Bus->>Meta: Status -> COMPLETED + Stats, Keywords, Summary
        Bus->>Notif: Create SUCCESS notification (idempotent)
    else Processing Fails (after retries)
        Proc->>Bus: Emit DocumentFailedEvent
        Bus->>Meta: Status -> FAILED + Error & Retry Count
        Bus->>Notif: Create FAILURE notification (idempotent)
    end

    UI->>GW: GET /api/documents/{id}/report
    GW->>Proc: Stream generated PDF intelligence report
```

---

## ▶️ Execution Process (All Ways to Run DOKit)

### Prerequisites
- **Java 21+** (verified on JDK 24)
- **Maven 3.9+**
- **Node.js 18+** & **npm**
- **Docker & Docker Compose** *(only required for Way 3 — Docker mode)*

> **Important:** Always run Maven commands from the repository root (`d:\CLOUD_PROJECT\dokit`) so `common` (`dokit-common`, a shared library without a runnable JAR) is built and resolved across all 6 microservice modules.

---

### Way 1: One-Command Automated Local Startup on Windows (Recommended, No Docker)

Runs the full stack natively on Windows using H2 databases, local filesystem storage, in-memory cache/rate-limiting, and async REST event dispatch.

```powershell
# 1. Navigate to the project root
cd d:\CLOUD_PROJECT\dokit

# 2. Build all backend JARs, install frontend deps (if missing), and launch all 7 processes
.\scripts\start-all.ps1
```

**What `start-all.ps1` automates:**
1. Stops any previously running DOKit processes (`stop-all.ps1`).
2. Runs `mvn package -DskipTests` across the multi-module Maven reactor.
3. Runs `npm install` inside `dokit-frontend` if `node_modules` is missing.
4. Sets `DOKIT_DATA_DIR` and `DOKIT_STORAGE_PATH` to `d:\CLOUD_PROJECT\dokit\.dokit-runtime\data` and `.dokit-runtime\storage`.
5. Launches all 6 Spring Boot JARs (`-Xms128m -Xmx512m`) plus the Vite dev server (`--port 5173`), saving PIDs to `.dokit-runtime\pids.json` and logs to `.dokit-runtime\logs\*.log`.
6. Polls `/actuator/health` (`UP`) on ports `8081, 8083, 8085, 8084, 8082, 8080` (up to 180s) and checks `http://127.0.0.1:5173` (up to 20s).

**Useful follow-up commands:**
```powershell
# Fast restart reusing already-built JARs (only use after running without -SkipBuild at least once)
.\scripts\start-all.ps1 -SkipBuild

# Run the live end-to-end smoke test (register, upload, poll, verify stats/text/PDF/notifications, retry, delete)
.\scripts\verify-e2e.ps1

# Stop all DOKit processes and free ports 8080–8085 and 5173
.\scripts\stop-all.ps1
```

Open **http://localhost:5173** in your browser.

---

### Way 2: Manual Service-by-Service Execution (Cross-Platform, No Docker)

Use this method on Linux/macOS or when you want separate terminal windows/logs for each service.

#### Option 2A — Run Built JARs
```bash
# 1. Build all modules from the root pom.xml
cd dokit
mvn clean package -DskipTests

# 2. Start downstream services first, then API Gateway (each in its own terminal)
java -jar auth-service/target/auth-service-1.0.0.jar
java -jar metadata-service/target/metadata-service-1.0.0.jar
java -jar notification-service/target/notification-service-1.0.0.jar
java -jar processing-service/target/processing-service-1.0.0.jar
java -jar file-upload-service/target/file-upload-service-1.0.0.jar
java -jar api-gateway/target/api-gateway-1.0.0.jar

# 3. Start the React frontend
cd dokit-frontend
npm install
npm run dev
```

#### Option 2B — Run Directly via Maven During Backend Development
```bash
# Install the parent POM and shared dokit-common library into your local ~/.m2 repo first
mvn clean install -DskipTests

# Then run any microservice individually (e.g., auth-service)
mvn -pl auth-service spring-boot:run
```

> **Local Storage & Data Paths (Manual Mode):** When `DOKIT_DATA_DIR` and `DOKIT_STORAGE_PATH` are unset, services default to `~/.dokit/data/*` for H2 database files and `~/.dokit/storage` for uploaded files and generated reports. You can override `JWT_SECRET` (must be at least 256 bits) or `DOKIT_DATA_DIR` / `DOKIT_STORAGE_PATH` via environment variables.

---

### Way 3: Full-Stack Docker Compose Execution (`docker` Profile)

Runs the production-style distributed stack with **PostgreSQL 16**, **Redis 7**, **Zookeeper + Apache Kafka**, and **MinIO S3** (`SPRING_PROFILES_ACTIVE=docker`).

```bash
# 1. Build all microservice JARs first (Dockerfiles copy target/*.jar)
cd dokit
mvn clean package -DskipTests

# 2. Build images and start all infrastructure + 6 microservice containers
docker-compose up -d --build

# 3. Check container status / logs
docker-compose ps
docker-compose logs -f api-gateway processing-service

# 4. Start the React frontend locally (proxies /api -> http://127.0.0.1:8080)
cd dokit-frontend
npm install
npm run dev
```

**Containerized Services & Console Ports:**
- **API Gateway**: `http://localhost:8080`
- **Microservices**: `:8081` (Auth), `:8082` (Upload), `:8083` (Metadata), `:8084` (Processing), `:8085` (Notification)
- **PostgreSQL 16**: `localhost:5432` (user `dokit` / password `dokit_secret`; initializes `auth_db`, `metadata_db`, `notification_db` via [init-databases.sql](init-databases.sql))
- **Kafka / Zookeeper**: `localhost:9092` / `localhost:2181`
- **Redis 7**: `localhost:6379`
- **MinIO S3 API / Console**: `http://localhost:9000` / `http://localhost:9001` (credentials: `dokit_minio` / `dokit_minio_secret`)

**Stopping / Resetting Docker Stack:**
```bash
# Stop containers (preserves Postgres, Redis, and MinIO volumes)
docker-compose down

# Stop containers AND delete persisted volumes
docker-compose down -v
```

---

### Way 4: Hybrid Development & Health Inspection

- **Frontend-Only Iteration**: Keep the backend running via `.\scripts\start-all.ps1` or `docker-compose up -d`, and run `npm run dev` inside `dokit-frontend` with hot reload. Vite proxies `/api` to `http://127.0.0.1:8080` by default; override if needed using `VITE_API_TARGET` (proxy target in [vite.config.ts](dokit-frontend/vite.config.ts)) or `VITE_API_BASE_URL` (direct API origin in [api.ts](dokit-frontend/src/services/api.ts)).
- **Service Health & Diagnostics**:
  - Gateway health & active routes: `http://localhost:8080/actuator/health` and `http://localhost:8080/actuator/gateway/routes`
  - Service health endpoints: `http://localhost:8081/actuator/health` through `http://localhost:8085/actuator/health`
  - H2 Web Consoles *(Local mode only)*: `http://localhost:8081/h2-console`, `http://localhost:8083/h2-console`, `http://localhost:8085/h2-console`

---

## 📡 API Documentation (via API Gateway `:8080`)

### Authentication (`/api/auth/**`)
| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| `POST` | `/api/auth/register` | Public | Register a new user and return JWT pair |
| `POST` | `/api/auth/login` | Public | Authenticate user and return JWT pair |
| `POST` | `/api/auth/refresh` | Public | Issue fresh tokens using refresh token |
| `POST` | `/api/auth/logout` | Bearer JWT | Revoke/blacklist current access token |
| `GET` | `/api/auth/me` | Bearer JWT | Get authenticated user profile |

### Documents & Upload (`/api/documents/**`)
| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| `POST` | `/api/documents/upload` | Bearer JWT | Upload PDF, DOCX, or TXT (multipart `file`, max 10 MB) |
| `GET` | `/api/documents` | Bearer JWT | List documents (`?status=`, `?search=`, `?page=0&size=20`) |
| `GET` | `/api/documents/summary` | Bearer JWT | Dashboard KPI summary counts |
| `GET` | `/api/documents/{id}` | Bearer JWT | Get document metadata, statistics, keywords & summary |
| `GET` | `/api/documents/{id}/status` | Bearer JWT | Get current processing status |
| `GET` | `/api/documents/{id}/history` | Bearer JWT | Get full status transition audit timeline |
| `GET` | `/api/documents/{id}/text` | Bearer JWT | Retrieve extracted document text |
| `GET` | `/api/documents/{id}/report` | Bearer JWT | Download generated A4 PDF intelligence report |
| `POST` | `/api/documents/{id}/retry` | Bearer JWT | Retry / reprocess document |
| `DELETE` | `/api/documents/{id}` | Bearer JWT | Delete document metadata and history |

### Notifications (`/api/notifications/**`)
| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| `GET` | `/api/notifications` | Bearer JWT | List user notifications |
| `GET` | `/api/notifications/unread` | Bearer JWT | List unread notifications |
| `GET` | `/api/notifications/unread/count` | Bearer JWT | Get unread count |
| `PUT` | `/api/notifications/{id}/read` | Bearer JWT | Mark notification as read |
| `PUT` | `/api/notifications/read-all` | Bearer JWT | Mark all notifications as read |
| `DELETE` | `/api/notifications/{id}` | Bearer JWT | Delete notification |

---

## 🧪 Testing & Verification

```bash
# Run all JUnit 5 & Mockito unit tests across all 7 Java modules
cd d:\CLOUD_PROJECT\dokit
mvn clean test

# Type-check and build the React + TypeScript production bundle
cd d:\CLOUD_PROJECT\dokit\dokit-frontend
npm run build
```

When the stack is running locally, run the automated live API + UI smoke test:
```powershell
cd d:\CLOUD_PROJECT\dokit
.\scripts\verify-e2e.ps1
```

---

## 📂 Project Structure

```text
dokit/
├── pom.xml                       # Multi-module parent POM
├── docker-compose.yml            # Full Docker stack (Postgres, Redis, Kafka, MinIO)
├── init-databases.sql            # PostgreSQL database-per-service init
├── docs/
│   ├── system-architecture.svg   # Visual system architecture diagram
│   └── workflow.svg              # Visual end-to-end workflow diagram
├── scripts/
│   ├── start-all.ps1             # One-click No-Docker local launcher
│   ├── stop-all.ps1              # Stop all local services
│   └── verify-e2e.ps1            # Live end-to-end API smoke test
├── common/                       # Shared DTOs, Kafka events, exceptions, constants
├── api-gateway/                  # Spring Cloud Gateway (:8080)
├── auth-service/                 # Authentication & JWT (:8081)
├── file-upload-service/          # Upload & Object Storage (:8082)
├── metadata-service/             # Metadata, Caching & Audit History (:8083)
├── processing-service/           # Text Extraction & PDF Reports (:8084)
├── notification-service/         # User Notifications (:8085)
└── dokit-frontend/               # React + TypeScript Dashboard (:5173)
```
