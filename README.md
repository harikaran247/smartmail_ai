# SmartMail AI

<p align="center">
  <strong>AI-Powered Email Organizer with Real Gmail Integration, OAuth 2.0, and Google Gemini</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Frontend-React%2019%20%2B%20Vite%206-61DAFB?style=for-the-badge&logo=react&logoColor=black" alt="React + Vite" />
  <img src="https://img.shields.io/badge/Backend-Java%2021%20%2B%20Spring%20Boot%203.4.5-6DB33F?style=for-the-badge&logo=springboot&logoColor=white" alt="Spring Boot" />
  <img src="https://img.shields.io/badge/AI%20Service-Python%20FastAPI-009688?style=for-the-badge&logo=fastapi&logoColor=white" alt="FastAPI" />
  <img src="https://img.shields.io/badge/Database-MySQL%208%20%2B%20Flyway-4479A1?style=for-the-badge&logo=mysql&logoColor=white" alt="MySQL 8" />
  <img src="https://img.shields.io/badge/AI-Google%20Gemini-4285F4?style=for-the-badge&logo=googlegemini&logoColor=white" alt="Google Gemini" />
  <img src="https://img.shields.io/badge/Auth-JWT%20%2B%20Google%20OAuth%202.0-EA4335?style=for-the-badge&logo=google&logoColor=white" alt="JWT + Google OAuth" />
</p>

**SmartMail AI** is a full-stack email organizer that connects to real Gmail accounts via Google OAuth 2.0 and the official Gmail API, synchronizes messages into MySQL, organizes your inbox with Google Gemini AI, and lets you manage read/unread state, stars, archiving, deletion, and draft replies directly from a clean React dashboard.

Repository: [github.com/harikaran247/smartmail_ai](https://github.com/harikaran247/smartmail_ai)

---

## Table of Contents

- [Overview & Key Features](#overview--key-features)
- [System Architecture](#system-architecture)
- [Project Folder Structure](#project-folder-structure)
- [Prerequisites (Windows)](#prerequisites-windows)
- [Google Cloud & Gmail API Setup](#google-cloud--gmail-api-setup)
- [Environment Configuration](#environment-configuration)
- [Installation & Running Locally](#installation--running-locally)
- [API Endpoint Reference](#api-endpoint-reference)
- [Testing & Build Verification](#testing--build-verification)
- [Screenshots](#screenshots)
- [Future Enhancements](#future-enhancements)
- [Contributing & License](#contributing--license)

---

## Overview & Key Features

- **Google OAuth 2.0 & Gmail Connection**:
  - **Continue with Google** login/sign-up and authenticated account linking using Authorization Code flow with PKCE (`S256`) and DB-backed CSRF `state`.
  - Starts with minimum-privilege `gmail.readonly` scope and supports incremental consent (`gmail.modify`, `gmail.send`) when performing write/send actions.
  - OAuth access and refresh tokens are encrypted at rest with **AES-256-GCM** (`TOKEN_ENCRYPTION_KEY`) and automatically refreshed before expiry.
  - Supports clean **Disconnect Gmail** with best-effort Google token revocation.
- **Gmail Synchronization**:
  - Initial paginated sync (`users.messages.list` + full MIME parsing for `text/plain`, `text/html`, headers, labels, and attachment metadata) with `gmail_message_id` deduplication.
  - Incremental `users.history.list` sync, optional Gmail `watch` + Cloud Pub/Sub push webhook (`/api/gmail/webhook/pubsub`), and scheduled fallback sync / watch renewal.
- **Email Inbox Management**:
  - Mailbox views for **Inbox**, **Starred**, and **All Mail**, plus **AI Category** views.
  - Paginated search across subject, sender, and body (`⌘ K` / `Ctrl + K` shortcut) with Read/Unread filtering.
  - Safe sanitized HTML rendering via **DOMPurify**, plain-text toggle, and attachment metadata display.
  - Bi-directional Gmail actions: Mark Read/Unread, Star/Unstar, Archive/Restore to Inbox, Delete (Trash), and explicit **Send via Gmail**.
- **AI Email Assistance (Google Gemini via FastAPI)**:
  - **Categorize**: Classifies emails into `WORK`, `PERSONAL`, `PROMOTIONS`, `FINANCE`, `IMPORTANT`, or `OTHER` (automatically applied on newly synced emails and available on demand).
  - **Summarize**: Generates a concise summary along with extracted important information, deadlines, and action items.
  - **Priority Detection**: Evaluates urgency (`HIGH`, `MEDIUM`, `LOW`) with a factual explanation persisted in MySQL.
  - **Draft Reply**: Generates editable `professional`, `friendly`, or `formal` reply drafts—never sent automatically until you explicitly click **Send via Gmail**.
- **Security & Administration**:
  - Stateless HMAC-SHA JWT authentication, BCrypt password hashing, strict user-scoped email ownership checks, and an **Admin Dashboard** (`USER` / `ADMIN` roles, account enable/disable, application totals).

---

## System Architecture

```text
React + Vite (http://localhost:5173)
   │  HTTPS/JSON + Authorization: Bearer <JWT>
   ▼
Spring Boot 3.4.5 API (http://localhost:8080)
   ├── JPA / Flyway ──────────▶ MySQL 8 (localhost:3306, db: smartmail)
   ├── Google OAuth 2.0 ──────▶ Token Exchange, Refresh & AES-256-GCM Storage
   ├── Official Gmail API v1 ─▶ Messages, History, Watch, Modify, Trash, Send
   └── RestClient + X-Service-Key
          ▼
FastAPI AI Service (http://127.0.0.1:8001)
   └── google-genai SDK ──────▶ Google Gemini API
```

- **Frontend (React + Vite)** communicates exclusively with Spring Boot. OAuth tokens, Gemini API keys, and service secrets are never exposed to the browser.
- **Backend (Spring Boot)** is the system of record for users, encrypted Google credentials, sync state, and emails. Flyway manages versioned migrations (`V1` and `V2`) while Hibernate runs with `ddl-auto: validate`.
- **AI Service (Python FastAPI)** is a stateless microservice secured by `X-Service-Key` using Pydantic validation and `google-genai`. It never connects directly to MySQL.

---

## Project Folder Structure

```text
smartmail_ai/
├── .env.example                        # Root environment template (Spring Boot & MySQL)
├── .gitignore                          # Excludes .env files, dependencies, and build outputs
├── docker-compose.yml                  # Optional MySQL 8.4 container setup
├── README.md
├── documentation/
│   ├── architecture.md
│   └── api-overview.md
├── scripts/
│   └── generate-secrets.ps1            # PowerShell generator for JWT, AI, Admin, Encryption & Pub/Sub keys
├── frontend/                           # React 19 + Vite 6 SPA
│   ├── .env.example
│   ├── package.json
│   ├── vite.config.js
│   └── src/
│       ├── App.jsx                     # AuthScreen, Dashboard, Gmail bar, Inbox, Settings, AdminView
│       ├── styles.css
│       ├── services/api.js             # Fetch wrapper with Bearer JWT & 401 logout handler
│       └── components/
│           ├── EmailList.jsx
│           ├── EmailDetail.jsx         # Sanitized HTML viewer, attachments, AI actions, reply sender
│           └── EmailForm.jsx
├── backend/                            # Java 21 + Spring Boot 3.4.5 API
│   ├── pom.xml
│   └── src/
│       ├── main/resources/
│       │   ├── application.yml
│       │   ├── META-INF/spring.factories
│       │   └── db/migration/
│       │       ├── V1__create_users_and_emails.sql
│       │       └── V2__gmail_integration.sql
│       ├── main/java/com/smartmail/
│       │   ├── SmartMailApplication.java
│       │   ├── config/                 # DotenvEnvironmentPostProcessor (auto-loads root .env)
│       │   ├── auth/                   # AuthController, AuthService, AuthDtos
│       │   ├── security/               # SecurityConfig, JwtService, JwtAuthenticationFilter, TokenEncryptionService
│       │   ├── google/                 # GoogleOAuthController/Service, GmailApiClient, GmailSyncService, Pub/Sub & Scheduler
│       │   ├── email/                  # EmailController, EmailService, EmailRepository, EmailMessage, EmailAttachment
│       │   ├── ai/                     # AiController, AiClient, AiClassificationService
│       │   ├── dashboard/              # DashboardController
│       │   ├── user/                   # AdminController, AppUser, Role, AuthProvider
│       │   └── common/                 # ApiExceptionHandler
│       └── test/java/com/smartmail/
└── ai-service/                         # Python FastAPI + Google Gemini service
    ├── .env.example
    ├── requirements.txt
    ├── app/
    │   ├── main.py
    │   ├── core/config.py
    │   ├── api/routes.py
    │   ├── schemas/ai.py
    │   └── services/gemini.py
    └── tests/test_api.py
```

---

## Prerequisites (Windows)

- **Java 21+** (JDK)
- **Apache Maven** (`mvn` in `PATH`, or IntelliJ IDEA's bundled `mvn.cmd`)
- **MySQL 8.x** running locally on `localhost:3306` (or Docker via `docker-compose.yml`)
- **Python 3.11+**
- **Node.js 18+** & **npm**
- **Google Cloud Project** (for Google OAuth 2.0 / Gmail API) and **Google Gemini API Key**

---

## Google Cloud & Gmail API Setup

1. Open the [Google Cloud Console](https://console.cloud.google.com/) and create or select a project.
2. Go to **APIs & Services → Library**, search for **Gmail API**, and click **Enable**.
3. Configure the **OAuth consent screen** (**Google Auth platform**):
   - Select **External** user type and provide an app name (`SmartMail AI`) and support email.
   - Add scopes:
     - `openid`, `email`, `profile`
     - `https://www.googleapis.com/auth/gmail.readonly`
     - `https://www.googleapis.com/auth/gmail.modify`
     - `https://www.googleapis.com/auth/gmail.send`
   - Under **Audience / Test users**, add the Gmail addresses you will sign in with while the app is in **Testing** mode.
4. Create **OAuth 2.0 Client ID** (**Web application**):
   - **Authorized JavaScript origins**: `http://localhost:5173`
   - **Authorized redirect URIs**: `http://localhost:8080/api/auth/google/callback`
   - Copy the generated **Client ID** and **Client Secret**.
5. *(Optional — for near-real-time push notifications)* Enable **Cloud Pub/Sub API**, create a topic, grant `roles/pubsub.publisher` to `gmail-api-push@system.gserviceaccount.com`, and configure a push subscription targeting `https://<your-https-tunnel>/api/gmail/webhook/pubsub?token=<GMAIL_PUBSUB_VERIFICATION_TOKEN>`. Without Pub/Sub, manual sync and the 10-minute scheduled fallback sync still work locally.

---

## Environment Configuration

### 1. Generate Application Secrets
From the project root in PowerShell:
```powershell
.\scripts\generate-secrets.ps1
```
This outputs fresh random values for `JWT_SECRET`, `AI_SERVICE_KEY`, `ADMIN_BOOTSTRAP_KEY`, `TOKEN_ENCRYPTION_KEY`, and `GMAIL_PUBSUB_VERIFICATION_TOKEN`.

### 2. Create Root `.env`
```powershell
Copy-Item .env.example .env
```
Update `.env` with your local values (Spring Boot automatically loads this file via `DotenvEnvironmentPostProcessor` when started from either `backend/` or the project root):

| Variable | Description |
|---|---|
| `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_DATABASE` | Local MySQL host (`localhost`), port (`3306`), database (`smartmail`) |
| `MYSQL_USERNAME`, `MYSQL_PASSWORD` | Local MySQL account credentials |
| `JWT_SECRET`, `JWT_EXPIRATION_MS` | Signing key (≥ 32 chars) and token lifetime in ms |
| `ADMIN_EMAIL`, `ADMIN_BOOTSTRAP_KEY` | Optional email + setup key (≥ 32 chars) to register an `ADMIN` account |
| `AI_SERVICE_URL`, `AI_SERVICE_KEY` | FastAPI URL (`http://localhost:8001`) and shared internal key |
| `FRONTEND_URL` | Frontend origin (`http://localhost:5173`) for OAuth redirects and CORS |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `GOOGLE_REDIRECT_URI` | Web OAuth client credentials and `http://localhost:8080/api/auth/google/callback` |
| `TOKEN_ENCRYPTION_KEY` | 64-char hex or Base64 32-byte AES-256-GCM key for OAuth tokens |
| `GMAIL_PUBSUB_TOPIC`, `GMAIL_PUBSUB_VERIFICATION_TOKEN` | Optional Cloud Pub/Sub topic and webhook verification token |

### 3. Create AI Service `ai-service/.env`
```powershell
Copy-Item ai-service\.env.example ai-service\.env
```
Set `AI_SERVICE_KEY` (must match the root `.env`) and your `GEMINI_API_KEY`.

### 4. Frontend Environment *(optional)*
```powershell
Copy-Item frontend\.env.example frontend\.env
```
Defaults to `VITE_API_URL=http://localhost:8080`.

---

## Installation & Running Locally

### 1. Start MySQL & Create Database
Ensure your Windows MySQL service is running (`Get-Service -Name '*mysql*'`, `Start-Service -Name 'MySQL80'`), then create the database if needed:
```sql
CREATE DATABASE IF NOT EXISTS smartmail
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```
*(Flyway automatically applies `V1` and `V2` migrations when Spring Boot starts.)*

### 2. Start the FastAPI AI Service (Port `8001`)
```powershell
cd "D:\Documents\projects\email organizer\ai-service"
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8001 --reload
```
Health check: `http://localhost:8001/health` · Swagger docs: `http://localhost:8001/docs`

### 3. Start the Spring Boot Backend (Port `8080`)
```powershell
cd "D:\Documents\projects\email organizer\backend"
mvn spring-boot:run
```
*(If `mvn` is not in `PATH`, use IntelliJ IDEA's bundled `mvn.cmd` or add Maven's `bin` folder to `PATH`.)*

### 4. Start the React Frontend (Port `5173`)
```powershell
cd "D:\Documents\projects\email organizer\frontend"
npm install
npm run dev
```
Open **`http://localhost:5173`** in your browser and click **Continue with Google** (or register with email/password and click **Connect Gmail**).

---

## API Endpoint Reference

All Spring Boot routes except `/api/auth/**` and `/api/gmail/webhook/pubsub` require `Authorization: Bearer <token>`.

### Authentication & Google OAuth
| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/auth/register` | Register a local account (supports optional `adminBootstrapKey`) |
| `POST` | `/api/auth/login` | Authenticate with email/password and receive JWT |
| `GET` | `/api/auth/google/url` | Generate Google OAuth 2.0 + PKCE login URL |
| `GET` | `/api/auth/google/callback` | Handle Google OAuth callback, link/create user, encrypt tokens |
| `POST` | `/api/auth/google/exchange` | Exchange one-time OAuth code for app JWT |

### Gmail Connection & Synchronization
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/gmail/connect/url` | Generate OAuth URL to link Gmail (`?includeActions=true` for modify/send) |
| `GET` | `/api/gmail/status` | Return Gmail connection, granted scopes, and sync status |
| `POST` | `/api/gmail/disconnect` | Revoke tokens (best-effort) and remove Gmail connection |
| `POST` | `/api/gmail/sync` | Trigger manual or paginated sync (`?full=false&loadMore=false`) |
| `POST` | `/api/gmail/webhook/pubsub` | Receive Google Cloud Pub/Sub push notifications |

### Emails, Dashboard & Gmail Actions
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/emails` | Paginated search/filter (`q`, `category`, `read`, `starred`, `box`, `page`, `size`) |
| `POST` | `/api/emails` | Create a manual email entry |
| `GET` | `/api/emails/{id}` | Retrieve email details and attachment metadata |
| `PUT` | `/api/emails/{id}` | Update a manual email entry |
| `DELETE` | `/api/emails/{id}` | Delete email (moves to Gmail Trash if synced) |
| `PATCH` | `/api/emails/{id}/read` | Toggle read/unread state (syncs `UNREAD` label with Gmail) |
| `PATCH` | `/api/emails/{id}/star` | Toggle starred state (syncs `STARRED` label with Gmail) |
| `PATCH` | `/api/emails/{id}/archive` | Archive/restore email (syncs `INBOX` label with Gmail) |
| `POST` | `/api/emails/{id}/reply/send` | Explicitly send reviewed reply via Gmail (`users.messages.send`) |
| `GET` | `/api/dashboard` | User mailbox totals, category counts, and recent emails |

### AI Endpoints (Spring Boot → FastAPI)
| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/emails/{id}/ai/categorize` | Classify email into `WORK`, `PERSONAL`, `PROMOTIONS`, `FINANCE`, `IMPORTANT`, or `OTHER` |
| `POST` | `/api/emails/{id}/ai/summarize` | Return summary, important info, deadlines, and action items |
| `POST` | `/api/emails/{id}/ai/priority` | Assess priority (`HIGH`, `MEDIUM`, `LOW`) with persisted reason |
| `POST` | `/api/emails/{id}/ai/reply` | Generate editable reply draft (`?tone=professional\|friendly\|formal`) |

### Admin Endpoints (`ROLE_ADMIN`)
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/admin/users` | List registered user accounts |
| `GET` | `/api/admin/stats` | Return total users and stored emails |
| `PATCH` | `/api/admin/users/{id}/enabled` | Enable or disable a non-admin user account |

### FastAPI Internal Service (`http://127.0.0.1:8001`)
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/health` | Service health check |
| `POST` | `/api/ai/{categorize\|summarize\|priority\|reply}` | Gemini AI processing endpoints (requires `X-Service-Key` header) |

---

## Testing & Build Verification

- **Backend tests**:
  ```powershell
  cd "D:\Documents\projects\email organizer\backend"
  mvn test
  ```
- **AI service tests**:
  ```powershell
  cd "D:\Documents\projects\email organizer\ai-service"
  .\.venv\Scripts\python.exe -m pytest -q
  ```
- **Frontend production build**:
  ```powershell
  cd "D:\Documents\projects\email organizer\frontend"
  npm run build
  ```

---

## Screenshots

> Screenshots are not yet checked into this repository. Add captures to a `docs/screenshots/` folder and link them below:

- `[Placeholder]` Login / Sign-up screen with **Continue with Google**
- `[Placeholder]` SmartMail AI Dashboard & Synchronized Gmail Inbox
- `[Placeholder]` Email Detail Drawer with Sanitized HTML, AI Summary, Priority & Reply Draft
- `[Placeholder]` Admin Dashboard & Account Management

---

## Future Enhancements

- Attachment preview and on-demand download from Gmail (`users.messages.attachments.get`).
- Configurable automated AI priority & summarization rules for incoming emails.
- Multi-account Gmail support and custom user-defined label synchronization.
- Docker Compose profiles for full multi-container deployment (`frontend`, `backend`, `ai-service`, `mysql`).

---

## Contributing & License

Contributions, bug reports, and feature suggestions are welcome via issues and pull requests on [github.com/harikaran247/smartmail_ai](https://github.com/harikaran247/smartmail_ai).

No `LICENSE` file is currently included in this repository—add an open-source license (such as MIT) before accepting external contributions.
