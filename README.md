# SmartMail AI

**AI-Powered Email Organizer with Real Gmail Integration, Google OAuth 2.0, and Google Gemini**

![React](https://img.shields.io/badge/React%2019%20%2B%20Vite-61DAFB?style=flat-square&logo=react&logoColor=black)
![Spring Boot](https://img.shields.io/badge/Java%2021%20%2B%20Spring%20Boot%203.4.5-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![FastAPI](https://img.shields.io/badge/Python%20FastAPI-009688?style=flat-square&logo=fastapi&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL%208%20%2B%20Flyway-4479A1?style=flat-square&logo=mysql&logoColor=white)
![Gemini](https://img.shields.io/badge/Google%20Gemini-4285F4?style=flat-square&logo=googlegemini&logoColor=white)
![Auth](https://img.shields.io/badge/JWT%20%2B%20Google%20OAuth%202.0-EA4335?style=flat-square&logo=google&logoColor=white)

SmartMail AI connects to real Gmail accounts using Google OAuth 2.0 and the Gmail API, syncs messages into MySQL, automatically organizes emails with Google Gemini, and lets users read, search, star, archive, trash, and draft/send replies from a React dashboard.

**Repository:** [github.com/harikaran247/smartmail_ai](https://github.com/harikaran247/smartmail_ai)

---

## Features

- **Google OAuth 2.0 & Gmail Sync**: Sign in with Google or link an existing account (PKCE + CSRF `state`, AES-256-GCM encrypted refresh tokens, automatic token refresh, disconnect/revoke). Supports initial sync, `history.list` incremental updates, optional Pub/Sub push notifications, and scheduled fallback sync.
- **Inbox Management**: Inbox, Starred, All Mail, AI Category views, paginated search (`⌘ K` / `Ctrl + K`), sanitized HTML rendering (`DOMPurify`), attachment metadata, and Gmail-synced Read/Unread, Star, Archive, Trash, and explicit Reply sending.
- **Gemini AI Assistance**:
  - **Categorize** into `WORK`, `PERSONAL`, `PROMOTIONS`, `FINANCE`, `IMPORTANT`, or `OTHER` (auto-run on synced mail + on-demand).
  - **Summarize** key points, deadlines, and action items.
  - **Check Priority** (`HIGH`, `MEDIUM`, `LOW`) with a persisted factual reason.
  - **Draft Reply** in `professional`, `friendly`, or `formal` tone (kept as a draft until explicitly sent).
- **Security & Admin**: Stateless JWT auth, BCrypt passwords, user-scoped ownership checks, and an Admin Dashboard (`USER` / `ADMIN` management and stats).

---

## Architecture

```text
React + Vite (5173) ──JWT──▶ Spring Boot API (8080) ──JPA/Flyway──▶ MySQL 8 (3306)
                                   │
                                   ├── Google OAuth 2.0 & Gmail API v1
                                   └── X-Service-Key ──▶ FastAPI (8001) ──▶ Gemini API
```

- **Frontend (`frontend/`)**: React + Vite SPA communicating only with Spring Boot.
- **Backend (`backend/`)**: Owns auth, encrypted OAuth credentials, Gmail sync, Flyway migrations (`V1`, `V2`), and business logic. Automatically loads the root `.env` on startup.
- **AI Service (`ai-service/`)**: Stateless FastAPI wrapper around `google-genai` (never accesses MySQL).

---

## Folder Structure

```text
smartmail_ai/
├── .env.example / .gitignore / docker-compose.yml
├── scripts/generate-secrets.ps1        # Secret generator (JWT, AI, Admin, AES, Pub/Sub)
├── documentation/                      # architecture.md, api-overview.md
├── frontend/                           # React + Vite UI (src/App.jsx, components/, services/)
├── backend/                            # Spring Boot API (auth, security, google, email, ai, dashboard, user, db/migration)
└── ai-service/                         # FastAPI + Gemini service (app/api, core, schemas, services, tests)
```

---

## Setup & Running Locally (Windows)

### 1. Google Cloud Console
1. Enable **Gmail API** in [Google Cloud Console](https://console.cloud.google.com/).
2. Configure the **OAuth consent screen** (External), add `openid`, `email`, `profile`, `gmail.readonly`, `gmail.modify`, `gmail.send`, and add your Gmail under **Test users**.
3. Create an **OAuth 2.0 Web Client** with origin `http://localhost:5173` and redirect URI `http://localhost:8080/api/auth/google/callback`.
4. *(Optional)* Enable **Cloud Pub/Sub API** and point a push subscription to `/api/gmail/webhook/pubsub` for instant updates.

### 2. Database & Environment Files
Create the MySQL database (`MySQL80` on `localhost:3306`):
```sql
CREATE DATABASE IF NOT EXISTS smartmail CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```
Copy the templates and generate local keys (`.\scripts\generate-secrets.ps1`):
```powershell
Copy-Item .env.example .env
Copy-Item ai-service\.env.example ai-service\.env
```
Fill in `.env` (`MYSQL_*`, `JWT_SECRET`, `AI_SERVICE_KEY`, `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `TOKEN_ENCRYPTION_KEY`) and `ai-service/.env` (matching `AI_SERVICE_KEY` + your `GEMINI_API_KEY`).

### 3. Start All Services
Run each in its own PowerShell window:

```powershell
# 1. FastAPI AI Service (port 8001)
cd ai-service
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8001 --reload

# 2. Spring Boot Backend (port 8080, auto-loads root .env)
cd backend
mvn spring-boot:run

# 3. React Frontend (port 5173)
cd frontend
npm install
npm run dev
```
Open **`http://localhost:5173`**.

---

## API Endpoints

| Group | Endpoints |
|---|---|
| **Auth & Google OAuth** | `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/auth/google/url`, `GET /api/auth/google/callback`, `POST /api/auth/google/exchange` |
| **Gmail & Sync** | `GET /api/gmail/connect/url`, `GET /api/gmail/status`, `POST /api/gmail/disconnect`, `POST /api/gmail/sync`, `POST /api/gmail/webhook/pubsub` |
| **Emails & Actions** | `GET\|POST /api/emails`, `GET\|PUT\|DELETE /api/emails/{id}`, `PATCH /api/emails/{id}/{read\|star\|archive}`, `POST /api/emails/{id}/reply/send` |
| **AI & Dashboard** | `POST /api/emails/{id}/ai/{categorize\|summarize\|priority\|reply}`, `GET /api/dashboard` |
| **Admin (`ROLE_ADMIN`)** | `GET /api/admin/users`, `GET /api/admin/stats`, `PATCH /api/admin/users/{id}/enabled` |
| **FastAPI Internal** | `GET /health`, `POST /api/ai/{categorize\|summarize\|priority\|reply}` (`X-Service-Key`) |

---

## Tests

```powershell
cd backend; mvn test
cd ai-service; .\.venv\Scripts\python.exe -m pytest -q
cd frontend; npm run build
```

---

## Screenshots

- `[Placeholder]` Login & **Continue with Google**
- `[Placeholder]` Synchronized Gmail Inbox & AI Dashboard
- `[Placeholder]` Email Detail Drawer (HTML view, attachments, AI summary & reply draft)

## Future Enhancements

- Attachment downloads via Gmail API (`users.messages.attachments.get`)
- Automated AI priority/summary rules & multi-account Gmail support
- Full multi-container Docker Compose setup

## Contributing & License

Pull requests and issues are welcome on [GitHub](https://github.com/harikaran247/smartmail_ai). No `LICENSE` file is currently included in this repository.
