# Documentação de Arquitetura - NanoLink MVP

Este diretório contém todas as decisões arquiteturais (ADRs) e documentação técnica do projeto NanoLink.

## Índice de Documentação

### Visão Geral
- [ARCHITECTURE-OVERVIEW.md](ARCHITECTURE-OVERVIEW.md) - Visão completa da arquitetura do sistema
- [DOMAIN-MODEL.md](DOMAIN-MODEL.md) - Modelo de domínio, entidades e regras de negócio

### Architecture Decision Records (ADRs)

| ADR | Título | Status | Decisão Principal |
|-----|--------|--------|-------------------|
| [ADR-001](ADR-001-code-generation-strategy.md) | Estratégia de Geração de Códigos Únicos | Accepted | Random Base62 com retry em colisão |
| [ADR-002](ADR-002-database-schema.md) | Schema do Banco de Dados PostgreSQL | Accepted | Tabela única `urls` com índices otimizados |
| [ADR-003](ADR-003-package-structure.md) | Estrutura de Pacotes e Arquitetura em Camadas | Accepted | Layered Architecture (Controller → Service → Repository) |
| [ADR-004](ADR-004-api-contracts.md) | Contratos da API REST | Accepted | RESTful com redirecionamento 302 |
| [ADR-005](ADR-005-url-shortening-algorithm.md) | Algoritmo de Encurtamento e Tratamento de Colisões | Accepted | Random Base62 com retry exponencial e monitoramento |
| [ADR-006](ADR-006-testing-strategy.md) | Estratégia de Testes e Cobertura de Código | Accepted | Pirâmide de testes com 80% cobertura mínima |
| [ADR-007](ADR-007-database-migrations.md) | Database Migrations com Flyway | Accepted | Flyway para versionamento de schema |

## Quick Reference

### Decisões Técnicas Principais

#### 1. Geração de Códigos (ADR-001, ADR-005)
```java
// Random Base62: a-zA-Z0-9
String code = generateBase62(6); // 62^6 = 56 bilhões de combinações
if (!existsByCode(code)) return code;
// Retry até 3 tentativas se houver colisão
// Probabilidade de falha total: ~0.0000068% (1M URLs)
```

**Métricas de Colisão:**
- 1 milhão URLs: ~0.88% de colisão por tentativa
- 10 milhões URLs: ~8.5% de colisão por tentativa
- 50 milhões URLs: Aumentar para 7 caracteres

#### 2. Schema do Banco (ADR-002, ADR-007)
```sql
CREATE TABLE urls (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(20) NOT NULL UNIQUE,
    original_url TEXT NOT NULL,
    access_count BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_accessed_at TIMESTAMP
);

-- Índices para performance
CREATE UNIQUE INDEX idx_urls_code ON urls(code);
CREATE INDEX idx_urls_created_at ON urls(created_at DESC);
CREATE INDEX idx_urls_access_count ON urls(access_count DESC);
```

**Migrations Flyway:**
- `V1__create_urls_table.sql` - Schema inicial
- `V2__add_indexes.sql` - Índices de performance
- `V3__add_updated_at_trigger.sql` - Trigger de auditoria

#### 3. Estrutura de Pacotes (ADR-003)
```
com.nanolink
├── controller/   → REST endpoints
├── service/      → Business logic
│   ├── UrlService.java
│   ├── CodeGenerator.java
│   └── StatsService.java
├── repository/   → Data access
├── entity/       → JPA entities
├── dto/          → Request/Response objects
│   ├── request/
│   └── response/
├── exception/    → Custom exceptions
├── config/       → Spring configuration
└── util/         → Utilities
```

#### 4. API Endpoints (ADR-004)
```http
POST /api/shorten        → 201 Created (encurtar URL)
GET /{code}              → 302 Found (redirecionar)
GET /api/stats/{code}    → 200 OK (estatísticas)
GET /actuator/health     → 200 OK (health check)
```

**Targets de Performance:**
- Encurtamento: < 200ms (P95), > 100 req/s
- Redirecionamento: < 100ms (P95), > 500 req/s

#### 5. Estratégia de Testes (ADR-006)
```
Pirâmide de Testes:
├── Unit Tests (50%): Mock dependencies, < 10s
├── Integration Tests (30%): @DataJpaTest, < 30s
├── API Tests (15%): MockMvc, < 45s
└── E2E Tests (5%): Manual smoke tests

Cobertura Mínima: 80% (linhas), 75% (branches)
```

**Ferramentas:**
- JUnit 5 + Mockito (unit tests)
- Testcontainers (integration tests com PostgreSQL real)
- JaCoCo (code coverage)

#### 6. Modelo de Domínio
```java
@Entity
@Table(name = "urls")
public class UrlEntity {
    @Id @GeneratedValue(strategy = IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String code;  // Business key

    @Column(nullable = false, columnDefinition = "TEXT")
    private String originalUrl;  // IMUTÁVEL após criação

    private Long accessCount = 0L;  // Monotônico (só aumenta)

    private LocalDateTime createdAt;     // IMUTÁVEL
    private LocalDateTime updatedAt;     // Auto-atualizado
    private LocalDateTime lastAccessedAt;

    // Business method
    public void incrementAccessCount() {
        this.accessCount++;
        this.lastAccessedAt = LocalDateTime.now();
    }
}
```

**Regras de Negócio:**
- RN-001: Código único no sistema
- RN-002: URL original imutável
- RN-003: Contador de acessos monotônico
- RN-004: Código deve ser Base62
- RN-005: URL original deve ser válida (http/https)
- RN-006: Mesma URL pode ter múltiplos códigos

## Como Usar Esta Documentação

### Para Desenvolvedores
1. **Início**: Leia [ARCHITECTURE-OVERVIEW.md](ARCHITECTURE-OVERVIEW.md) para visão geral
2. **Domínio**: Consulte [DOMAIN-MODEL.md](DOMAIN-MODEL.md) para entidades e regras
3. **Implementação**: Use ADRs específicos conforme necessário
4. **Testes**: Siga [ADR-006](ADR-006-testing-strategy.md) para estratégia
5. **Migrations**: Use [ADR-007](ADR-007-database-migrations.md) para mudanças no schema

### Para Revisão de Código
1. Verifique aderência aos ADRs aprovados
2. Confirme seguimento das regras de negócio (DOMAIN-MODEL.md)
3. Valide cobertura de testes (mínimo 80%)
4. Revise migrations Flyway (apenas additive, sem breaking changes)

### Para Criar Novo ADR
Siga o template:
```markdown
# ADR-XXX: [Título]

**Status:** [Proposed | Accepted | Deprecated | Superseded]
**Date:** YYYY-MM-DD
**Deciders:** @Architect, @DevOps, @Dev, @Product

## Context
[Descrever o problema/decisão]

## Decision
[Descrever a solução escolhida]

## Consequences
### Positive
- [Benefício 1]

### Negative
- [Trade-off 1]

## Alternatives Considered
1. **Opção 1**: Rejeitada porque...

## Implementation Notes
[Detalhes técnicos, código exemplo, diagramas Mermaid]

---
> *Generated by Claude Code - @Architect*
```

## Diagramas Disponíveis

Todos os documentos incluem diagramas Mermaid renderizáveis no GitHub:

### ARCHITECTURE-OVERVIEW.md
- Arquitetura de alto nível (componentes e infraestrutura)
- Arquitetura em camadas
- Fluxo de encurtamento de URL (sequence diagram)
- Fluxo de redirecionamento (sequence diagram)
- Modelo de dados (ERD)
- Estrutura de pacotes
- Deployment architecture
- CI/CD pipeline

### DOMAIN-MODEL.md
- Diagrama ER completo (atual e futuro)
- Sequence diagrams de ciclo de vida
  - Criação de URL
  - Redirecionamento
  - Consulta de estatísticas

### ADR-002 (Database Schema)
- Diagrama ERD da tabela `urls`
- Relacionamentos futuros (access_logs, users)

### ADR-003 (Package Structure)
- Diagrama de camadas e dependências

### ADR-004 (API Contracts)
- Diagramas de sequência para cada endpoint

### ADR-005 (URL Shortening Algorithm)
- Fluxo de geração com retry
- Análise de probabilidade de colisões

## Stack Tecnológico

| Categoria | Tecnologia | Versão |
|-----------|-----------|--------|
| Linguagem | Java (LTS) | 21 |
| Framework | Spring Boot | 3.2.1 |
| Banco de Dados | PostgreSQL | 16 |
| Migrations | Flyway | 10.x |
| Build | Maven | 3.9 |
| Containerização | Docker + Docker Compose | 24.x |
| CI/CD | GitHub Actions | - |
| Testes | JUnit 5 + Mockito + Testcontainers | 5.10.x |
| Coverage | JaCoCo | 0.8.11 |
| Documentação API | Springdoc OpenAPI (Swagger) | 2.x |
| Observabilidade | Spring Actuator + Micrometer | - |

## Requisitos Não-Funcionais

### Performance

| Métrica | Alvo | Medição |
|---------|------|---------|
| Latência P95 (Encurtamento) | < 200ms | Spring Actuator |
| Latência P95 (Redirecionamento) | < 100ms | Spring Actuator |
| Throughput (Encurtamento) | > 100 req/s | Load testing |
| Throughput (Redirecionamento) | > 500 req/s | Load testing |

### Confiabilidade

| Métrica | Alvo | Medição |
|---------|------|---------|
| Disponibilidade | > 99% | Uptime monitoring |
| RTO (Recovery Time Objective) | < 15 min | Runbook |
| RPO (Recovery Point Objective) | < 1 hora | Backup strategy |

### Capacidade

| Métrica | MVP | Escalabilidade |
|---------|-----|---------------|
| URLs/dia | 1.000 | 10.000 (Fase 2) |
| URLs totais | 10.000 | 10M+ (sem degradação) |
| Requests/segundo | 100 | 1.000+ (horizontal scaling) |

### Qualidade

| Métrica | Alvo | Ferramenta |
|---------|------|-----------|
| Code Coverage (lines) | > 80% | JaCoCo |
| Code Coverage (branches) | > 75% | JaCoCo |
| Mutation Coverage | > 70% | PITest (futuro) |
| Sonar Quality Gate | Pass | SonarQube (futuro) |

## Princípios Arquiteturais

1. **Código Explícito**: Sem Lombok, getters/setters manuais para compatibilidade com IA
2. **Clean Architecture**: Separação clara de responsabilidades (Layered)
3. **SOLID Principles**: Especialmente SRP (Single Responsibility) e DIP (Dependency Inversion)
4. **Container-First**: Docker como base da infraestrutura
5. **API-First**: Contratos bem definidos antes da implementação
6. **Test-Driven**: Pirâmide de testes desde o início
7. **Database-First**: Schema versionado com Flyway
8. **Observability-First**: Métricas e health checks desde MVP

## Evolução da Arquitetura

### Phase 1: MVP (Atual)
- [x] Arquitetura definida (ADR-001 a ADR-007)
- [ ] Implementação básica
- [ ] Testes automatizados (80% coverage)
- [ ] Docker + CI/CD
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
- [ ] CDN para assets estáticos

### Phase 4: Features Premium (Q4 2026)
- [ ] Analytics detalhados (tabela access_logs)
- [ ] User authentication (tabela users)
- [ ] Custom domains
- [ ] QR code generation
- [ ] Link expiration

## Histórico de Mudanças

| Data | ADR | Mudança | Autor |
|------|-----|---------|-------|
| 2026-01-15 | ADR-001 | Estratégia de geração de códigos Base62 | @Architect |
| 2026-01-15 | ADR-002 | Schema PostgreSQL inicial | @Architect |
| 2026-01-15 | ADR-003 | Estrutura de pacotes em camadas | @Architect |
| 2026-01-15 | ADR-004 | Contratos REST API | @Architect |
| 2026-01-15 | ADR-005 | Algoritmo detalhado de encurtamento | @Architect |
| 2026-01-15 | ADR-006 | Estratégia de testes com pirâmide | @Architect |
| 2026-01-15 | ADR-007 | Migrations Flyway | @Architect |
| 2026-01-15 | DOMAIN-MODEL | Modelo de domínio completo | @Architect |

## Referências

### Projeto
- [Epic #1: NanoLink MVP](https://github.com/magacho/enc-brasuca-claude/issues/1)
- [Issue #9: Architecture Definition](https://github.com/magacho/enc-brasuca-claude/issues/9)
- [CLAUDE.md](../../CLAUDE.md) - Guia de workflow do projeto

### Tecnologias
- [Spring Boot Documentation](https://spring.io/projects/spring-boot)
- [Spring Data JPA](https://spring.io/projects/spring-data-jpa)
- [PostgreSQL Documentation](https://www.postgresql.org/docs/)
- [Flyway Documentation](https://documentation.red-gate.com/fd)
- [Testcontainers](https://www.testcontainers.org/)

### Padrões e Práticas
- [RESTful API Design](https://restfulapi.net/)
- [Twelve-Factor App](https://12factor.net/)
- [Domain-Driven Design](https://www.domainlanguage.com/ddd/)
- [Clean Architecture](https://blog.cleancoder.com/uncle-bob/2012/08/13/the-clean-architecture.html)

### Diagramas
- [Mermaid Diagram Syntax](https://mermaid.js.org/)
- [C4 Model](https://c4model.com/)

## Contato

Para questões arquiteturais, consulte:
- **GitHub Issues**: Use label `architecture`
- **Agent**: @Architect
- **Epic Owner**: @Product
- **Pull Requests**: Marque @Architect para review de mudanças arquiteturais

---
> *Generated by Claude Code - @Architect*
