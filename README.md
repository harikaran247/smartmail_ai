# SmartMail AI

A full-stack email organizer built with React, Spring Boot, MySQL, and a FastAPI service that uses Google Gemini for email assistance.

## Architecture

The browser communicates only with the Spring Boot API. Spring Boot owns authentication, authorization, persistence, and email business logic; for AI requests it calls FastAPI, which calls Gemini. AI-generated replies are drafts and are never sent automatically.

## Local development on Windows

Docker is not required. The backend connects to a locally installed MySQL Server on `localhost:3306`. The existing `docker-compose.yml` is retained for anyone who chooses to use Docker, but it is not part of this setup.

### 1. Start MySQL and create the database

Open PowerShell (as Administrator if needed) and check the installed MySQL service:

```powershell
Get-Service -Name '*mysql*'
```

If it is stopped, start the service (the common service name is `MySQL80`; use the name shown by `Get-Service`):

```powershell
Start-Service -Name 'MySQL80'
```

Connect through MySQL Workbench using host `localhost`, port `3306`, and your local MySQL account. Alternatively, connect from PowerShell:

```powershell
mysql --host=localhost --port=3306 --user=root --password
```

Enter the password when prompted, then create the database if it does not already exist:

```sql
CREATE DATABASE IF NOT EXISTS smartmail
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

This only creates the database if absent; it does not drop or reset an existing database. Flyway creates and tracks the application tables when Spring Boot starts.

### 2. Configure environment variables

From the project root, copy the example only if you do not already have a `.env`:

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
```

Edit `.env` and set `MYSQL_HOST=localhost`, `MYSQL_PORT=3306`, `MYSQL_DATABASE=smartmail`, `MYSQL_USERNAME=root`, and `MYSQL_PASSWORD` to your local MySQL root password. Do not commit `.env`; it is ignored by Git.

If you already have a `.env` from an earlier version, edit it in place rather than replacing it. Add `MYSQL_HOST`, `MYSQL_PORT`, and `MYSQL_USERNAME=root`, and set `MYSQL_PASSWORD` to the password for that local MySQL root account. The backend prefers `MYSQL_USERNAME` over the legacy `MYSQL_USER`, so the new setting overrides an older application-user entry without removing it.

Set a private `JWT_SECRET` of at least 32 characters. To generate application secrets, run `.\scripts\generate-secrets.ps1` and copy the output into `.env`. If you want an administrator account, set `ADMIN_EMAIL` and a private `ADMIN_BOOTSTRAP_KEY`.

Copy the AI service example only if it does not already have its own `.env`:

```powershell
if (-not (Test-Path ai-service\.env)) { Copy-Item ai-service\.env.example ai-service\.env }
```

Set `AI_SERVICE_KEY` in both `.env` and `ai-service\.env` to the same private value. Put `GEMINI_API_KEY` in `ai-service\.env` (not the root `.env`) to enable Gemini features. Keep the configured `GEMINI_MODEL` there.

The backend prefers `MYSQL_HOST`, `MYSQL_PORT`, and `MYSQL_USERNAME`. For compatibility with existing environments, it also accepts the prior `DB_HOST`, `DB_PORT`, and `MYSQL_USER` names when the corresponding new variable is absent. `MYSQL_DATABASE` and `MYSQL_PASSWORD` retain their existing names.

### 3. Start the FastAPI AI service

Open a PowerShell window:

```powershell
cd "D:\Documents\projects\email organizer\ai-service"
if (-not (Test-Path .venv)) { python -m venv .venv }
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8001 --reload
```

The AI health check is http://localhost:8001/health and its API docs are at http://localhost:8001/docs.

### 4. Start Spring Boot

Open another PowerShell window. Load the root `.env` into this window's environment, then launch the backend:

```powershell
cd "D:\Documents\projects\email organizer"
Get-Content .env | ForEach-Object {
    if ($_ -match '^\s*([^#=]+)=(.*)$') {
        $name, $value = $_ -split '=', 2
        Set-Item -Path "Env:$($name.Trim())" -Value $value
    }
}
cd backend
mvn spring-boot:run
```

If `mvn` is not recognized, install Apache Maven and add its `bin` directory to PATH. The backend starts at http://localhost:8080.

### 5. Start React

Open a third PowerShell window:

```powershell
cd "D:\Documents\projects\email organizer\frontend"
npm install
npm run dev
```

Open http://localhost:5173 and register or sign in.

## Flyway and database safety

Flyway is enabled and validates/applies versioned migrations from `backend/src/main/resources/db/migration`. Hibernate is configured with `ddl-auto: validate`; it checks mappings but does not create or update tables. Flyway's clean operation is disabled.

To confirm migrations in MySQL Workbench or the MySQL command line:

```sql
SELECT installed_rank, version, description, success
FROM smartmail.flyway_schema_history
ORDER BY installed_rank;
```

The first successful Spring startup on a newly created database should apply the initial migration. On subsequent starts, Flyway reports that the schema is current.

## Troubleshooting MySQL

- **Connection refused / communications link failure:** check `Get-Service -Name '*mysql*'`, start the installed MySQL service, and verify it listens on port `3306`.
- **Access denied:** verify `MYSQL_USERNAME` and `MYSQL_PASSWORD` match a MySQL account that can access `smartmail`. If migrating an older `.env`, make sure `MYSQL_USERNAME=root` is present; it takes precedence over the legacy `MYSQL_USER`.
- **Unknown database:** create `smartmail` with the SQL above. The backend intentionally does not auto-create the database.
- **Flyway validation/migration error:** read the reported migration and schema-history error; do not drop or reset the database as a workaround.

## API overview

- `POST /api/auth/register`, `POST /api/auth/login`
- `GET|POST /api/emails`, `GET|PUT|DELETE /api/emails/{id}`
- `PATCH /api/emails/{id}/read`, `PATCH /api/emails/{id}/star`
- `GET /api/dashboard`
- `POST /api/emails/{id}/ai/{categorize|summarize|priority|reply}`
- `GET /api/admin/users`, `GET /api/admin/stats`, `PATCH /api/admin/users/{id}/enabled`

Generated replies are drafts only and are never sent automatically. Never expose the Gemini API key, bootstrap key, or JWT secret to the frontend.

## Tests

Run frontend checks with `cd frontend; npm run build`. Run AI service tests with `cd ai-service; .\.venv\Scripts\python.exe -m pytest -q`. Run backend tests with `cd backend; mvn test`.
