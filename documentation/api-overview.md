# API overview

All routes except registration, login, and health require `Authorization: Bearer <token>`. JSON errors are returned with an HTTP status and message.

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/auth/register` | Register a user |
| POST | `/api/auth/login` | Authenticate and obtain a JWT |
| GET, POST | `/api/emails` | Search/list or create owned emails |
| GET, PUT, DELETE | `/api/emails/{id}` | Read, update, or delete an owned email |
| PATCH | `/api/emails/{id}/read` | Update read state |
| PATCH | `/api/emails/{id}/star` | Update starred state |
| POST | `/api/emails/{id}/ai/{operation}` | Categorize, summarize, prioritize, or draft a reply |
| GET | `/api/dashboard` | User-specific counts and recent emails |
| GET | `/api/admin/users` | List accounts (ADMIN) |
| GET | `/api/admin/stats` | Application totals (ADMIN) |
| PATCH | `/api/admin/users/{id}/enabled` | Enable/disable an account (ADMIN) |
