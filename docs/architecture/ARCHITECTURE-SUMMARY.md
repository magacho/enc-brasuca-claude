# NanoLink MVP - Sumário Executivo da Arquitetura

**Data:** 2026-01-15
**Arquiteto:** @Architect
**Status:** Accepted
**Versão:** 1.0

## Visão Geral

Este documento resume todas as decisões arquiteturais do NanoLink MVP, fornecendo uma visão rápida para stakeholders técnicos e de negócio.

## Escopo do MVP

### Funcionalidades Core
1. Encurtar URLs longas em códigos curtos (6 caracteres)
2. Redirecionar usuários para URLs originais
3. Rastrear estatísticas básicas de acesso

### Capacidade
- **URLs/dia**: 1.000
- **URLs totais**: 10.000
- **Throughput**: 100 req/s

## Decisões Arquiteturais (7 ADRs)

### ADR-001: Geração de Códigos
**Decisão:** Random Base62 com retry em colisão
**Justificativa:**
- 62^6 = 56 bilhões de combinações possíveis
- Códigos imprevisíveis (segurança)
- Escalável horizontalmente (sem coordenação)

**Trade-off:** Possibilidade de colisão (0.88% com 1M URLs)

### ADR-002: Schema de Banco de Dados
**Decisão:** PostgreSQL com tabela única `urls`
**Justificativa:**
- Simplicidade para MVP
- ACID transactions para integridade
- Índice único em `code` garante performance

**Trade-off:** Sem analytics detalhados (apenas contador agregado)

### ADR-003: Estrutura de Pacotes
**Decisão:** Layered Architecture
**Camadas:**
```
Controller → Service → Repository → Entity
```

**Justificativa:**
- Padrão familiar para desenvolvedores Spring Boot
- Separação clara de responsabilidades
- Testabilidade

**Trade-off:** Mais boilerplate (sem Lombok)

### ADR-004: Contratos de API
**Decisão:** RESTful com redirecionamento 302
**Endpoints:**
- `POST /api/shorten` → Encurtar URL
- `GET /{code}` → Redirecionar (302 Found)
- `GET /api/stats/{code}` → Estatísticas

**Justificativa:**
- RESTful é padrão da indústria
- 302 (temporário) permite mudanças futuras

**Trade-off:** Sem autenticação (URLs públicas)

### ADR-005: Algoritmo de Encurtamento
**Decisão:** Retry exponencial com monitoramento
**Algoritmo:**
1. Gerar código Base62 aleatório
2. Verificar existência no banco
3. Retry até 3 vezes se colidir
4. Lançar exceção após falhas

**Monitoramento:**
- Métricas de taxa de colisão
- Alertas se > 0.1%

### ADR-006: Estratégia de Testes
**Decisão:** Pirâmide de testes com 80% cobertura
**Distribuição:**
- 50% Unit Tests (< 10s)
- 30% Integration Tests (< 30s)
- 15% API Tests (< 45s)
- 5% E2E Manual

**Ferramentas:**
- JUnit 5 + Mockito
- Testcontainers (PostgreSQL real)
- JaCoCo (coverage)

### ADR-007: Database Migrations
**Decisão:** Flyway para versionamento de schema
**Migrations:**
- V1: Create table `urls`
- V2: Add indexes
- V3: Add triggers

**Justificativa:**
- Simplicidade (SQL puro)
- Integração nativa com Spring Boot
- Rastreabilidade via `flyway_schema_history`

## Stack Tecnológico

| Componente | Tecnologia | Versão |
|-----------|-----------|---------|
| Runtime | Java LTS | 21 |
| Framework | Spring Boot | 3.2.1 |
| Database | PostgreSQL | 16 |
| Migrations | Flyway | 10.x |
| Build | Maven | 3.9 |
| Container | Docker + Compose | 24.x |
| CI/CD | GitHub Actions | - |
| Tests | JUnit 5 + Mockito + Testcontainers | - |
| API Docs | Springdoc OpenAPI | 2.x |

## Requisitos Não-Funcionais

### Performance
- **Latência P95 (Encurtamento)**: < 200ms
- **Latência P95 (Redirecionamento)**: < 100ms
- **Throughput**: > 100 req/s

### Confiabilidade
- **Disponibilidade**: > 99%
- **RTO**: < 15 minutos
- **RPO**: < 1 hora

### Qualidade
- **Code Coverage**: > 80%
- **Test Execution**: < 2 minutos

## Modelo de Domínio

### Entidade Principal: UrlEntity
```java
public class UrlEntity {
    private Long id;                  // PK auto-increment
    private String code;              // Business key (unique)
    private String originalUrl;       // IMUTÁVEL
    private Long accessCount;         // Monotônico
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime lastAccessedAt;
}
```

### Regras de Negócio
1. **RN-001**: Código único no sistema
2. **RN-002**: URL original imutável após criação
3. **RN-003**: Contador de acessos só aumenta
4. **RN-004**: Código deve ser Base62 [a-zA-Z0-9]
5. **RN-005**: URL deve ser HTTP/HTTPS válida
6. **RN-006**: Mesma URL pode ter múltiplos códigos

## Fluxo de Dados

### Encurtamento
```
Cliente → POST /api/shorten
  → UrlController.shortenUrl()
    → UrlService.shortenUrl()
      → CodeGenerator.generate() (retry se colisão)
      → UrlRepository.save()
        → PostgreSQL INSERT
  ← 201 Created + { code, shortUrl, ... }
```

### Redirecionamento
```
Usuário → GET /{code}
  → UrlController.redirect()
    → UrlService.getOriginalUrl()
      → UrlRepository.findByCode()
        → PostgreSQL SELECT
      → UrlRepository.incrementAccessCount()
        → PostgreSQL UPDATE
  ← 302 Found + Location: https://original.url
```

## Riscos e Mitigações

### Risco 1: Alta Taxa de Colisão
**Probabilidade:** Baixa (0.88% com 1M URLs)
**Impacto:** Alto (latência aumenta, possível falha)
**Mitigação:**
- Monitoramento ativo de taxa de colisão
- Alerta se > 0.1%
- Plano para aumentar para 7 caracteres

### Risco 2: Bottleneck no Banco
**Probabilidade:** Baixa no MVP
**Impacto:** Alto (degradação de performance)
**Mitigação:**
- Índices otimizados
- Connection pool (HikariCP)
- Monitoramento de query performance

### Risco 3: Falha em Migrations
**Probabilidade:** Média
**Impacto:** Crítico (dados corrompidos)
**Mitigação:**
- Flyway validation antes de deploy
- Backups antes de migrations
- Rollback plan documentado

## Roadmap de Evolução

### Phase 1: MVP (Q1 2026)
- [x] Arquitetura definida (7 ADRs)
- [ ] Implementação completa
- [ ] Testes (80% coverage)
- [ ] Docker + CI/CD
- [ ] Deploy em produção

### Phase 2: Observabilidade (Q2 2026)
- [ ] Prometheus + Grafana
- [ ] Distributed tracing
- [ ] Centralized logging
- [ ] Alerting

### Phase 3: Escalabilidade (Q3 2026)
- [ ] Redis cache layer
- [ ] Read replicas
- [ ] Horizontal scaling (K8s)

### Phase 4: Features Premium (Q4 2026)
- [ ] Analytics detalhados
- [ ] User authentication
- [ ] Custom codes
- [ ] QR code generation

## Princípios Arquiteturais

1. **Simplicidade**: MVP minimalista, sem over-engineering
2. **Código Explícito**: Sem Lombok (compatibilidade com IA)
3. **Container-First**: Docker como base
4. **Test-Driven**: 80% coverage desde início
5. **Database-First**: Schema versionado
6. **Observability-First**: Métricas e health checks

## Documentação Completa

| Documento | Descrição |
|-----------|-----------|
| [ARCHITECTURE-OVERVIEW.md](ARCHITECTURE-OVERVIEW.md) | Visão completa com diagramas |
| [DOMAIN-MODEL.md](DOMAIN-MODEL.md) | Entidades e regras de negócio |
| [ADR-001](ADR-001-code-generation-strategy.md) | Estratégia de geração de códigos |
| [ADR-002](ADR-002-database-schema.md) | Schema PostgreSQL |
| [ADR-003](ADR-003-package-structure.md) | Estrutura de pacotes |
| [ADR-004](ADR-004-api-contracts.md) | Contratos REST API |
| [ADR-005](ADR-005-url-shortening-algorithm.md) | Algoritmo detalhado |
| [ADR-006](ADR-006-testing-strategy.md) | Estratégia de testes |
| [ADR-007](ADR-007-database-migrations.md) | Migrations Flyway |
| [README.md](README.md) | Índice de documentação |

## Aprovações

| Papel | Aprovador | Data | Status |
|-------|-----------|------|--------|
| Arquiteto | @Architect | 2026-01-15 | ✅ Approved |
| Product Owner | @Product | Pending | ⏳ Review |
| DevOps Lead | @DevOps | Pending | ⏳ Review |
| Tech Lead | @Dev | Pending | ⏳ Review |
| QA Lead | @QA | Pending | ⏳ Review |

## Próximos Passos

1. **Revisão de Stakeholders**
   - [ ] Apresentar arquitetura para @Product, @DevOps, @Dev, @QA
   - [ ] Coletar feedback e ajustar se necessário
   - [ ] Obter aprovações formais

2. **Preparação para Implementação**
   - [ ] Criar issues no GitHub para cada componente
   - [ ] Definir sprint backlog
   - [ ] Setup de ambiente de desenvolvimento

3. **Kickoff de Desenvolvimento**
   - [ ] @Dev: Implementar entidades e repositories
   - [ ] @Dev: Implementar services e controllers
   - [ ] @QA: Criar testes automatizados
   - [ ] @DevOps: Configurar Docker e CI/CD

## Contato

Para questões sobre a arquitetura:
- **GitHub Issues**: Label `architecture`
- **Agent**: @Architect
- **Email**: architect@nanolink.dev (placeholder)

---
> *Generated by Claude Code - @Architect*
> *Este documento resume 7 ADRs e 130+ páginas de documentação técnica detalhada*
