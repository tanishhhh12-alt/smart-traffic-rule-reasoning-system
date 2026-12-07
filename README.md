# STRRS — Smart Traffic Rule Reasoning System

An **explainable, rule-grounded traffic-law reasoning platform** built as a third-year B.Tech project. Ask a traffic scenario in plain English and receive a verdict backed by verified statutory sections, a step-by-step reasoning trace, a confidence score and penalty amounts read from the database — never invented by an AI.

The reasoning engine is **symbolic first**: retrieval, fact extraction, precondition/exception evaluation and citation verification are deterministic. An optional OpenAI/Gemini provider may improve the explanation, but it is strictly constrained to the retrieved rules. If no provider is configured, the system still answers fully offline.

> **Educational project.** STRRS is not legal advice, an official challan decision or a court ruling. Always verify the latest gazette notification and any state-specific amendment.

---

## Table of contents

1. [What the system does](#what-the-system-does)
2. [Architecture](#architecture)
3. [Technology stack](#technology-stack)
4. [Project structure](#project-structure)
5. [Prerequisites](#prerequisites)
6. [Quick start — VS Code](#quick-start--vs-code)
7. [Running with MySQL](#running-with-mysql)
8. [Running with Docker](#running-with-docker)
9. [Demo accounts](#demo-accounts)
10. [Frontend pages](#frontend-pages)
11. [API reference](#api-reference)
12. [How the reasoning engine works](#how-the-reasoning-engine-works)
13. [Confidence score](#confidence-score)
14. [Seed data](#seed-data)
15. [Tests](#tests)
16. [Configuration](#configuration)
17. [Troubleshooting](#troubleshooting)
18. [Security notes](#security-notes)
19. [Documentation](#documentation)

---

## What the system does

| Capability | Behaviour |
|---|---|
| **Scenario reasoning** | Converts free text into symbolic facts (vehicle, signal, location, emergency, action) and evaluates only matching rules. |
| **Explainability** | Returns fact → rule → condition → inference steps so the user can audit the answer. |
| **Grounded citations** | Every cited section must exist in the retrieved rule set. Unknown citations are rejected and reduce confidence. |
| **Database penalties** | Fine amounts, repeat fines, imprisonment and licence action come from the `penalties` table. |
| **Exception handling** | Police direction, signal failure, ambulance nearby and necessity are treated as *conditional* — an ambulance is never automatic permission to run a red light. |
| **Out-of-scope guard** | Non-traffic questions return `UNCERTAIN` without calling an LLM or inventing a rule. |
| **History** | Every query stores the full JSON response snapshot, verdict, confidence and latency. |
| **Feedback loop** | Ratings, comments, reports and low-confidence queries surface in the admin dashboard. |
| **Sign recognition** | Lightweight colour/filename heuristic by default (no GPU); optional vision provider. |
| **Admin analytics** | Usage counts, verdict distribution, top categories, low-confidence queries, user management and audit log. |

---

## Architecture

```
┌────────────────────────────────────────────────────────────────────┐
│ React 18 + TypeScript + Vite + Tailwind (SPA)                      │
│ Landing · Dashboard · Ask · Result · Rules · Violations · Signs    │
│ History · Profile · Settings · Admin                               │
└───────────────────────────────┬────────────────────────────────────┘
                                │ HTTPS / JSON + JWT access token
                                │ HttpOnly refresh cookie
┌───────────────────────────────▼────────────────────────────────────┐
│ Spring Boot 3.4 (Java 17)                                          │
│                                                                    │
│  Security: JWT filter · BCrypt · rate limiting · CORS              │
│                                                                    │
│  ReasoningService                                                  │
│    1. Validate + normalise scenario                                │
│    2. Out-of-scope detection                                       │
│    3. KeywordExtractor  → ScenarioFacts                            │
│    4. RuleRetriever     → FULLTEXT / JPQL fallback                 │
│    5. SymbolicReasoner  → facts → rule → exception → verdict       │
│    6. LLM (optional)    → explanation restricted to retrieved rules│
│    7. CitationVerifier  → reject unknown sections                  │
│    8. ConfidenceScorer  → weighted score + band                    │
│    9. PenaltyService    → fines from DB                            │
│   10. Persist snapshot + query_rule_map                            │
└───────────────────────────────┬────────────────────────────────────┘
                                │ JPA / Flyway
┌───────────────────────────────▼────────────────────────────────────┐
│ MySQL 8 (production / Docker)   or   H2 in-memory (dev profile)    │
│ roles · users · traffic_rules · violations · penalties             │
│ traffic_signs · ai_query_history · query_rule_map · feedback       │
│ reports · admin_audit_log                                          │
└────────────────────────────────────────────────────────────────────┘
```

---

## Technology stack

**Backend**

- Java 17, Spring Boot 3.4.5 (Web, Security, Data JPA, Validation, Actuator)
- MySQL 8 + Flyway migrations; H2 in-memory `dev` profile
- JWT access tokens (jjwt 0.12.6) + HttpOnly refresh cookie
- BCrypt password hashing (cost 10)
- In-memory fixed-window rate limiting
- springdoc OpenAPI / Swagger UI
- No Lombok — plain Java entities and records

**Frontend**

- React 18, TypeScript, Vite 5, Tailwind CSS 3
- React Router 6, TanStack Query 5, Axios (JWT + refresh interceptor)
- React Hook Form + Zod
- Lucide icons
- Light / dark / system theme, responsive sidebar + mobile bottom nav

**Design tokens**

| Token | Hex |
|---|---|
| Primary | `#2563EB` |
| Secondary | `#0F172A` |
| Accent | `#F59E0B` |
| Success | `#16A34A` |
| Danger | `#DC2626` |
| Light background | `#F8FAFC` |
| Dark background | `#020617` |

Fonts: **Inter** (UI) and **JetBrains Mono** (sections, amounts, technical labels).

---

## Project structure

```
symbolic AI/
├── backend/
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/strrs/
│       │   ├── ai/           # extractor, retriever, symbolic reasoner, LLM clients
│       │   ├── config/       # security, filter registration
│       │   ├── controller/   # REST controllers
│       │   ├── dto/          # request/response records
│       │   ├── entity/       # JPA entities and enums
│       │   ├── exception/    # typed exceptions + global handler
│       │   ├── repository/   # Spring Data repositories
│       │   ├── security/     # JWT, rate limiting, error writer
│       │   └── service/      # business services + ReasoningService
│       ├── main/resources/
│       │   ├── application.yml
│       │   ├── application-dev.yml
│       │   └── db/migration/ # V1 schema, V2 seed
│       └── test/java/com/strrs/
│           ├── ai/AiEngineTest.java
│           └── api/ApiIntegrationTest.java
├── frontend/
│   ├── Dockerfile
│   ├── nginx.conf
│   ├── package.json
│   └── src/
│       ├── components/       # Layout, UI kit, ProtectedRoute
│       ├── context/          # Auth, Theme, Toast
│       ├── lib/              # API client, types, formatting
│       └── pages/            # 12 application pages
├── scripts/                  # run-backend.ps1, run-frontend.ps1
├── .vscode/                  # tasks.json, launch.json, extensions.json
├── start-strrs.ps1           # one-click dev launcher
├── stop-strrs.ps1            # stops ports 8080 and 5173
├── Start STRRS.bat           # double-click launcher
├── Stop STRRS.bat            # double-click stop
├── docker-compose.yml
├── .env.example
└── README.md
```

---

## Prerequisites

| Tool | Minimum | Notes |
|---|---|---|
| JDK | 17 | Java 21/24 also compile with `release 17` |
| Maven | 3.9+ | Must be on `PATH` (`mvn -v`) |
| Node.js | 18+ | `npm` is required |
| MySQL | 8.0 | Optional for the H2 demo profile |
| Docker Desktop | recent | Optional; needed only for the container route |
| VS Code | recent | Recommended extensions below |

**Recommended VS Code extensions**

- Extension Pack for Java (`vscjava.vscode-java-pack`)
- Spring Boot Extension Pack (`vmware.vscode-spring-boot`)
- ESLint (`dbaeumer.vscode-eslint`)
- Tailwind CSS IntelliSense (`bradlc.vscode-tailwindcss`)
- Docker (`ms-azuretools.vscode-docker`)

On Windows, if PowerShell blocks npm scripts, use `npm.cmd` instead of `npm`.

---

## Quick start — VS Code

This route uses the **H2 `dev` profile**, so you do **not** need MySQL, Docker or a GPU. It is the fastest way to see the complete system on an 8 GB machine.

### One-click start (recommended)

From the project root:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\start-strrs.ps1
```

The script opens two console windows (backend and frontend), waits until both respond, then opens **http://localhost:5173** in your browser. The first backend start takes 20–60 seconds while Maven compiles and the H2 database is seeded. Keep both console windows open while you use the app — closing them stops that server.

To stop both servers:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\stop-strrs.ps1
```

Or open the project folder in File Explorer and double-click **`Start STRRS.bat`** / **`Stop STRRS.bat`** — no terminal typing required.

You can also use VS Code: **Terminal → Run Task → `STRRS: start both`**. The tasks are defined in `.vscode/tasks.json`.

> **Open `http://localhost:5173`, not `http://localhost:8080`.** Port 8080 serves the REST API and Swagger UI; the application itself is the Vite dev server on 5173. If 5173 refuses the connection, the frontend window is still starting or reported an error — check that console window.

The numbered steps below do exactly the same thing manually.

### 1. Open the project

```powershell
cd "path\to\strrs"
code .
```

### 2. Start the backend (terminal 1)

```powershell
cd backend

# If Maven is on PATH:
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"

# Otherwise:
mvn `
  spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Wait for `Started StrrsApplication`. The API is on **http://localhost:8080**.

Check it:

```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
```

Expected: `status = UP`.

The `dev` profile:

- Creates the schema with Hibernate `create-drop`.
- Loads `V2__seed_data.sql` (22 rules, 25 violations, 29 penalties, 15 signs, 3 users).
- Disables Flyway and rate limiting.
- Enables the H2 console at **http://localhost:8080/h2-console**
  (JDBC URL `jdbc:h2:mem:strrs`, user `sa`, empty password).

### 3. Start the frontend (terminal 2)

```powershell
cd frontend
npm.cmd install
npm.cmd run dev
```

Open **http://localhost:5173**. Vite proxies `/api` to `http://localhost:8080`.

### 4. Sign in

Use a demo account from the next section, or register a new user.

### 5. Build verification

```powershell
# Backend tests
cd backend
mvn test

# Frontend production build
cd frontend
npm.cmd run build
```

Both commands must finish with **exit code 0** and zero TypeScript/compilation errors.

---

## Running with MySQL

The default Spring profile targets MySQL 8 and uses Flyway for schema and seed data.

### 1. Create the database and user

Connect as an administrator:

```sql
CREATE DATABASE strrs_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

CREATE USER 'strrs'@'localhost' IDENTIFIED BY 'strrs_dev_password';
GRANT ALL PRIVILEGES ON strrs_db.* TO 'strrs'@'localhost';
FLUSH PRIVILEGES;
```

> **Windows without admin rights?** Install MySQL as a portable ZIP archive and run `mysqld --console`, or use Docker. If neither is possible, use the H2 `dev` profile above — the application code is identical.

### 2. Configure environment variables

Copy `.env.example` to `.env` and adjust:

```ini
DB_HOST=localhost
DB_PORT=3306
DB_NAME=strrs_db
DB_USER=strrs
DB_PASSWORD=strrs_dev_password

JWT_SECRET=replace-with-a-long-random-secret-at-least-32-chars
```

Spring Boot does not read `.env` automatically. Either export the variables in your shell, or set them in the VS Code launch configuration. Example for PowerShell:

```powershell
$env:DB_USER="strrs"
$env:DB_PASSWORD="strrs_dev_password"
$env:JWT_SECRET="replace-with-a-long-random-secret-at-least-32-chars"
```

### 3. Start the backend

```powershell
cd backend
mvn spring-boot:run
```

Flyway applies `V1__init_schema.sql` and `V2__seed_data.sql` on first start. The demo users are created by the seed script, so no separate seeding step is needed.

### 4. Reset the database

Flyway refuses to re-run applied migrations. To start fresh:

```sql
DROP DATABASE strrs_db;
CREATE DATABASE strrs_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

Then restart the backend.

---

## Running with Docker

Docker packages MySQL, the API and the built frontend together.

```powershell
cd "path\to\strrs"

copy .env.example .env
# edit .env — at minimum change JWT_SECRET and the database passwords

docker compose up --build
```

| Service | URL |
|---|---|
| Frontend | http://localhost:3000 |
| Backend API | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| MySQL (host port 3307) | `localhost:3307` |

The nginx container proxies `/api` to the backend, so the browser uses a single origin. The MySQL data volume is named `mysql_data`.

Useful commands:

```powershell
docker compose logs -f backend
docker compose down
docker compose down -v      # also delete the database volume
```

Default compose ports can be changed with `FRONTEND_PORT`, `BACKEND_PORT` and `MYSQL_HOST_PORT`.

---

## Demo accounts

| Role | Email | Password |
|---|---|---|
| Administrator | `admin@strrs.local` | `Admin@123` |
| Standard user | `user@strrs.local` | `User@123` |

The administrator can open **/admin**, manage users and review reports, feedback and audit logs. Standard users see their own history only.

> Change these credentials before any public deployment. Seed values are configurable through `SEED_ADMIN_EMAIL`, `SEED_ADMIN_PASSWORD`, `SEED_USER_EMAIL` and `SEED_USER_PASSWORD`.

---

## Frontend pages

| Route | Page | Purpose |
|---|---|---|
| `/` | Landing | Product overview, how it works, demo credentials |
| `/login` | Login | Email/password sign-in, demo account shortcuts |
| `/register` | Register | Account creation with validation |
| `/dashboard` | Dashboard | Recent queries, confidence, quick actions, rule stats |
| `/ask` | Ask | Scenario composer with examples |
| `/reasoning/:id` | Reasoning result | Verdict, trace, rules, penalties, confidence, feedback, report |
| `/rules` | Search rules | Full-text search, category filters, rule detail |
| `/violations` | Violation checker | Offence list, vehicle class, first/repeat penalty |
| `/signs` | Traffic signs | Sign catalogue + image recognition |
| `/history` | History | Paginated history, verdict filter, delete/clear |
| `/profile` | Profile | Personal details, password change, security status |
| `/settings` | Settings | Theme, language, local notifications, system info |
| `/admin` | Admin dashboard | Analytics, users, reports, feedback, audit log |

The layout is responsive: sidebar on desktop, slide-over drawer and bottom navigation on mobile. Theme preference is persisted in `localStorage` and supports `light`, `dark` and `system`.

---

## API reference

All endpoints are prefixed with `/api`. Protected endpoints require `Authorization: Bearer <accessToken>`.

### Authentication

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/auth/register` | Public | Create an account |
| POST | `/auth/login` | Public | Sign in; returns access token + sets refresh cookie |
| POST | `/auth/refresh` | Cookie/body | Rotate the access token |
| POST | `/auth/logout` | Public | Clear the refresh cookie |

### Rules, violations, penalties and signs

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/rules?q=&category=&page=&size=` | Public | Search active rules |
| GET | `/rules/{id}` | Public | Rule detail |
| GET | `/rules/categories` | Public | Category list |
| POST/PUT/DELETE | `/rules/**` | Admin | Rule CRUD (DELETE soft-deactivates) |
| GET | `/violations?q=` | Public | Violation list |
| GET | `/violations/{id}` | Public | Violation with penalties |
| GET | `/violations/check?violationId=&vehicleType=&offence=` | Public | Exact fine lookup |
| POST/PUT/DELETE | `/violations/**` | Admin | Violation CRUD |
| GET | `/penalties?violationId=` | Public | Penalty rows |
| POST/PUT/DELETE | `/penalties/**` | Admin | Penalty CRUD |
| GET | `/signs`, `/signs/{id}` | Public | Sign catalogue |
| POST | `/signs/recognize` | User | Multipart image recognition |
| POST/PUT/DELETE | `/signs/**` | Admin | Sign CRUD |

### Reasoning and history

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/ai/ask` | User | Reason about a scenario (`{"scenario": "..."}`, 10–1000 chars) |
| GET | `/history?page=&size=` | User | Paginated query history |
| GET | `/history/{id}` | User | Full stored reasoning result |
| DELETE | `/history/{id}` | User | Delete one query |
| DELETE | `/history` | User | Clear all history |

### Feedback, reports and profile

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/feedback` | User | Rate a result (`queryId`, `rating`, `isHelpful`, `comment`) |
| POST | `/reports` | User | Report a wrong rule, outdated penalty or bug |
| GET | `/profile` | User | Read profile |
| PUT | `/profile` | User | Update name, email, language |
| PUT | `/profile/password` | User | Change password |

### Administration

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/admin/analytics` | Admin | Counts, trends, verdicts, categories, low-confidence queries |
| GET | `/admin/users?q=&page=&size=` | Admin | User accounts with query counts |
| PUT | `/admin/users/{id}/status` | Admin | Activate/deactivate a user |
| GET | `/admin/reports?status=&page=&size=` | Admin | Reports queue |
| PUT | `/admin/reports/{id}` | Admin | Set status and response |
| GET | `/admin/feedback?page=&size=` | Admin | Feedback feed |
| GET | `/admin/audit-logs?page=&size=` | Admin | Audit trail |

Interactive documentation: **http://localhost:8080/swagger-ui.html** (when the backend is running).

### Example: ask a scenario

```powershell
$login = Invoke-RestMethod -Uri http://localhost:8080/api/auth/login `
  -Method Post -ContentType 'application/json' `
  -Body (@{ email = 'user@strrs.local'; password = 'User@123' } | ConvertTo-Json)

$headers = @{ Authorization = "Bearer $($login.accessToken)" }

$body = @{
  scenario = 'I crossed a red signal on a two-wheeler because an ambulance was behind me.'
} | ConvertTo-Json

Invoke-RestMethod -Uri http://localhost:8080/api/ai/ask `
  -Method Post -ContentType 'application/json' -Headers $headers -Body $body
```

Typical result: `CONDITIONAL`, high confidence, section 119 and section 194E retrieved, red-light penalty shown from the database with an explanation that an ambulance does not automatically authorise entering the junction.

---

## How the reasoning engine works

1. **Validation and normalisation** — trim, collapse whitespace, enforce 10–1000 characters.
2. **Out-of-scope detection** — if no traffic vocabulary or action is present, return `UNCERTAIN` immediately. No LLM call, no invented rule.
3. **Fact extraction** (`KeywordExtractor`) — deterministic patterns produce:
   - `vehicleType`: `TWO_WHEELER`, `LMV`, `HMV`, `AMBULANCE`, `UNKNOWN`
   - `signalState`: `RED`, `YELLOW`, `GREEN`, `MALFUNCTION`, `NONE`
   - `emergencyContext`: `POLICE_DIRECTION`, `AMBULANCE_NEARBY`, `NONE`
   - `locationType`, `actions`, `keywords`, `ambiguity`, `primaryCategory`
   - `complianceIndicated`, `necessityClaim`, `outOfScope`
4. **Rule retrieval** (`RuleRetriever`) — MySQL `FULLTEXT` search where available, with a JPQL `LIKE` fallback; category and action bonuses produce a relevance score.
5. **Symbolic evaluation** (`SymbolicReasoner`) — selects applicable rules, checks recognised exceptions, and combines per-action verdicts:
   - `LEGAL` — conduct complies, or a police direction authorised it.
   - `ILLEGAL` — prohibited act with no recognised exception.
   - `CONDITIONAL` — ambulance, signal failure or necessity may excuse the act, but only an authority/court can decide.
   - `UNCERTAIN` — facts are insufficient.
6. **Optional LLM explanation** (`LlmClientRouter`) — OpenAI or Gemini receives only the retrieved rules and must return strict JSON (`facts`, `applicable_sections`, `reasoning_steps`, `exceptions`, `verdict`, `correct_action`, `safety_recommendations`, `self_assessed_ambiguity`). Any failure falls back to the symbolic answer.
7. **Citation verification** (`CitationVerifier`) — every cited section must appear in the retrieved set; unknown sections are removed and logged in the response.
8. **Confidence scoring** (`ConfidenceScorer`) — weighted formula described below.
9. **Penalty attachment** (`PenaltyService`) — fines and licence actions are loaded from the database for the primary violation and vehicle class.
10. **Persistence** — the full JSON snapshot is stored in `ai_query_history`, and each retrieved rule is linked through `query_rule_map`.

### LLM configuration

No key is required. To enable an explanation provider:

```ini
AI_PROVIDER=openai          # or gemini
AI_API_KEY=sk-...
AI_MODEL=gpt-4o-mini
AI_BASE_URL=https://api.openai.com/v1
```

`AI_BASE_URL` also works with OpenAI-compatible gateways (Groq, OpenRouter, local Ollama). If the call times out or returns invalid JSON, `fallbackNotice` explains that the symbolic answer was used.

---

## Confidence score

```
confidence = round(100 × (0.35·R + 0.30·C + 0.20·V + 0.15·A), 1)
```

| Signal | Weight | Meaning |
|---|---|---|
| `R` retrieval strength | 35% | Relevance of the best retrieved rules to the facts |
| `C` citation validity | 30% | Share of cited sections that exist in the retrieved set |
| `V` verdict consistency | 20% | Agreement between symbolic and final verdict |
| `A` clarity factor | 15% | `1 − ambiguity` (LOW = 1.0, MEDIUM = 0.6, HIGH = 0.25) |

| Band | Range |
|---|---|
| High | ≥ 80 |
| Medium | 60 – 79.9 |
| Low | < 60 |

The result page shows the formula, each component and the extracted ambiguity so the score is auditable rather than a black box.

---

## Seed data

`V2__seed_data.sql` is shared by MySQL and the H2 demo profile.

| Table | Rows | Notes |
|---|---|---|
| `roles` | 2 | `ADMIN`, `USER` |
| `users` | 3 | Admin, demo user, second demo user |
| `traffic_rules` | 22 | Motor Vehicles Act 1988 + Rules of the Road Regulations 2017 |
| `violations` | 25 | Linked to rules by section |
| `penalties` | 29 | Vehicle-class-specific first/repeat fines |
| `traffic_signs` | 15 | Mandatory, cautionary and informatory |

Rule categories: `SIGNAL`, `SPEED`, `PARKING`, `LICENCE`, `SAFETY`, `EMERGENCY`.

Penalty amounts follow the 2019 Motor Vehicles (Amendment) Act baseline for education. State notifications may differ.

---

## Tests

### Backend

```powershell
cd backend
mvn test
```

| Test class | Coverage |
|---|---|
| `AiEngineTest` | Fact extraction, out-of-scope guard, helmet verdict, ambulance/police exceptions, citation rejection, confidence bands |
| `ApiIntegrationTest` | Login, bad credentials, protected endpoints, public catalogues, helmet reasoning with DB fine, out-of-scope answer, short-input 400, vehicle-specific penalty, admin role enforcement, admin report review and readable audit log, history deletion with attached feedback |

Expected: **18 tests, 0 failures, 0 errors**.

### Frontend

```powershell
cd frontend
npm.cmd run build
```

Runs `tsc -b` (strict TypeScript) followed by the Vite production build. Expected: zero errors and a `dist/` bundle.

### Manual smoke test

1. Sign in as `user@strrs.local`.
2. Ask: *“I rode a motorcycle without a helmet to the market.”* → `ILLEGAL`, helmet penalty ₹1,000.
3. Ask: *“I crossed a red light on a bike because an ambulance was behind me.”* → `CONDITIONAL`, not `LEGAL`.
4. Ask: *“What is the capital of France?”* → `UNCERTAIN`, out of scope, no rules.
5. Open **Violations**, choose *Riding without a helmet* + *Two-wheeler* → ₹1,000.
6. Open **Signs**, upload a PNG/JPEG → heuristic match.
7. Sign in as admin and open **/admin** → analytics, users, reports, feedback, audit.

---

## Configuration

Key variables (see `.env.example`):

| Variable | Default | Purpose |
|---|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME` | `localhost`, `3306`, `strrs_db` | MySQL connection |
| `DB_USER`, `DB_PASSWORD` | `root`, `root` | MySQL credentials |
| `JWT_SECRET` | dev secret | HMAC key; **change in production** |
| `JWT_ACCESS_MINUTES` | `30` | Access-token lifetime |
| `JWT_REFRESH_DAYS` | `7` | Refresh-cookie lifetime |
| `AI_PROVIDER` | `openai` | `openai` or `gemini` |
| `AI_API_KEY` | empty | Empty = symbolic-only mode |
| `AI_MODEL` | `gpt-4o-mini` | Provider model name |
| `AI_BASE_URL` | OpenAI v1 | Compatible gateway URL |
| `SIGN_VISION_ENABLED` | `false` | Enable optional vision provider |
| `RATE_LIMIT_ENABLED` | `true` | Auth 10/min, AI 10/min + 100/day |
| `CORS_ORIGINS` | localhost dev origins | Comma-separated allowed origins |
| `SERVER_PORT` | `8080` | Backend port |

The `dev` profile (`application-dev.yml`) overrides the datasource with H2, disables Flyway and rate limiting, and seeds through Spring SQL init.

---

## Troubleshooting

| Symptom | Cause / fix |
|---|---|
| `http://localhost:8080` shows JSON or a 404 | That port is the API, not the app. Open **http://localhost:5173**. |
| `http://localhost:5173` refuses the connection | The dev servers are not running. Run `.\start-strrs.ps1` and wait up to 60 seconds, or check the two console windows for errors. |
| Port 5173 is already in use | A stale Vite process is running. Run `.\stop-strrs.ps1`, then start again. Vite is configured with `strictPort` so it will not silently move to another port. |
| `.\start-strrs.ps1` cannot be loaded | PowerShell execution policy. Run `powershell -NoProfile -ExecutionPolicy Bypass -File .\start-strrs.ps1`. |
| `mvn` is not recognised | Use the bundled Maven: `tools\apache-maven-3.9.9\bin\mvn.cmd`, or add Maven to `PATH`. |
| Frontend changes do not hot-reload | The project is inside OneDrive. Vite is configured to poll the file system; if it still stalls, pause OneDrive sync or run `npm.cmd run dev` again. |
| `npm.ps1 cannot be loaded` | PowerShell execution policy. Use `npm.cmd` (works without changing policy). |
| Port 8080 already in use | Run `.\stop-strrs.ps1`, or `Get-NetTCPConnection -LocalPort 8080` and stop the owning process, or set `SERVER_PORT`. |
| MySQL `Access denied` | Check `DB_USER`/`DB_PASSWORD`; grant privileges on `strrs_db.*`. MySQL must be running. |
| MySQL service will not start | It requires administrator rights. Use the H2 `dev` profile or Docker instead. |
| Flyway migration checksum error | The database was modified manually. Drop and recreate `strrs_db`, then restart. |
| Frontend shows network errors | Confirm the backend is on `http://localhost:8080` and Vite is running from `frontend/` (proxy config). |
| `429 Too Many Requests` | Rate limiter is active. Wait for the window, or set `RATE_LIMIT_ENABLED=false` locally. |
| AI answer says “symbolic fallback” | No API key, provider timeout, or invalid JSON. The grounded symbolic answer is still valid. |
| H2 console cannot connect | Use JDBC URL `jdbc:h2:mem:strrs`, user `sa`, blank password, and start with the `dev` profile. |
| Port 3306 conflict in Docker | Compose maps MySQL to host port **3307** by default; change `MYSQL_HOST_PORT`. |
| Blank page after Docker frontend build | Check `docker compose logs frontend`; rebuild with `docker compose build --no-cache frontend`. |

---

## Security notes

- Passwords are hashed with BCrypt cost 10; plaintext is never stored.
- Access tokens are short-lived and carry the user ID (`uid`) so an email change does not invalidate them.
- The refresh token is an HttpOnly, SameSite=Strict cookie scoped to `/api/auth`.
- Role checks are enforced in the Spring Security filter chain, not only in the UI.
- Admin mutations are written to `admin_audit_log`.
- Uploaded sign images are validated for type (PNG/JPEG) and size (≤ 2 MB).
- Input length, enum values and pagination sizes are validated server-side.
- For production: set a strong `JWT_SECRET`, use HTTPS, restrict `CORS_ORIGINS`, change demo credentials, and place the API behind a reverse proxy with TLS.

---

## Documentation

A printable walkthrough (purpose, architecture and a step-by-step tour with screenshots) ships as `STRRS-Walkthrough.pdf` alongside this project. It contains the requirement analysis, database design, API appendix and test evidence that this implementation follows.

---

## Disclaimer

STRRS is an academic demonstration of explainable symbolic AI applied to Indian traffic law. It does not provide legal advice, does not issue a challan, and does not replace a traffic authority or court. Penalty amounts are a 2019-amendment baseline and may differ by state. Always verify the latest official notification before relying on any answer.
