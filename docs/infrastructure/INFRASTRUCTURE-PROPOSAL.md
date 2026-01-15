# NanoLink MVP - Infrastructure Proposal

**Project:** NanoLink - URL Shortener Service
**Version:** 1.0 (MVP)
**Date:** 2026-01-15
**Agent:** @DevOps
**Issue:** #10

## Table of Contents

1. [Executive Summary](#executive-summary)
2. [Architecture Analysis](#architecture-analysis)
3. [Proposed Infrastructure Stack](#proposed-infrastructure-stack)
4. [Environment Specifications](#environment-specifications)
5. [Infrastructure Diagrams](#infrastructure-diagrams)
6. [Resource Requirements](#resource-requirements)
7. [Security Considerations](#security-considerations)
8. [Cost Estimation](#cost-estimation)
9. [Evolution Roadmap](#evolution-roadmap)
10. [Next Steps](#next-steps)

## Executive Summary

### Recommendation: Container-First MVP Approach

Based on the architectural analysis of NanoLink MVP, we recommend a **Docker-based container infrastructure** with the following key characteristics:

- **Approach:** Container-first with Docker Compose for local development and MVP deployment
- **Complexity:** Low to Moderate (suitable for MVP)
- **Scalability:** Vertical scaling initially, horizontal-ready architecture
- **Cost:** Minimal for development, $30-50/month for production MVP
- **Time to Deploy:** 1-2 days for complete setup

### Key Infrastructure Components

| Component | Technology | Justification |
|-----------|-----------|---------------|
| **Application Container** | Docker + OpenJDK 21 Alpine | Lightweight, secure, official image |
| **Database** | PostgreSQL 16 Alpine | Defined in architecture, ACID compliance |
| **Orchestration** | Docker Compose | Simple, sufficient for MVP, easy local dev |
| **CI/CD** | GitHub Actions | Native integration, free for public repos |
| **Reverse Proxy** | Nginx (optional) | Future load balancing and SSL termination |
| **Monitoring** | Spring Actuator | Built-in, Prometheus-ready |

## Architecture Analysis

### Current Architecture Review

From the `ARCHITECTURE-OVERVIEW.md` and ADR documents, NanoLink presents:

**Application Characteristics:**
- **Type:** Web API (REST)
- **Pattern:** Layered Architecture (Controller → Service → Repository)
- **Expected Load:** Low to Medium (1,000 URLs/day, 100 req/s)
- **Complexity:** Simple monolithic application
- **State:** Stateless application (state in PostgreSQL)

**Performance Requirements:**
- Latency P95 < 200ms (shorten), < 100ms (redirect)
- Throughput > 100 req/s
- Database connections: 10 connections (HikariCP)
- Uptime: > 99% (7.2 hours downtime/year max)

**Database Requirements:**
- Single table `urls` with 3 indexes
- ACID transactions for data integrity
- Connection pooling (HikariCP)
- Capacity: 10M URLs without degradation

### Infrastructure Needs Assessment

```mermaid
graph TB
    subgraph "Assessed Needs"
        A[Stateless App<br/>Easy Horizontal Scaling] -->|Requires| B[Container Runtime]
        C[PostgreSQL Database<br/>ACID + Indexes] -->|Requires| D[Persistent Storage]
        E[CI/CD Automation<br/>GitHub Actions] -->|Requires| F[Docker Registry]
        G[Health Checks<br/>Spring Actuator] -->|Requires| H[Monitoring Setup]
        I[MVP Simplicity<br/>Fast Iteration] -->|Requires| J[Docker Compose]
    end

    subgraph "Solution"
        B --> K[Docker Engine]
        D --> L[Docker Volumes]
        F --> M[GitHub Container Registry]
        H --> N[Prometheus Metrics]
        J --> O[Local + Production]
    end

    style A fill:#e1f5ff
    style C fill:#ffe1f5
    style E fill:#f0ffe1
    style G fill:#fff4e1
    style I fill:#ffe1e1
```

## Proposed Infrastructure Stack

### 1. Runtime Environment

#### Application Container Specification

**Base Image:** `eclipse-temurin:21-jre-alpine`
- **Size:** ~180MB (vs ~450MB for full JDK)
- **Security:** Regular security updates, minimal attack surface
- **Performance:** Alpine Linux, optimized for containers
- **Compatibility:** Official Eclipse Temurin builds (AdoptOpenJDK successor)

**Multi-Stage Build Strategy:**
```dockerfile
# Build stage: maven:3.9-eclipse-temurin-21
# Runtime stage: eclipse-temurin:21-jre-alpine
```

**Container Runtime:**
- **User:** Non-root user (`appuser`)
- **Exposed Ports:** 8080 (application), 8081 (management - optional)
- **Health Check:** `curl -f http://localhost:8080/actuator/health`
- **Restart Policy:** `unless-stopped`

#### Database Container Specification

**Image:** `postgres:16-alpine`
- **Size:** ~240MB
- **Version:** PostgreSQL 16 (latest stable LTS)
- **Extensions:** None required for MVP

**Configuration:**
- **Port:** 5432 (internal), exposed for dev only
- **Volume:** Named volume `postgres_data` for persistence
- **Health Check:** `pg_isready -U nanolink`
- **Backup Strategy:** Volume snapshots + SQL dumps

### 2. Networking Architecture

```mermaid
graph LR
    subgraph "External Network"
        Internet([Internet])
    end

    subgraph "Docker Host"
        subgraph "Bridge Network: nanolink-network"
            App[nanolink-api<br/>:8080]
            DB[(postgres<br/>:5432)]
        end

        Port80[Host Port 8080] -.->|Port Mapping| App
        App -->|JDBC Connection| DB
    end

    Internet -->|HTTP/HTTPS| Port80

    style App fill:#e1f5ff
    style DB fill:#ffe1f5
```

**Network Configuration:**
- **Type:** Custom bridge network (`nanolink-network`)
- **DNS:** Automatic service discovery (app → `postgres:5432`)
- **Isolation:** Containers communicate only within network
- **Port Exposure:**
  - Development: Both ports exposed
  - Production: Only application port exposed

### 3. Data Persistence Strategy

```mermaid
graph TB
    subgraph "Docker Volumes"
        V1[postgres_data<br/>Named Volume]
        V2[logs_data<br/>Bind Mount - Optional]
    end

    subgraph "Container Mounts"
        DB[(PostgreSQL Container)]
        App[Application Container]
    end

    subgraph "Host Filesystem"
        Backup[/backup/postgres<br/>SQL Dumps]
        Logs[/var/log/nanolink<br/>Application Logs]
    end

    V1 -->|Mount| DB
    DB -.->|pg_dump| Backup
    V2 -.->|Mount| App
    App -.->|Write| Logs

    style V1 fill:#ffe1f5
    style DB fill:#ffe1f5
    style Backup fill:#f0ffe1
```

**Volume Strategy:**

| Volume | Type | Purpose | Backup Strategy |
|--------|------|---------|-----------------|
| `postgres_data` | Named Volume | PostgreSQL data directory | Daily automated dumps + volume snapshots |
| `logs_data` | Bind Mount (Optional) | Application logs | Log rotation, 30-day retention |

**Backup Configuration:**
```bash
# Daily backup script (to be added)
pg_dump -U nanolink nanolink > backup_$(date +%Y%m%d).sql
```

### 4. Environment Variables

**Secrets Management:**
- Development: `.env` file (git-ignored)
- Production: Docker secrets or environment injection

**Required Variables:**

```env
# Database Configuration
POSTGRES_DB=nanolink
POSTGRES_USER=nanolink
POSTGRES_PASSWORD=<strong-password>

# Application Configuration
SPRING_PROFILES_ACTIVE=prod
SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/nanolink
SPRING_DATASOURCE_USERNAME=${POSTGRES_USER}
SPRING_DATASOURCE_PASSWORD=${POSTGRES_PASSWORD}

# Server Configuration
SERVER_PORT=8080
MANAGEMENT_SERVER_PORT=8081

# Application Settings
NANOLINK_BASE_URL=https://nano.link
NANOLINK_CODE_LENGTH=6
NANOLINK_CODE_MAX_RETRIES=3
```

## Environment Specifications

### Development Environment

**Purpose:** Local development and testing

```yaml
# docker-compose.dev.yml
services:
  nanolink-api:
    build:
      context: .
      dockerfile: Dockerfile
      target: development
    ports:
      - "8080:8080"
      - "8081:8081"  # Management port exposed
      - "5005:5005"  # Debug port
    environment:
      SPRING_PROFILES_ACTIVE: dev
      JAVA_TOOL_OPTIONS: "-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=*:5005"
    volumes:
      - ./target:/app/target  # Hot reload
    depends_on:
      postgres:
        condition: service_healthy
    networks:
      - nanolink-network

  postgres:
    image: postgres:16-alpine
    ports:
      - "5432:5432"  # Exposed for pgAdmin/DBeaver
    environment:
      POSTGRES_DB: nanolink_dev
      POSTGRES_USER: dev
      POSTGRES_PASSWORD: dev123
    volumes:
      - postgres_dev_data:/var/lib/postgresql/data
      - ./scripts/init-db.sql:/docker-entrypoint-initdb.d/init.sql
    networks:
      - nanolink-network
```

**Resources:**
- **CPU:** 0.5 cores
- **Memory:** 512MB (app) + 256MB (db)
- **Storage:** 1GB

### Staging Environment

**Purpose:** Pre-production testing and validation

```yaml
# docker-compose.staging.yml
services:
  nanolink-api:
    image: ghcr.io/magacho/nanolink:${VERSION:-latest}
    ports:
      - "8080:8080"
    environment:
      SPRING_PROFILES_ACTIVE: staging
    env_file:
      - .env.staging
    depends_on:
      postgres:
        condition: service_healthy
    networks:
      - nanolink-network
    restart: unless-stopped
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:8080/actuator/health"]
      interval: 30s
      timeout: 10s
      retries: 3
      start_period: 60s

  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: nanolink_staging
      POSTGRES_USER: ${DB_USER}
      POSTGRES_PASSWORD: ${DB_PASSWORD}
    volumes:
      - postgres_staging_data:/var/lib/postgresql/data
    networks:
      - nanolink-network
    restart: unless-stopped
```

**Resources:**
- **CPU:** 1 core
- **Memory:** 1GB (app) + 512MB (db)
- **Storage:** 10GB
- **Data:** Copy of production data (anonymized)

### Production Environment

**Purpose:** Live production system

```yaml
# docker-compose.prod.yml
services:
  nanolink-api:
    image: ghcr.io/magacho/nanolink:${VERSION}
    ports:
      - "8080:8080"
    environment:
      SPRING_PROFILES_ACTIVE: prod
      JAVA_OPTS: "-Xms512m -Xmx1024m -XX:+UseG1GC"
    env_file:
      - .env.prod
    depends_on:
      postgres:
        condition: service_healthy
    networks:
      - nanolink-network
    restart: always
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:8080/actuator/health"]
      interval: 30s
      timeout: 10s
      retries: 5
      start_period: 90s
    deploy:
      resources:
        limits:
          cpus: '2'
          memory: 2G
        reservations:
          cpus: '1'
          memory: 1G

  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: nanolink
      POSTGRES_USER: ${DB_USER}
      POSTGRES_PASSWORD: ${DB_PASSWORD}
      POSTGRES_MAX_CONNECTIONS: 100
      POSTGRES_SHARED_BUFFERS: 256MB
    volumes:
      - postgres_prod_data:/var/lib/postgresql/data
      - ./backup:/backup
    networks:
      - nanolink-network
    restart: always
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${DB_USER}"]
      interval: 10s
      timeout: 5s
      retries: 5
    deploy:
      resources:
        limits:
          cpus: '1'
          memory: 1G
        reservations:
          cpus: '0.5'
          memory: 512M

  # Future: Nginx reverse proxy
  # nginx:
  #   image: nginx:alpine
  #   ports:
  #     - "80:80"
  #     - "443:443"
  #   volumes:
  #     - ./nginx/nginx.conf:/etc/nginx/nginx.conf
  #     - ./nginx/ssl:/etc/nginx/ssl
```

**Resources:**
- **CPU:** 2 cores (app) + 1 core (db)
- **Memory:** 2GB (app) + 1GB (db)
- **Storage:** 50GB (scalable to 500GB)

## Infrastructure Diagrams

### Overall Infrastructure Architecture

```mermaid
graph TB
    subgraph "External"
        Users[Users<br/>Web Browsers]
        GitHub[GitHub Actions<br/>CI/CD]
    end

    subgraph "Production Host"
        subgraph "Docker Engine"
            subgraph "nanolink-network"
                App[NanoLink API<br/>Container<br/>Port 8080]
                DB[(PostgreSQL 16<br/>Container<br/>Port 5432)]
            end

            V1[postgres_data<br/>Volume]
        end

        Firewall[Host Firewall<br/>iptables]
    end

    subgraph "GitHub Container Registry"
        Registry[ghcr.io/magacho/nanolink<br/>Docker Images]
    end

    subgraph "Monitoring - Future"
        Prometheus[Prometheus<br/>Metrics]
        Grafana[Grafana<br/>Dashboards]
    end

    Users -->|HTTPS| Firewall
    Firewall -->|Port 8080| App
    App -->|JDBC| DB
    DB -->|Mount| V1

    GitHub -->|Build & Push| Registry
    Registry -->|Pull Image| App

    App -.->|/actuator/prometheus| Prometheus
    Prometheus -.->|Query| Grafana

    style App fill:#e1f5ff
    style DB fill:#ffe1f5
    style Registry fill:#f0ffe1
    style Prometheus fill:#fff4e1,stroke-dasharray: 5 5
    style Grafana fill:#fff4e1,stroke-dasharray: 5 5
```

### Deployment Flow

```mermaid
sequenceDiagram
    actor Dev as Developer
    participant Git as GitHub
    participant GHA as GitHub Actions
    participant GCR as GitHub Container Registry
    participant Prod as Production Server
    participant Docker as Docker Engine

    Dev->>Git: git push to main
    Git->>GHA: Trigger CI/CD workflow

    GHA->>GHA: Run tests (JUnit + Integration)

    alt Tests Pass
        GHA->>GHA: Build JAR with Maven
        GHA->>GHA: Build Docker Image
        GHA->>GCR: Push image with tag
        GHA->>Prod: SSH to production
        Prod->>Docker: docker-compose pull
        Docker->>GCR: Pull new image
        Prod->>Docker: docker-compose up -d
        Docker->>Docker: Rolling update
        Docker->>Prod: Health check
        Prod-->>GHA: Deployment success
        GHA-->>Dev: Notification (Success)
    else Tests Fail
        GHA-->>Dev: Notification (Failure)
    end
```

### Container Architecture

```mermaid
graph TB
    subgraph "Application Container"
        subgraph "JVM Process"
            Spring[Spring Boot 3.2<br/>Embedded Tomcat]
            Actuator[Spring Actuator<br/>Health & Metrics]
        end

        subgraph "Application Layers"
            Controller[Controllers<br/>REST API]
            Service[Services<br/>Business Logic]
            Repository[Repositories<br/>Data Access]
        end

        Spring --> Controller
        Controller --> Service
        Service --> Repository
    end

    subgraph "Database Container"
        PG[PostgreSQL 16]
        Data[(Data Files<br/>/var/lib/postgresql/data)]
    end

    Repository -->|JDBC Connection<br/>HikariCP Pool| PG
    PG --> Data

    External[External Requests] -->|HTTP :8080| Spring
    Monitor[Monitoring] -.->|HTTP :8080/actuator| Actuator

    style Spring fill:#e1f5ff
    style PG fill:#ffe1f5
    style Data fill:#ffe1f5
```

## Resource Requirements

### Compute Resources

| Environment | vCPU | RAM | Storage | Network |
|-------------|------|-----|---------|---------|
| **Development** | 0.5-1 | 768 MB | 1 GB | Unlimited |
| **Staging** | 1-2 | 1.5 GB | 10 GB | 100 Mbps |
| **Production MVP** | 2-4 | 3 GB | 50 GB | 1 Gbps |
| **Production Growth** | 4-8 | 8 GB | 200 GB | 1 Gbps |

### Storage Breakdown

**Application Container:**
- Docker Image: ~200 MB
- Logs: ~10 MB/day (3 GB/year with rotation)

**Database:**
- Base PostgreSQL: ~240 MB
- Data (1M URLs): ~150 MB
- Indexes: ~50 MB
- WAL/Logs: ~100 MB
- **Total for 1M URLs:** ~540 MB

**Growth Projection:**
- 10M URLs: ~6 GB
- 50M URLs: ~30 GB
- 100M URLs: ~60 GB

### Network Bandwidth

**Expected Traffic (MVP):**
- **Inbound:**
  - 1,000 URLs/day × 1 KB = 1 MB/day
  - Redirects: 10,000/day × 0.5 KB = 5 MB/day
  - **Total:** ~6 MB/day = ~180 MB/month

**Peak Load:**
- 100 req/s × 1 KB = 100 KB/s = 0.8 Mbps
- Well within 100 Mbps network capacity

## Security Considerations

### Container Security

**Best Practices Implemented:**

1. **Non-Root User**
   - Application runs as `appuser` (UID 1001)
   - Database runs as `postgres` user
   - Prevents privilege escalation attacks

2. **Minimal Base Images**
   - Alpine Linux for smallest attack surface
   - Only required packages installed
   - Regular security updates via image rebuilds

3. **Read-Only Filesystem** (Future)
   ```yaml
   security_opt:
     - no-new-privileges:true
   read_only: true
   tmpfs:
     - /tmp
     - /app/logs
   ```

4. **Resource Limits**
   - CPU and memory limits prevent DoS
   - Prevents single container consuming all resources

5. **Network Isolation**
   - Custom bridge network
   - No direct external access to database
   - Firewall rules on host

### Application Security

**Implemented in Spring Boot:**

1. **Input Validation**
   - Bean Validation on all DTOs
   - URL format validation
   - Maximum length constraints

2. **SQL Injection Prevention**
   - JPA with parameterized queries
   - No raw SQL in application code

3. **CORS Configuration**
   ```java
   @Configuration
   public class WebConfig implements WebMvcConfigurer {
       @Override
       public void addCorsMappings(CorsRegistry registry) {
           registry.addMapping("/**")
               .allowedOrigins("https://nano.link")
               .allowedMethods("GET", "POST");
       }
   }
   ```

4. **Rate Limiting** (Future)
   - Bucket4j or Redis-based rate limiter
   - Per-IP rate limits

### Secrets Management

**Development:**
```bash
# .env (git-ignored)
POSTGRES_PASSWORD=dev_password_123
```

**Production:**
```bash
# Option 1: Environment variables (Docker secrets)
docker secret create db_password password.txt

# Option 2: External secrets manager (future)
# - AWS Secrets Manager
# - HashiCorp Vault
# - Azure Key Vault
```

### Network Security

**Firewall Rules:**
```bash
# Allow only HTTPS from internet
iptables -A INPUT -p tcp --dport 443 -j ACCEPT

# Allow HTTP for testing (remove in production)
iptables -A INPUT -p tcp --dport 8080 -j ACCEPT

# Block direct database access
iptables -A INPUT -p tcp --dport 5432 -j DROP

# Allow SSH only from specific IPs
iptables -A INPUT -p tcp --dport 22 -s <admin-ip> -j ACCEPT
```

### Backup Security

1. **Encrypted Backups**
   ```bash
   pg_dump | gpg --encrypt > backup_encrypted.sql.gpg
   ```

2. **Off-Site Storage**
   - AWS S3 with versioning
   - 30-day retention policy

3. **Regular Testing**
   - Monthly restore tests
   - Documented recovery procedures

### Compliance Considerations

**GDPR/Privacy:**
- No PII collected in MVP
- IP addresses not logged (future analytics will need consent)
- Right to deletion: Implement soft delete in future

**Audit Trail:**
- All container logs retained 30 days
- Database audit log (future)
- Access logs for security monitoring

## Cost Estimation

### Development Environment

**Local Development (Free):**
- Docker Desktop: Free for personal/small business
- GitHub: Free for public repositories
- Tools: Free (Maven, JDK, VS Code)

**Total:** $0/month

### Staging Environment

**Cloud Hosting Options:**

| Provider | Service | Specs | Cost/Month |
|----------|---------|-------|------------|
| **DigitalOcean** | Basic Droplet | 2 vCPU, 2GB RAM | $18 |
| **AWS Lightsail** | Virtual Server | 1 vCPU, 2GB RAM | $10 |
| **Hetzner** | Cloud Server | 2 vCPU, 2GB RAM | €5 (~$6) |

**Additional Costs:**
- Backups: $2-5/month
- Bandwidth: Included (1TB+)

**Total:** $10-25/month

### Production Environment (MVP)

**Recommended: DigitalOcean**

| Resource | Specification | Cost/Month |
|----------|---------------|------------|
| **Droplet** | 2 vCPU, 4GB RAM, 80GB SSD | $24 |
| **Backups** | Weekly automated backups | $4.80 (20%) |
| **Block Storage** | 50GB additional (if needed) | $5 |
| **Bandwidth** | 4TB included | $0 |
| **Monitoring** | DigitalOcean Monitoring | $0 (free) |
| **Domain** | nano.link (if purchased) | $12/year (~$1/month) |
| **SSL Certificate** | Let's Encrypt | $0 (free) |

**Total MVP:** ~$35/month

**Alternative: AWS Free Tier (First Year):**
- EC2 t2.micro: 750 hours/month (free)
- RDS PostgreSQL: Not free
- Docker on EC2: Free tier eligible

**Total with AWS:** $10-15/month (database only)

### Production Environment (Growth Phase)

**After MVP Success (1M+ URLs, 1000+ req/s):**

| Resource | Specification | Cost/Month |
|----------|---------------|------------|
| **Droplet** | 4 vCPU, 8GB RAM, 160GB SSD | $48 |
| **Managed PostgreSQL** | 2 vCPU, 4GB RAM, 60GB | $60 |
| **Load Balancer** | For horizontal scaling | $12 |
| **Spaces (S3)** | Backup storage 250GB | $5 |
| **CDN** | DigitalOcean CDN | $0.01/GB |

**Total Growth:** ~$130/month

### Cost Comparison

```mermaid
graph LR
    A[Development<br/>$0/month] -->|Launch MVP| B[Staging<br/>$10-25/month]
    B -->|Deploy| C[Production MVP<br/>$35/month]
    C -->|Scale| D[Production Growth<br/>$130/month]

    style A fill:#f0ffe1
    style B fill:#fff4e1
    style C fill:#e1f5ff
    style D fill:#ffe1f5
```

### Annual Cost Projection

**Year 1 (MVP):**
- Months 1-3: Development ($0)
- Months 4-6: Staging + MVP ($35)
- Months 7-12: Production MVP ($35)
- **Total Year 1:** ~$315

**Year 2 (Growth):**
- Assuming growth to paid tier at month 18
- **Total Year 2:** $1,560

## Evolution Roadmap

### Phase 1: MVP Launch (Current)

**Timeline:** Months 1-2

**Infrastructure:**
- Single Docker host
- Docker Compose orchestration
- Basic monitoring (Spring Actuator)
- Manual deployment (improved by GitHub Actions)

**Components:**
- Application container (1 instance)
- PostgreSQL container
- Shared bridge network

**Capabilities:**
- 100 req/s throughput
- 99% uptime
- 10M URL capacity

**Deployment:**
```bash
docker-compose -f docker-compose.prod.yml up -d
```

### Phase 2: Observability Enhancement (Months 3-4)

**New Components:**
- Prometheus for metrics collection
- Grafana for visualization
- Loki for log aggregation (optional)

**Infrastructure Changes:**
```yaml
services:
  prometheus:
    image: prom/prometheus:latest
    volumes:
      - ./prometheus.yml:/etc/prometheus/prometheus.yml
      - prometheus_data:/prometheus
    ports:
      - "9090:9090"

  grafana:
    image: grafana/grafana:latest
    ports:
      - "3000:3000"
    environment:
      - GF_SECURITY_ADMIN_PASSWORD=${GRAFANA_PASSWORD}
    volumes:
      - grafana_data:/var/lib/grafana
```

**Benefits:**
- Real-time metrics dashboards
- Alerting on critical issues
- Historical performance data

### Phase 3: Caching Layer (Months 5-6)

**New Component:**
- Redis for caching frequently accessed URLs

**Architecture Change:**
```mermaid
graph LR
    Client --> API
    API --> Redis{Redis Cache}
    Redis -->|Cache Miss| Service
    Service --> PostgreSQL
    Redis -->|Cache Hit| API

    style Redis fill:#fff4e1
```

**Benefits:**
- Reduced database load
- Faster redirect responses (< 10ms)
- Support for 1000+ req/s

**Implementation:**
```yaml
services:
  redis:
    image: redis:7-alpine
    ports:
      - "6379:6379"
    volumes:
      - redis_data:/data
    command: redis-server --appendonly yes
```

### Phase 4: Horizontal Scaling (Months 7-9)

**Orchestration Migration:**
- Move from Docker Compose to Kubernetes or Docker Swarm
- Implement load balancing

**Architecture Change:**
```mermaid
graph TB
    Internet --> LB[Load Balancer<br/>Nginx/HAProxy]
    LB --> App1[API Instance 1]
    LB --> App2[API Instance 2]
    LB --> App3[API Instance 3]

    App1 --> Redis[(Redis Cluster)]
    App2 --> Redis
    App3 --> Redis

    App1 --> PG[(PostgreSQL<br/>Primary)]
    App2 --> PG
    App3 --> PG

    PG --> PG2[(PostgreSQL<br/>Read Replica)]

    style LB fill:#f0ffe1
    style Redis fill:#fff4e1
    style PG fill:#ffe1f5
```

**Capabilities:**
- 5000+ req/s throughput
- 99.9% uptime
- Auto-scaling based on load

### Phase 5: Multi-Region (Months 10-12)

**For Global Scale:**
- Multi-region deployment
- GeoDNS routing
- Database replication across regions

**Not needed for MVP, but architecture should not prevent this**

## Next Steps

### Immediate Actions (Week 1)

1. **Create Infrastructure Files** - Run `/env docker` command to generate:
   - [ ] `Dockerfile` (multi-stage build)
   - [ ] `docker-compose.yml` (base configuration)
   - [ ] `docker-compose.dev.yml` (development overrides)
   - [ ] `docker-compose.prod.yml` (production configuration)
   - [ ] `.dockerignore` (exclude unnecessary files)
   - [ ] `.env.example` (template for environment variables)

2. **Create CI/CD Pipeline** - Run `/pipeline full` to generate:
   - [ ] `.github/workflows/ci.yml` (test and build)
   - [ ] `.github/workflows/cd.yml` (deploy)
   - [ ] `.github/workflows/docker-build.yml` (container build)

3. **Documentation**:
   - [ ] `docs/infrastructure/DEPLOYMENT.md` (deployment procedures)
   - [ ] `docs/infrastructure/TROUBLESHOOTING.md` (common issues)
   - [ ] `README.md` update with Docker instructions

### Configuration Files to Create

#### File: `Dockerfile`
Multi-stage Docker build for optimized images.

#### File: `docker-compose.yml`
Base configuration shared across environments.

#### File: `docker-compose.dev.yml`
Development-specific overrides (debug ports, hot reload).

#### File: `docker-compose.prod.yml`
Production configuration (resource limits, health checks).

#### File: `.env.example`
Template for environment variables.

#### File: `.dockerignore`
Exclude files from Docker build context.

#### File: `.github/workflows/ci-cd.yml`
Complete CI/CD pipeline for automated deployment.

#### File: `scripts/backup.sh`
Automated database backup script.

#### File: `scripts/restore.sh`
Database restore procedure.

#### File: `nginx/nginx.conf` (Future)
Reverse proxy configuration.

### Validation Steps

**After Infrastructure Setup:**

1. **Local Build Test**
   ```bash
   docker-compose -f docker-compose.dev.yml up --build
   curl http://localhost:8080/actuator/health
   ```

2. **Integration Test**
   ```bash
   # Run integration tests against Docker environment
   mvn verify -P integration-tests
   ```

3. **Performance Baseline**
   ```bash
   # Simple load test
   ab -n 1000 -c 10 http://localhost:8080/actuator/health
   ```

4. **Production Deployment Test**
   ```bash
   # Deploy to staging first
   docker-compose -f docker-compose.prod.yml up -d
   # Verify health
   curl https://staging.nano.link/actuator/health
   ```

### Success Criteria

The infrastructure setup will be considered complete when:

- [ ] All Docker containers build successfully
- [ ] Application starts and passes health checks
- [ ] Database schema is created via Flyway migrations
- [ ] Integration tests pass in Docker environment
- [ ] CI/CD pipeline successfully builds and pushes images
- [ ] Production deployment completes without errors
- [ ] Monitoring endpoints are accessible
- [ ] Backup script runs successfully
- [ ] Documentation is complete and accurate

### Timeline

| Week | Tasks | Owner |
|------|-------|-------|
| **Week 1** | Create infrastructure files, test locally | @DevOps |
| **Week 2** | Set up CI/CD pipeline, first deployment to staging | @DevOps + @Dev |
| **Week 3** | Production deployment, monitoring setup | @DevOps |
| **Week 4** | Documentation, training, handoff | @DevOps |

## Conclusion

This infrastructure proposal provides a **simple, scalable, and cost-effective** foundation for the NanoLink MVP. The container-first approach with Docker Compose offers:

**Strengths:**
- Quick setup and deployment (< 1 day)
- Minimal cost ($35/month for production)
- Easy local development experience
- Clear path to scale (Kubernetes, multi-region)
- Industry-standard tools and practices

**Risks & Mitigations:**
- **Single point of failure:** Mitigated by health checks, restart policies, and fast recovery
- **Manual scaling:** Acceptable for MVP, automated scaling in Phase 4
- **No built-in redundancy:** Addressed with backups and clear restore procedures

**Recommendation:** Proceed with Docker Compose infrastructure for MVP, with clear evolution path to Kubernetes when traffic demands it.

## References

- [Docker Best Practices](https://docs.docker.com/develop/dev-best-practices/)
- [Spring Boot Docker Guide](https://spring.io/guides/topicals/spring-boot-docker/)
- [PostgreSQL Container Best Practices](https://github.com/docker-library/docs/blob/master/postgres/README.md)
- [Twelve-Factor App](https://12factor.net/)
- [OWASP Container Security](https://cheatsheetseries.owasp.org/cheatsheets/Docker_Security_Cheat_Sheet.html)

## Appendix

### Glossary

- **MVP:** Minimum Viable Product
- **RTO:** Recovery Time Objective (time to restore service)
- **RPO:** Recovery Point Objective (acceptable data loss)
- **ACID:** Atomicity, Consistency, Isolation, Durability
- **vCPU:** Virtual CPU core
- **P95:** 95th percentile (95% of requests faster than this)

### Related Issues

- Issue #10: Define Infrastructure Stack for NanoLink MVP

### Approval

This proposal requires review and approval from:
- [ ] @Architect - Architecture alignment
- [ ] @Dev - Development workflow compatibility
- [ ] @Product - Cost and timeline acceptance

---
> *Generated by Claude Code - @DevOps*
