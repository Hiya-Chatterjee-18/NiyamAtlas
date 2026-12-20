# 🧭 NiyamAtlas: Smart Incident Management & SLA Intelligence Platform

![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2-brightgreen?logo=springboot)
![MySQL](https://img.shields.io/badge/MySQL-8.4-blue?logo=mysql)
![Redis](https://img.shields.io/badge/Redis-7-red?logo=redis)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker)
![Frontend](https://img.shields.io/badge/Frontend-Vercel-black?logo=vercel)

**NiyamAtlas** is a Smart Incident Management and Analytics Platform designed to help IT and support teams report, prioritize, assign and resolve incidents efficiently. It combines automated rule-based prioritization, SLA monitoring, duplicate detection and role-based access control to improve incident visibility and accountability.

*Niyam means rule or order, while Atlas represents a map — every incident has an owner, a priority and a deadline.*

**🌐 Live Frontend:** [NiyamAtlas](https://niyamatlas-frontend.vercel.app/)  
**💻 Repository:** [GitHub – NiyamAtlas](https://github.com/Hiya-Chatterjee-18/NiyamAtlas)

---

## 🌟 Key Features

1. **🚨 Intelligent Incident Prioritization**
   - Automatically classifies incidents into Low, Medium, High and Critical priorities.
   - Calculates priority using reported impact, urgency and high-risk keywords.
   - Uses a rule-based scoring engine to support consistent incident triage.

2. **⏱️ Automated SLA Management & Monitoring**
   - Assigns first-response and resolution deadlines based on incident priority.
   - Monitors overdue incidents through a scheduled background task.
   - Tracks SLA compliance and identifies breached deadlines.

3. **🔍 Duplicate Incident Detection**
   - Compares newly reported incidents with existing active incidents.
   - Uses Jaccard similarity to identify potentially duplicated reports.
   - Links likely duplicates to their original incident for easier investigation.

4. **📋 Priority-Based Agent Work Queue**
   - Organizes active incidents using Java's `PriorityQueue` data structure.
   - Prioritizes Critical and High incidents, followed by the earliest resolution deadlines.
   - Helps agents focus on the most urgent unresolved work.

5. **🔐 Role-Based Authentication & Authorization**
   - Implements JWT-based authentication and Spring Security.
   - Supports three user roles: Employee, Agent and Admin.
   - Uses BCrypt password hashing, token revocation and login-attempt protection.
   - Enforces role-specific access permissions on backend endpoints.

6. **📊 Analytics & Performance Dashboard**
   - Displays incident distribution by status and priority.
   - Tracks SLA compliance, average resolution time and agent workload.
   - Provides a seven-day incident trend for operational visibility.
   - Uses Redis caching to improve repeated analytics requests.

7. **📚 Knowledge Base & Incident History**
   - Provides searchable support articles.
   - Maintains incident comments and audit history.
   - Allows agents and administrators to manage knowledge-base content.

---

## 🏗️ System Architecture

```mermaid
graph TD
    A[Employee / Agent / Admin] --> B[Frontend: HTML, CSS, JavaScript]

    B -->|HTTP Requests / JSON| C[Spring Boot REST API]

    C --> D[Spring Security + JWT Authentication]

    D --> E[Controller Layer]

    E --> F[Service Layer]

    F --> G[Incident Management]
    F --> H[Priority Engine]
    F --> I[Duplicate Detector]
    F --> J[SLA Monitor]
    F --> K[Analytics Service]

    G --> L[Spring Data JPA / Hibernate]
    H --> L
    I --> L
    J --> L
    K --> L

    L --> M[(MySQL Database)]

    F <--> N[(Redis Cache & Security Store)]

    J --> O[Scheduled Background Processing]
