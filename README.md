# NiyamAtlas

**A smart incident management platform for tracking ownership, priority and service-level deadlines.**

NiyamAtlas helps IT and support teams record incidents, prioritize work, assign responsibility and monitor resolution progress from one place.

<p align="left">
  <a href="https://niyamatlas-frontend.vercel.app/">Live Frontend</a> ·
  <a href="https://github.com/Hiya-Chatterjee-18/NiyamAtlas">GitHub Repository</a>
</p>

## Key Features

- **Incident lifecycle:** report, assign, update, comment on and resolve incidents.
- **Automatic prioritization:** calculate Low, Medium, High or Critical priority from impact, urgency and high-risk keywords.
- **SLA monitoring:** set response and resolution deadlines and flag overdue incidents.
- **Duplicate detection:** identify potentially related open incidents using Jaccard similarity.
- **Role-based access:** separate Employee, Agent and Admin permissions.
- **Analytics dashboard:** view incident status, priority, SLA compliance, agent workload and recent trends.
- **Knowledge base:** search support articles and let Agents or Admins add new articles.

## Technology Stack

| Area | Technologies |
|---|---|
| Language | Java 21 |
| Backend | Spring Boot 3, Spring Web, Spring Security |
| Authentication | JWT, BCrypt, role-based authorization |
| Database | MySQL 8.4, Spring Data JPA, Hibernate |
| Cache | Redis 7 |
| Frontend | HTML5, CSS3, JavaScript |
| Tooling | Maven, Docker Compose, GitHub Actions |

## Architecture

```text
Browser (HTML / CSS / JavaScript)
              │ HTTP + JSON
              ▼
       Spring Boot REST API
              │
       ┌──────┴──────┐
       ▼             ▼
  MySQL / JPA      Redis
       │             │
       └──────┬──────┘
              ▼
 Incident, SLA, Security
 and Analytics Services
```

The backend is organized into controllers, services, repositories, DTOs, entities and security components. Redis is used for analytics and knowledge-base caching, login-failure counters and revoked-token tracking.

## Local Setup

### Requirements

- Java 21
- Maven
- Docker with Docker Compose
- Python 3 (to serve the static frontend)

### 1. Start MySQL and Redis

```bash
git clone https://github.com/Hiya-Chatterjee-18/NiyamAtlas.git
cd NiyamAtlas
docker compose up -d
```

The local Compose setup exposes MySQL on port `3307` and Redis on port `6379`.

### 2. Configure and run the backend

Spring Boot reads environment variables from the process; it does not load `.env.example` automatically. Set the required values in your terminal or IDE run configuration.

**Windows PowerShell:**

```powershell
$env:JWT_SECRET = "replace-with-a-random-secret-at-least-32-characters"
$env:DB_HOST = "localhost"
$env:DB_PORT = "3307"
$env:DB_NAME = "niyamatlas"
$env:DB_USER = "root"
$env:DB_PASSWORD = "niyam"
$env:REDIS_HOST = "localhost"
$env:REDIS_PORT = "6379"
$env:REDIS_SSL = "false"
$env:CORS_ALLOWED_ORIGINS = "http://localhost:3000,http://127.0.0.1:3000,http://localhost:5500,http://127.0.0.1:5500"
```

Then run:

```powershell
cd backend
mvn spring-boot:run
```

The API is available at `http://localhost:8080/api`. Health check: `http://localhost:8080/api/health`.

### 3. Run the frontend

Set `API_BASE_URL` in `frontend/js/config.js` to `http://localhost:8080/api`, then in a second terminal run:

```bash
cd frontend
python -m http.server 3000
```

Open `http://localhost:3000`.

For optional demo users and sample incidents, set `DEMO_PASSWORD` to a value of at least eight characters before starting the backend. The demo accounts are `admin@niyamatlas.dev`, `agent@niyamatlas.dev` and `employee@niyamatlas.dev`; all use the configured demo password. Do not enable demo credentials in a public environment.

## Tests

Run the backend test suite:

```bash
cd backend
mvn verify
```

Current unit tests cover priority calculation, SLA windows and duplicate-detection behavior. GitHub Actions also checks backend verification and frontend JavaScript syntax.

## Deployment

- **Frontend:** [NiyamAtlas on Vercel](https://niyamatlas-frontend.vercel.app/)
- **Backend:** Railway deployment configured through `frontend/js/config.js` and the backend environment variables.
- **Deployment instructions:** [`docs/deployment.md`](docs/deployment.md)

## Project Structure

```text
backend/       Spring Boot application and tests
frontend/      Static web application
  css/         Stylesheets
  js/          UI logic and API client
docs/          Deployment guide
docker-compose.yml
.env.example
```

---

*Built to make incident ownership, urgency and deadlines easier to manage.*
