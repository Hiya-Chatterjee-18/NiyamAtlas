[# NiyamAtlas

An incident management system for IT and support teams. People report problems, the system sets a priority and a deadline, flags repeat reports, and shows managers where work is stuck.

*Niyam* means "rule" or "order". An atlas is a map. The idea: every incident has an owner, a deadline and a clear place on the map.

## What it does

- **Report an incident** with a title, category, impact and urgency. Priority (Low, Medium, High, Critical) is calculated automatically.
- **SLA tracking.** Each priority has a first-response and a resolution deadline. A background job flags overdue incidents every minute.
- **Duplicate detection.** New reports are compared with open incidents, and likely repeats are flagged with the original's ID.
- **Assign and resolve.** Admins assign anyone; agents can take incidents themselves. Resolving records the fix and the root cause.
- **Comments and history.** Every change is logged with who did it and when.
- **Work queue and dashboard.** The most urgent open incidents come first. Charts show status, priority, agent workload, SLA compliance and a 7-day trend.
- **Knowledge base** of how-to articles that agents can add and everyone can search.
- **Roles:** Employee (sees only their own incidents), Agent, Admin (also manages people).

## Tech stack

| Part | Technology |
| --- | --- |
| Language | Java 21 |
| Backend | Spring Boot 3.2 (Spring Web, Spring Data JPA, Spring Security, Bean Validation) |
| Auth | JWT with BCrypt password hashing and role-based access |
| Database | MySQL |
| Cache and security store | Redis |
| Frontend | HTML5, CSS3 and plain JavaScript (no framework, no build step) |
| Version control | Git and GitHub |

## How the pieces work

**Priority engine.** `score = impact (1-3) x urgency (1-3)`, plus 2 if the text mentions a high-risk word such as outage, breach, payment or production. 9 or more is Critical, 6 or more High, 3 or more Medium, otherwise Low.

**SLA deadlines**

| Priority | First response | Resolution |
| --- | --- | --- |
| Critical | 1 hour | 4 hours |
| High | 2 hours | 8 hours |
| Medium | 4 hours | 24 hours |
| Low | 8 hours | 48 hours |

**Duplicate detection.** Each text becomes a set of meaningful words. Similarity is Jaccard: shared words divided by all distinct words. A score of 0.4 or more against any open incident marks the new one as a likely duplicate.

**Work queue.** A `PriorityQueue` (binary heap) orders open incidents by priority, then by earliest deadline, and always returns the most urgent one first.

**Where Redis is used**

| Use | Why |
| --- | --- |
| Dashboard and knowledge-base cache | Heavy queries run once, then repeat loads come from memory for up to 60 seconds. The cache is cleared when incidents change. |
| Logout (token blacklist) | A signed-out token is stored until it would have expired, so it can't be reused. |
| Login rate limiting | 5 wrong passwords block that email for 15 minutes. |

**Performance choices.** Indexes on status, priority, assignee and created date. Pagination on the incident list. Reporter and assignee are loaded in the same query as the incident to avoid one query per row. Connection pooling comes from Spring Boot (HikariCP).

**Computer science concepts you can point to:** OOP (entities, services, records, enums), data structures (`HashSet`, `HashMap`, `PriorityQueue`), algorithms (Jaccard similarity, scoring), and database design (normalized tables, foreign keys, indexes, `GROUP BY` queries).

## Run it on your computer

You need Java 21, Maven, Docker, and any way to serve a folder (Python is enough).

**1. Start MySQL and Redis**

```bash
docker compose up -d
```

**2. Start the backend** (the app does not read `.env` files; set the variables in your shell or IDE)

```bash
cd backend
export JWT_SECRET="replace-with-a-random-string-of-32-or-more-characters"
export DB_PASSWORD=niyam
export DEMO_PASSWORD='Demo@12345'
mvn spring-boot:run
```

On Windows PowerShell, use `$env:JWT_SECRET = "..."` instead of `export`.

The API runs at http://localhost:8080/api. Check http://localhost:8080/api/health.

**3. Start the frontend** in a second terminal

```bash
cd frontend
python3 -m http.server 3000
```

Open http://localhost:3000.

**4. Sign in**

With `DEMO_PASSWORD` set, three demo accounts and sample data are created on the first run:

| Role | Email |
| --- | --- |
| Admin | admin@niyamatlas.dev |
| Agent | agent@niyamatlas.dev |
| Employee | employee@niyamatlas.dev |

The password is the `DEMO_PASSWORD` value. Without it, create an account on the sign-in page: the first account becomes the admin.

## Tests

```bash
cd backend
mvn test
```

The unit tests cover the priority engine, SLA windows and duplicate detection.

## API overview

All routes except sign-in, registration and health need `Authorization: Bearer <token>`.

| Method and path | Who | Purpose |
| --- | --- | --- |
| `POST /api/auth/register`, `POST /api/auth/login` | Anyone | Create an account, sign in |
| `POST /api/auth/logout`, `GET /api/auth/me` | Signed in | Revoke the token, current user |
| `GET /api/incidents` | Signed in | List with filters (`status`, `priority`, `mine`, `q`, `page`, `size`) |
| `POST /api/incidents` | Signed in | Report an incident |
| `GET /api/incidents/{id}` | Signed in | Details, comments, history |
| `GET /api/incidents/queue` | Agent, Admin | Most urgent open incidents |
| `PUT /api/incidents/{id}/assign` | Agent, Admin | Assign (agents: only to themselves) |
| `PUT /api/incidents/{id}/status` | Assigned agent, Admin | Change status |
| `POST /api/incidents/{id}/resolve` | Assigned agent, Admin | Resolve with notes and root cause |
| `POST /api/incidents/{id}/comments` | Signed in | Add a comment |
| `GET /api/analytics` | Agent, Admin | Dashboard numbers |
| `GET /api/kb`, `POST /api/kb` | Signed in, Agent/Admin to add | Knowledge base |
| `GET /api/users/agents` | Agent, Admin | People who can be assigned |
| `GET /api/admin/users`, `PUT /api/admin/users/{id}/role` | Admin | Manage roles |

## Project layout

```
NiyamAtlas/
  backend/            Spring Boot API (controller, service, repository, model, dto, security, config)
  frontend/           Static site: index.html, css/, js/ (deploy this folder on Vercel)
  docs/deployment.md  Step-by-step hosting guide
  docker-compose.yml  MySQL and Redis for local development
  .env.example        Every setting the backend reads
```

## Deploying

The frontend is static files, so it can go on Vercel. The backend is a Java server and needs a host that runs containers, plus hosted MySQL and Redis. See [docs/deployment.md](docs/deployment.md).

## Security notes

- Passwords are hashed with BCrypt. Tokens are signed JWTs that expire after 8 hours by default.
- Employees can only read their own incidents; role checks run on the server, not only in the UI.
- Never commit `.env` or real secrets. Don't set `DEMO_PASSWORD` in production.
](https://minegraph.streamlit.app/)
