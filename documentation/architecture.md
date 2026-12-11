# Architecture

```text
React ── HTTPS/JSON + JWT ──> Spring Boot ── JPA ──> MySQL
                                  │
                                  └── authenticated internal JSON ──> FastAPI ──> Gemini
```

Spring Boot is the system of record and enforces ownership checks for all email actions. Passwords are BCrypt hashes, access tokens are signed JWTs, and USER/ADMIN authorization is enforced server-side. The AI service is private to the application, validates inputs with Pydantic, and keeps the Gemini credential server-side. The React application only calls Spring Boot.

## Data model

`users` owns zero or more `emails`. Emails store sender, recipient, subject, body, received/created timestamps, read/star flags, category, priority, and the priority explanation. Email rows cascade on user deletion. Category and priority are nullable until assigned. Schema changes are versioned with Flyway.

## AI data handling

Spring Boot sends the relevant email body and subject to the AI service only when the user explicitly requests an AI operation. The AI service returns structured results. Categorization and priority results are stored on the email; summaries and replies are returned to the user without replacing the original content. Replies are never sent.
