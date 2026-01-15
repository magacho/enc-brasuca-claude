# NanoLink MVP - Executive Summary

**Data:** 2026-01-15
**Preparado por:** @Product
**Audiência:** Stakeholders, Tech Leads, Management

---

## Visão Geral

O **NanoLink MVP** é um serviço de encurtamento de URLs que transforma links longos em URLs curtas e rastreáveis. Este documento resume o plano de implementação para as próximas 6 semanas.

### Proposta de Valor

> "Transforme URLs longas em links curtos e rastreáveis em menos de 1 segundo, sem necessidade de cadastro."

---

## Escopo do MVP

### Funcionalidades Incluídas
1. **Encurtamento de URLs** - POST /api/shorten
2. **Redirecionamento automático** - GET /{code}
3. **Estatísticas básicas** - GET /api/stats/{code}
4. **Health checks** - GET /actuator/health
5. **CI/CD automatizado** - GitHub Actions

### Funcionalidades Excluídas (Post-MVP)
- Autenticação de usuários
- Analytics avançados (geolocalização, devices)
- Custom short codes
- QR code generation
- Link expiration
- Rate limiting

---

## Métricas de Sucesso

| Métrica | Meta MVP | Como Medir |
|---------|----------|------------|
| Tempo de resposta (encurtamento) | < 200ms | Spring Actuator Metrics |
| Tempo de resposta (redirecionamento) | < 100ms | Spring Actuator Metrics |
| Disponibilidade | > 99% uptime | Health checks + monitoring |
| Taxa de erro | < 0.1% | Logs + métricas |
| Adoção inicial | 100 URLs/dia | Database query |
| Cobertura de testes | > 80% | JaCoCo report |

---

## Stack Tecnológico

### Backend
- **Java 21** - LTS com Virtual Threads
- **Spring Boot 3.2.1** - Framework principal
- **Spring Data JPA** - ORM
- **PostgreSQL 16** - Banco de dados

### Infraestrutura
- **Docker** - Containerização
- **GitHub Actions** - CI/CD
- **Flyway** - Database migrations

### Qualidade
- **JUnit 5** - Testes unitários
- **Mockito** - Mocking
- **Testcontainers** - Testes de integração
- **JaCoCo** - Cobertura de código

---

## Roadmap de Implementação

### Sprint 1: Fundação (Semanas 1-2)
**Objetivo:** Estabelecer base de dados e entities

| ID | User Story | Story Points |
|----|------------|--------------|
| US-001 | Definir Schema da Entidade URL | 3 |
| US-002 | Implementar JPA Entity | 2 |
| US-003 | Criar Repository JPA | 3 |
| US-010 | Migration V1 - Criar Tabela URLs | 3 |
| US-011 | Configurar Flyway | 2 |

**Total:** 13 pontos
**Entrega:** Banco de dados funcional com entities e migrations

---

### Sprint 2: Core Features (Semanas 3-4)
**Objetivo:** Implementar funcionalidades essenciais de encurtamento e redirecionamento

| ID | User Story | Story Points |
|----|------------|--------------|
| US-007 | Gerador de Códigos Base62 | 3 |
| US-008 | Lógica de Retry em Colisão | 5 |
| US-009 | Service Layer - UrlService | 5 |
| US-004 | Endpoint POST /api/shorten | 5 |
| US-005 | Endpoint GET /{code} | 3 |

**Total:** 21 pontos
**Entrega:** Encurtamento e redirecionamento funcionando end-to-end

---

### Sprint 3: Analytics e CI/CD (Semanas 5-6)
**Objetivo:** Completar MVP com analytics e automação

| ID | User Story | Story Points |
|----|------------|--------------|
| US-006 | Endpoint GET /api/stats/{code} | 2 |
| US-012 | Workflow de Testes Automatizados | 5 |
| US-013 | Workflow de Build e Docker | 5 |
| US-014 | Deploy Automático em Desenvolvimento | 8 |

**Total:** 20 pontos
**Entrega:** MVP completo com pipeline automatizado

---

## Total de Esforço

- **Total de Story Points:** 54 pontos
- **Duração:** 6 semanas (3 sprints de 2 semanas)
- **Velocity estimada:** 18 pontos/sprint
- **Equipe sugerida:** 2-3 desenvolvedores

---

## Épicos e Dependências

### EPIC-001: Modelo de Domínio
Base de dados e entities JPA

**User Stories:** US-001, US-002, US-003
**Prioridade:** CRITICAL
**Dependências:** Nenhuma

---

### EPIC-002: Endpoints REST
API RESTful completa

**User Stories:** US-004, US-005, US-006
**Prioridade:** CRITICAL
**Dependências:** EPIC-001, EPIC-003

---

### EPIC-003: Lógica de Encurtamento
Geração de códigos únicos com retry

**User Stories:** US-007, US-008, US-009
**Prioridade:** CRITICAL
**Dependências:** EPIC-001

---

### EPIC-004: Database Migrations
Versionamento de schema com Flyway

**User Stories:** US-010, US-011
**Prioridade:** HIGH
**Dependências:** Nenhuma

---

### EPIC-005: CI/CD Pipeline
Automação de build, testes e deploy

**User Stories:** US-012, US-013, US-014
**Prioridade:** HIGH
**Dependências:** EPIC-002 (para testes)

---

## Arquitetura Técnica

### Diagrama de Alto Nível

```
┌─────────────┐
│   Client    │
│ (Browser)   │
└─────┬───────┘
      │ HTTP
      v
┌─────────────────────────────┐
│   NanoLink API              │
│   (Spring Boot)             │
│                             │
│  ┌──────────────────────┐   │
│  │  Controllers         │   │
│  │  - UrlController     │   │
│  └──────────────────────┘   │
│           │                 │
│  ┌──────────────────────┐   │
│  │  Services            │   │
│  │  - UrlService        │   │
│  │  - CodeGenerator     │   │
│  └──────────────────────┘   │
│           │                 │
│  ┌──────────────────────┐   │
│  │  Repositories        │   │
│  │  - UrlRepository     │   │
│  └──────────────────────┘   │
└─────────┬───────────────────┘
          │ JDBC
          v
    ┌──────────┐
    │PostgreSQL│
    │    16    │
    └──────────┘
```

### Fluxo de Encurtamento

```
1. Cliente → POST /api/shorten {originalUrl}
2. Controller valida input (Bean Validation)
3. Service gera código único (Base62 random)
4. Service verifica unicidade no banco
5. Se colisão, retry até 3 vezes
6. Service salva URL no PostgreSQL
7. Service retorna {code, shortUrl, ...}
8. Cliente recebe 201 Created + Location header
```

### Fluxo de Redirecionamento

```
1. Cliente → GET /abc123
2. Controller busca URL por código
3. Service incrementa contador atomicamente
4. Service retorna URL original
5. Controller retorna 302 Found
6. Browser redireciona automaticamente
```

---

## Regras de Negócio Principais

### RN-001: Unicidade de Códigos
- Nenhum código pode ser duplicado
- Constraint UNIQUE no banco + validação em código
- Retry automático em caso de colisão

### RN-002: Tamanho de Código
- 6 caracteres alfanuméricos (Base62)
- 62^6 = 56,8 bilhões de combinações
- Suficiente para MVP

### RN-003: Validação de URLs
- Obrigatório protocolo http:// ou https://
- Máximo 2048 caracteres (RFC 7230)
- Bean Validation no DTO

### RN-004: Tipo de Redirecionamento
- HTTP 302 (Found) - temporário
- NÃO usar 301 (permanente)
- Permite mudanças futuras

### RN-005: Incremento de Contador
- Atômico via UPDATE SQL nativo
- @Transactional para consistência
- Race conditions prevenidas

---

## Riscos e Mitigações

### Risco 1: Colisões frequentes de código
**Probabilidade:** Baixa
**Impacto:** Alto
**Mitigação:**
- Base62 com 56 bilhões de combinações
- Retry automático (até 3 tentativas)
- Monitorar métrica de colisões

### Risco 2: Performance do PostgreSQL
**Probabilidade:** Média
**Impacto:** Alto
**Mitigação:**
- Índices otimizados em `code`
- Connection pool configurado (HikariCP)
- Testes de carga antes de produção

### Risco 3: Falha no CI/CD
**Probabilidade:** Média
**Impacto:** Médio
**Mitigação:**
- Testes locais obrigatórios antes de push
- Rollback automático em caso de falha
- Health checks após deploy

### Risco 4: Cobertura de testes baixa
**Probabilidade:** Alta
**Impacão:** Médio
**Mitigação:**
- Gatilho de qualidade (> 80%) no CI
- Code review obrigatório
- Testcontainers para testes de integração

---

## Recursos Necessários

### Humanos
- **2 Desenvolvedores Backend** (Java/Spring Boot)
- **1 DevOps Engineer** (Docker, CI/CD)
- **1 QA Engineer** (Testes automatizados)
- **0.5 Product Manager** (Priorização e aceite)

### Infraestrutura
- **Servidor de Desenvolvimento**
  - 2 vCPUs, 4GB RAM
  - Docker instalado
  - SSH access para deploy

- **GitHub**
  - GitHub Actions (incluído no plano gratuito)
  - GitHub Container Registry (ghcr.io)

- **PostgreSQL**
  - 1 vCPU, 2GB RAM (suficiente para MVP)
  - Pode ser container Docker

---

## Custos Estimados (MVP)

| Item | Custo Mensal | Notas |
|------|--------------|-------|
| GitHub Actions | $0 | 2000 min/mês grátis |
| Servidor Dev (VPS) | $10-20 | DigitalOcean/Hetzner |
| PostgreSQL | $0 | Container no mesmo servidor |
| Domínio | $2 | .link ou .io |
| **Total** | **~$15/mês** | |

**Custo de desenvolvimento:** 3 desenvolvedores × 6 semanas = 18 semanas-pessoa

---

## Critérios de Lançamento

O MVP está pronto para lançamento quando:

- [ ] Todas as 14 user stories estão implementadas
- [ ] Cobertura de testes > 80%
- [ ] Pipeline CI/CD funcionando sem falhas
- [ ] Deploy automático em ambiente de dev testado
- [ ] Health checks retornando status UP
- [ ] Latência P95 < 200ms para encurtamento
- [ ] Latência P95 < 100ms para redirecionamento
- [ ] Documentação completa (README, API Swagger)
- [ ] Nenhum bug crítico ou blocker aberto

---

## Próximos Passos

### Imediato (Esta Semana)
1. **Aprovar este PRD** - Revisar e aprovar requisitos
2. **Criar issues no GitHub** - Uma issue por user story
3. **Setup do projeto** - Inicializar repositório e ambiente local
4. **Kickoff com time** - Alinhar expectativas e processo

### Sprint 1 (Semanas 1-2)
1. Implementar EPIC-001 e EPIC-004
2. Daily standups para acompanhamento
3. Code reviews contínuos
4. Sprint review no final da Sprint 1

### Sprint 2 (Semanas 3-4)
1. Implementar EPIC-003 e EPIC-002
2. Testes de integração end-to-end
3. Sprint review + retrospectiva

### Sprint 3 (Semanas 5-6)
1. Implementar EPIC-005 (CI/CD)
2. Testes de carga e performance
3. Deploy em ambiente de dev
4. Sprint review final + Go/No-Go decision

---

## Documentos de Referência

| Documento | Localização | Descrição |
|-----------|------------|-----------|
| **Product Requirements (PRD)** | `/docs/product/PRODUCT-REQUIREMENTS.md` | Requisitos detalhados e user stories com Gherkin |
| **Implementation Checklist** | `/docs/product/IMPLEMENTATION-CHECKLIST.md` | Checklist passo-a-passo para implementação |
| **Architecture Overview** | `/docs/architecture/ARCHITECTURE-OVERVIEW.md` | Visão geral da arquitetura técnica |
| **ADR-001** | `/docs/architecture/ADR-001-*.md` | Decisão sobre geração de códigos |
| **ADR-002** | `/docs/architecture/ADR-002-*.md` | Decisão sobre schema do banco |
| **ADR-003** | `/docs/architecture/ADR-003-*.md` | Decisão sobre estrutura de pacotes |
| **ADR-004** | `/docs/architecture/ADR-004-*.md` | Decisão sobre contratos da API |

---

## Perguntas Frequentes (FAQ)

### P: Por que Java 21 e não Java 17?
**R:** Java 21 é LTS mais recente com Virtual Threads, Records e outras features modernas que melhoram produtividade e performance.

### P: Por que PostgreSQL e não MySQL?
**R:** PostgreSQL tem suporte superior a índices avançados, transactions ACID robustas e é amplamente usado em produção.

### P: Por que não usar Redis para cache?
**R:** MVP foca em simplicidade. Redis pode ser adicionado em versão futura quando houver necessidade comprovada.

### P: Como escalar horizontalmente?
**R:** Design stateless permite múltiplas instâncias. Load balancer + connection pool compartilhado resolvem.

### P: E se 6 caracteres não forem suficientes?
**R:** Base62 com 6 chars = 56 bilhões de URLs. Quando atingir 50% de capacidade, aumentamos para 7 chars (3.5 trilhões).

### P: Por que 302 e não 301?
**R:** 302 (temporário) permite alterar URL de destino. 301 (permanente) é cacheado por browsers indefinidamente.

### P: Sem autenticação, não há risco de spam?
**R:** MVP valida esse risco. Se houver abuse, versão 1.1 adiciona rate limiting e API keys.

---

## Aprovações

| Role | Nome | Assinatura | Data |
|------|------|-----------|------|
| Product Manager | @Product | __________ | ______ |
| Tech Lead | @Architect | __________ | ______ |
| Engineering Manager | __________ | __________ | ______ |
| CTO/VP Engineering | __________ | __________ | ______ |

---

## Contatos

**Dúvidas sobre requisitos:**
- @Product - Product Manager

**Dúvidas técnicas:**
- @Architect - Technical Architect
- @Dev - Lead Developer

**Dúvidas sobre infraestrutura:**
- @DevOps - DevOps Engineer

---

## Change Log

| Data | Versão | Mudanças | Autor |
|------|--------|----------|-------|
| 2026-01-15 | 1.0 | Criação inicial do Executive Summary | @Product |

---

> *Generated by Claude Code - @Product*
> *Documento vivo - atualizado conforme progresso do projeto*
