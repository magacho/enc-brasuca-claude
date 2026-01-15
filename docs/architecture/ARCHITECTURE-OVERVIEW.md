# NanoLink MVP - Visão Geral da Arquitetura

**Projeto:** NanoLink - Serviço de Encurtamento de URLs
**Versão:** 1.0 (MVP)
**Data:** 2026-01-15
**Arquiteto:** @Architect

## Índice

1. [Visão Geral](#visão-geral)
2. [Decisões Arquiteturais (ADRs)](#decisões-arquiteturais-adrs)
3. [Diagramas](#diagramas)
4. [Stack Tecnológico](#stack-tecnológico)
5. [Requisitos Não-Funcionais](#requisitos-não-funcionais)

## Visão Geral

O NanoLink é um serviço de encurtamento de URLs desenvolvido como MVP (Minimum Viable Product) com foco em:
- **Simplicidade**: Arquitetura em camadas clássica
- **Performance**: Tempos de resposta < 200ms
- **Confiabilidade**: Disponibilidade > 99%
- **Manutenibilidade**: Código explícito, sem Lombok

### Capacidade Inicial (MVP)
- **1.000 URLs/dia**: Volume esperado inicial
- **10.000 URLs totais**: Banco de dados dimensionado para crescimento
- **100 requisições/segundo**: Throughput máximo esperado

## Decisões Arquiteturais (ADRs)

| ADR | Título | Status |
|-----|--------|--------|
| [ADR-001](ADR-001-code-generation-strategy.md) | Estratégia de Geração de Códigos Únicos | Accepted |
| [ADR-002](ADR-002-database-schema.md) | Schema do Banco de Dados PostgreSQL | Accepted |
| [ADR-003](ADR-003-package-structure.md) | Estrutura de Pacotes e Arquitetura em Camadas | Accepted |
| [ADR-004](ADR-004-api-contracts.md) | Contratos da API REST | Accepted |
| [ADR-005](ADR-005-url-shortening-algorithm.md) | Algoritmo de Encurtamento e Tratamento de Colisões | Accepted |
| [ADR-006](ADR-006-testing-strategy.md) | Estratégia de Testes e Cobertura de Código | Accepted |
| [ADR-007](ADR-007-database-migrations.md) | Database Migrations com Flyway | Accepted |

### Resumo das Decisões Principais

1. **Geração de Códigos**: Random Base62 (6 caracteres) com retry em colisão
2. **Banco de Dados**: PostgreSQL com tabela única `urls` e índices otimizados
3. **Arquitetura**: Layered Architecture (Controller → Service → Repository)
4. **API**: RESTful com redirecionamento 302 (temporário)

## Diagramas

### Arquitetura de Alto Nível

```mermaid
graph TB
    subgraph "External"
        Client[Client<br/>Browser/Mobile]
        Internet((Internet))
    end

    subgraph "Application Layer"
        LB[Load Balancer<br/>Future: Nginx/ALB]
        App[NanoLink API<br/>Spring Boot 3.x<br/>Java 21]
    end

    subgraph "Data Layer"
        DB[(PostgreSQL 16<br/>Primary Database)]
        Cache[Redis Cache<br/>Future Enhancement]
    end

    subgraph "Infrastructure"
        Docker[Docker Container<br/>Application Runtime]
        Monitor[Monitoring<br/>Actuator + Prometheus]
    end

    Client -->|HTTPS| Internet
    Internet -->|HTTP/HTTPS| LB
    LB -->|Load Balance| App
    App -->|JDBC| DB
    App -.->|Future| Cache
    Docker -->|Contains| App
    App -->|Metrics| Monitor

    style App fill:#e1f5ff
    style DB fill:#ffe1f5
    style Docker fill:#f0ffe1
    style Cache fill:#fff4e1,stroke-dasharray: 5 5
    style LB fill:#fff4e1,stroke-dasharray: 5 5
```

### Arquitetura em Camadas

```mermaid
graph TB
    subgraph "Presentation Layer"
        REST[REST Controllers]
        DTO[DTOs<br/>Request/Response]
    end

    subgraph "Business Layer"
        Service[Business Services]
        CodeGen[Code Generator]
        Validator[URL Validator]
    end

    subgraph "Persistence Layer"
        Repo[JPA Repositories]
        Entity[JPA Entities]
    end

    subgraph "Infrastructure Layer"
        DB[(PostgreSQL)]
        Config[Spring Configuration]
    end

    REST --> DTO
    REST --> Service
    Service --> CodeGen
    Service --> Validator
    Service --> Repo
    Repo --> Entity
    Repo --> DB
    Service --> Config
    Config --> DB

    style REST fill:#e1f5ff
    style Service fill:#fff4e1
    style Repo fill:#f0ffe1
    style DB fill:#ffe1f5
```

### Fluxo de Encurtamento de URL

```mermaid
sequenceDiagram
    actor User
    participant API as NanoLink API
    participant Service as UrlService
    participant CodeGen as CodeGenerator
    participant Repo as UrlRepository
    participant DB as PostgreSQL

    User->>API: POST /api/shorten<br/>{originalUrl}

    API->>API: Validate Request
    alt Invalid URL
        API-->>User: 400 Bad Request
    end

    API->>Service: shortenUrl(originalUrl)

    loop Max 3 attempts
        Service->>CodeGen: generate()
        CodeGen-->>Service: random 6-char code
        Service->>Repo: existsByCode(code)
        Repo->>DB: SELECT EXISTS
        DB-->>Repo: false
        Repo-->>Service: false
        Note over Service: Code is unique!
    end

    Service->>Repo: save(UrlEntity)
    Repo->>DB: INSERT INTO urls
    DB-->>Repo: UrlEntity (with ID)
    Repo-->>Service: UrlEntity

    Service->>Service: Build response
    Service-->>API: ShortenUrlResponse

    API-->>User: 201 Created<br/>Location: https://nano.link/abc123<br/>{code, shortUrl, originalUrl}
```

### Fluxo de Redirecionamento

```mermaid
sequenceDiagram
    actor User
    participant API as NanoLink API
    participant Service as UrlService
    participant Repo as UrlRepository
    participant DB as PostgreSQL

    User->>API: GET /abc123

    API->>Service: getOriginalUrlAndIncrementCount(code)

    Service->>Repo: findByCode(code)
    Repo->>DB: SELECT * FROM urls WHERE code='abc123'

    alt URL Not Found
        DB-->>Repo: null
        Repo-->>Service: Optional.empty()
        Service-->>API: throw UrlNotFoundException
        API-->>User: 404 Not Found
    else URL Found
        DB-->>Repo: UrlEntity
        Repo-->>Service: Optional<UrlEntity>

        Service->>Repo: incrementAccessCount(code)
        Repo->>DB: UPDATE urls SET access_count = access_count + 1,<br/>last_accessed_at = NOW()<br/>WHERE code='abc123'

        Service-->>API: originalUrl
        API-->>User: 302 Found<br/>Location: https://example.com/original

        Note over User: Browser follows redirect
        User->>User: Navigate to original URL
    end
```

### Modelo de Dados

```mermaid
erDiagram
    URLS {
        bigserial id PK "Primary Key"
        varchar code UK "Base62 code (6-20 chars)"
        text original_url "Original long URL"
        bigint access_count "Number of redirects"
        timestamp created_at "Creation timestamp"
        timestamp updated_at "Last update timestamp"
        timestamp last_accessed_at "Last redirect timestamp"
    }

    URLS ||--o{ ACCESS_LOGS : "future"

    ACCESS_LOGS {
        bigserial id PK
        bigint url_id FK "References urls.id"
        inet ip_address "Client IP"
        text user_agent "Client browser/app"
        timestamp accessed_at "Access timestamp"
    }

    style ACCESS_LOGS fill:#fff4e1,stroke-dasharray: 5 5
```

### Estrutura de Pacotes

```mermaid
graph LR
    subgraph "com.nanolink"
        Main[NanoLinkApplication.java]

        subgraph "controller"
            UrlCtrl[UrlController]
            HealthCtrl[HealthController]
        end

        subgraph "service"
            UrlSvc[UrlService]
            CodeGen[CodeGenerator]
            StatsSvc[StatsService]
        end

        subgraph "repository"
            UrlRepo[UrlRepository]
        end

        subgraph "entity"
            UrlEntity[UrlEntity]
        end

        subgraph "dto"
            Request[request/]
            Response[response/]
        end

        subgraph "exception"
            NotFound[UrlNotFoundException]
            CodeGen2[CodeGenerationException]
        end

        subgraph "config"
            WebCfg[WebConfig]
            SecCfg[SecurityConfig]
        end
    end

    Main --> controller
    controller --> service
    service --> repository
    repository --> entity
    controller --> dto
    service --> exception
    service --> config
```

## Stack Tecnológico

### Backend
- **Java 21**: LTS com Virtual Threads e Records
- **Spring Boot 3.2**: Framework principal
- **Spring Data JPA**: ORM e data access
- **Spring Validation**: Validação de DTOs
- **Spring Actuator**: Health checks e métricas

### Banco de Dados
- **PostgreSQL 16**: Banco relacional principal
- **Flyway**: Migrações de schema versionadas
- **HikariCP**: Connection pool

### Build & Dependências
- **Maven 3.9**: Gerenciamento de dependências
- **Maven Wrapper**: Garantir versão consistente

### Infraestrutura
- **Docker 24**: Containerização
- **Docker Compose**: Orquestração local
- **GitHub Actions**: CI/CD

### Qualidade & Testes
- **JUnit 5**: Framework de testes unitários
- **Mockito**: Mocking para testes
- **MockMvc**: Testes de controllers
- **Testcontainers**: Testes de integração com banco real

### Documentação
- **Springdoc OpenAPI**: Geração automática de Swagger
- **Mermaid**: Diagramas em Markdown

### Ferramentas de Desenvolvimento
- **IntelliJ IDEA**: IDE recomendada
- **Postman/Insomnia**: Testes manuais de API
- **pgAdmin/DBeaver**: Administração do PostgreSQL

## Requisitos Não-Funcionais

### Performance

| Métrica | Alvo | Medição |
|---------|------|---------|
| Latência P95 - Encurtamento | < 200ms | Spring Actuator Metrics |
| Latência P95 - Redirecionamento | < 100ms | Spring Actuator Metrics |
| Throughput - Encurtamento | > 100 req/s | Load testing (JMeter) |
| Throughput - Redirecionamento | > 500 req/s | Load testing (JMeter) |

### Disponibilidade
- **Uptime**: > 99% (< 87 minutos downtime/mês)
- **RTO** (Recovery Time Objective): < 15 minutos
- **RPO** (Recovery Point Objective): < 1 hora

### Escalabilidade
- **Vertical**: Até 4 vCPUs, 8GB RAM
- **Horizontal** (Futuro): Stateless design permite múltiplas instâncias
- **Database**: Suporta até 10M URLs sem degradação significativa

### Segurança
- **Validação de Input**: Todas as entradas validadas com Bean Validation
- **SQL Injection**: Protegido via JPA/JDBC prepared statements
- **CORS**: Configurado para permitir apenas domínios autorizados
- **Rate Limiting** (Futuro): Prevenção de abuse

### Observabilidade

#### Métricas (Spring Actuator + Micrometer)
```
/actuator/health        # Health checks
/actuator/metrics       # Métricas JVM e aplicação
/actuator/info          # Informações da aplicação
/actuator/prometheus    # Métricas formato Prometheus (futuro)
```

#### Logs (SLF4J + Logback)
```
Level: INFO (production), DEBUG (development)
Format: JSON structured logging (futuro)
Retention: 30 days
```

#### Métricas Customizadas
- `nanolink.code.generation.collisions`: Contador de colisões
- `nanolink.code.generation.duration`: Tempo de geração
- `nanolink.url.shorten.total`: Total de URLs encurtadas
- `nanolink.url.redirect.total`: Total de redirecionamentos

### Capacidade e Limites

| Recurso | Limite | Justificativa |
|---------|--------|---------------|
| Max URL Length | 2048 caracteres | RFC 7230 recommendation |
| Code Length | 6 caracteres | 56 bilhões de combinações |
| Max Code Retries | 3 tentativas | Balanceamento latência/confiabilidade |
| DB Connection Pool | 10 conexões | HikariCP default, suficiente para MVP |
| Request Timeout | 30 segundos | Prevenir requests pendurados |

## Deployment Architecture

### MVP - Single Container

```mermaid
graph TB
    subgraph "Docker Host"
        subgraph "App Container"
            App[NanoLink API<br/>Port 8080]
        end

        subgraph "DB Container"
            DB[(PostgreSQL<br/>Port 5432)]
        end

        App -->|JDBC| DB
    end

    Internet -->|Port 80/443| App
```

### Configuração Docker Compose

```yaml
services:
  nanolink-api:
    image: nanolink:1.0.0
    ports:
      - "8080:8080"
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/nanolink
    depends_on:
      - postgres
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:8080/actuator/health"]
      interval: 30s
      timeout: 10s
      retries: 3

  postgres:
    image: postgres:16-alpine
    ports:
      - "5432:5432"
    environment:
      POSTGRES_DB: nanolink
      POSTGRES_USER: nanolink
      POSTGRES_PASSWORD: ${DB_PASSWORD}
    volumes:
      - postgres_data:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U nanolink"]
      interval: 10s
      timeout: 5s
      retries: 5

volumes:
  postgres_data:
```

## CI/CD Pipeline

### GitHub Actions Workflow

```mermaid
graph LR
    A[Push to main] --> B[Run Tests]
    B --> C[Build JAR]
    C --> D[Build Docker Image]
    D --> E[Push to Registry]
    E --> F[Deploy to Production]

    B -->|Fail| G[Notify Team]

    style B fill:#fff4e1
    style D fill:#e1f5ff
    style F fill:#f0ffe1
    style G fill:#ffe1e1
```

### Pipeline Stages

1. **Test**: JUnit + Integration Tests
2. **Build**: Maven package
3. **Quality**: SonarQube análise (futuro)
4. **Docker**: Build e tag image
5. **Deploy**: Docker Compose up (MVP) / Kubernetes (futuro)

## Roadmap de Evolução

### Phase 1: MVP (Atual)
- [x] ADRs definidos
- [ ] Implementação básica
- [ ] Testes automatizados
- [ ] Docker e CI/CD
- [ ] Deploy inicial

### Phase 2: Observabilidade (Q2 2026)
- [ ] Prometheus + Grafana
- [ ] Distributed tracing (Zipkin)
- [ ] Centralized logging (ELK Stack)
- [ ] Alerting (PagerDuty)

### Phase 3: Escalabilidade (Q3 2026)
- [ ] Redis caching layer
- [ ] Read replicas (PostgreSQL)
- [ ] Horizontal scaling (Kubernetes)
- [ ] CDN para static assets

### Phase 4: Features Premium (Q4 2026)
- [ ] Analytics detalhados
- [ ] Custom domains
- [ ] QR code generation
- [ ] Link expiration
- [ ] User authentication

## Referências

- [Spring Boot Best Practices](https://spring.io/guides)
- [PostgreSQL Performance Tuning](https://www.postgresql.org/docs/current/performance-tips.html)
- [RESTful API Design](https://restfulapi.net/)
- [Twelve-Factor App](https://12factor.net/)

## Contribuidores

| Agente | Responsabilidade |
|--------|------------------|
| @Architect | Definição de arquitetura e ADRs |
| @Product | Requisitos de negócio e priorização |
| @DevOps | Infraestrutura e pipelines |
| @Dev | Implementação do código |
| @QA | Estratégia de testes e qualidade |

---
> *Generated by Claude Code - @Architect*
