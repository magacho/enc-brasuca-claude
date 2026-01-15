# Product Documentation - NanoLink MVP

Esta pasta contém toda a documentação de produto e requisitos do NanoLink MVP.

---

## Documentos Disponíveis

### 1. Executive Summary
**Arquivo:** [EXECUTIVE-SUMMARY.md](EXECUTIVE-SUMMARY.md)

**Audiência:** Stakeholders, Management, Tech Leads

**Conteúdo:**
- Visão geral do MVP
- Métricas de sucesso
- Roadmap de 6 semanas
- Riscos e mitigações
- Custos e recursos
- Aprovações

**Quando usar:** Apresentações executivas, kickoffs, status reports

---

### 2. Product Requirements Document (PRD)
**Arquivo:** [PRODUCT-REQUIREMENTS.md](PRODUCT-REQUIREMENTS.md)

**Audiência:** Product Managers, Developers, QA, Architects

**Conteúdo:**
- 5 épicos completos
- 14 user stories detalhadas
- Critérios de aceite em Gherkin
- Regras de negócio
- Priorização MoSCoW
- Dependências entre stories

**Quando usar:** Desenvolvimento, testes, code reviews, estimativas

---

### 3. Implementation Checklist
**Arquivo:** [IMPLEMENTATION-CHECKLIST.md](IMPLEMENTATION-CHECKLIST.md)

**Audiência:** Developers, DevOps, QA

**Conteúdo:**
- Checklist detalhado de implementação
- Tarefas por sprint
- Definition of Done
- Comandos úteis
- Métricas de progresso

**Quando usar:** Durante desenvolvimento diário, tracking de progresso

---

## Estrutura de Épicos e User Stories

### EPIC-001: Modelo de Domínio
- US-001: Definir Schema da Entidade URL
- US-002: Implementar JPA Entity para URL
- US-003: Criar Repository JPA

### EPIC-002: Endpoints REST
- US-004: Endpoint POST /api/shorten
- US-005: Endpoint GET /{code}
- US-006: Endpoint GET /api/stats/{code}

### EPIC-003: Lógica de Encurtamento
- US-007: Implementar Gerador de Códigos Base62
- US-008: Implementar Lógica de Retry em Colisão
- US-009: Service Layer - UrlService

### EPIC-004: Database Migrations
- US-010: Migration V1 - Criar Tabela URLs
- US-011: Configurar Flyway no Spring Boot

### EPIC-005: CI/CD Pipeline
- US-012: Workflow de Testes Automatizados
- US-013: Workflow de Build e Docker
- US-014: Deploy Automático em Desenvolvimento

---

## Como Usar Esta Documentação

### Para Product Managers
1. Comece pelo **Executive Summary** para visão geral
2. Use o **PRD** para detalhar requisitos com stakeholders
3. Acompanhe progresso pelo **Implementation Checklist**

### Para Developers
1. Leia o **PRD** para entender requisitos completos
2. Use o **Implementation Checklist** como guia diário
3. Consulte critérios de aceite Gherkin ao implementar
4. Marque tasks como concluídas no checklist

### Para QA Engineers
1. Use critérios de aceite em **Gherkin** no PRD
2. Crie test cases baseados nos cenários
3. Valide que todos os cenários estão cobertos
4. Referencie user story ID nos relatórios de bugs

### Para DevOps
1. Consulte US-012, US-013, US-014 no **PRD**
2. Siga checklist de CI/CD no **Implementation Checklist**
3. Configure pipelines conforme especificado

---

## Padrão de User Stories

Todas as user stories seguem o formato:

```gherkin
### [US-XXX] Título da User Story

**Como** [persona]
**Eu quero** [ação]
**Para que** [benefício]

**Acceptance Criteria:**

```gherkin
Feature: Nome da Feature

  Scenario: Cenário de sucesso
    Given [contexto inicial]
    When [ação do usuário]
    Then [resultado esperado]

  Scenario: Cenário de erro
    Given [contexto]
    When [ação]
    Then [mensagem de erro esperada]
```

**Dependencies:**
- Dependência 1
- Dependência 2

**Technical Notes:**
- Nota técnica para implementação

**Story Points:** X
```

---

## Critérios de Aceite - Sintaxe Gherkin

### Estrutura Básica
```gherkin
Feature: [Nome da feature]

  Scenario: [Descrição do cenário]
    Given [pré-condição]
    And [pré-condição adicional]
    When [ação do usuário]
    And [ação adicional]
    Then [resultado esperado]
    And [resultado adicional]
```

### Exemplo Prático
```gherkin
Feature: Encurtar URL via API

  Scenario: Encurtamento bem-sucedido
    Given a API está rodando em http://localhost:8080
    And o banco de dados está acessível
    When faço POST para /api/shorten
    And envio JSON {"originalUrl": "https://example.com/long"}
    Then recebo status HTTP 201 Created
    And recebo JSON com campos: code, shortUrl, originalUrl
    And o campo "code" deve ter 6 caracteres
```

---

## Priorização - MoSCoW

### Must Have (Blockers)
Funcionalidades críticas sem as quais o MVP não funciona.

### Should Have (Alta prioridade)
Funcionalidades importantes mas não blockers.

### Could Have (Desejável)
Funcionalidades que agregam valor mas podem ser adiadas.

### Won't Have (Futuras)
Funcionalidades fora do escopo do MVP.

---

## Regras de Negócio

Todas as regras de negócio estão documentadas no **PRD** com IDs únicos:

- **RN-001:** Unicidade de Códigos
- **RN-002:** Tamanho de Código (6 caracteres)
- **RN-003:** Validação de URLs
- **RN-004:** Tipo de Redirecionamento (302)
- **RN-005:** Incremento de Contador (atômico)
- **RN-006:** Dados de Auditoria
- **RN-007:** Tentativas de Geração (max 3)

---

## Story Points e Velocity

### Escala de Fibonacci
- **1 ponto:** Trivial, < 1 hora
- **2 pontos:** Simples, 1-4 horas
- **3 pontos:** Padrão, 1 dia
- **5 pontos:** Complexo, 2-3 dias
- **8 pontos:** Muito complexo, 1 semana
- **13 pontos:** Epic-level, precisa ser quebrado

### Velocity Estimada
- **Sprint 1:** 13 pontos
- **Sprint 2:** 21 pontos
- **Sprint 3:** 20 pontos
- **Total:** 54 pontos

---

## Fluxo de Trabalho

### 1. Planning
- Product apresenta user stories
- Time estima story points
- Priorização é validada
- Sprint backlog é definido

### 2. Desenvolvimento
- Developer pega user story
- Implementa conforme critérios de aceite
- Escreve testes (unit + integration)
- Faz commit com trailers de rastreabilidade

### 3. Code Review
- Peer review do código
- Validação dos critérios de aceite
- Verificação de cobertura de testes
- Aprovação ou solicitação de mudanças

### 4. Testing
- QA valida cenários Gherkin
- Testes exploratórios
- Regressão se necessário
- Aprovação ou reporte de bugs

### 5. Done
- Todos os critérios atendidos
- Pipeline CI/CD passando
- Documentação atualizada
- Issue fechada no GitHub

---

## Rastreabilidade

### Commits
Formato obrigatório:
```bash
git commit -m "feat(US-004): implement POST /api/shorten endpoint" \
  -m "Co-authored-by: Claude Agent <claude@ai.bot>" \
  -m "X-Agent: @Dev"
```

### Issues GitHub
- Título: `[US-XXX] Título da User Story`
- Labels: `user-story`, `sprint-X`, `ai-generated`
- Milestone: `Sprint X`
- Linked to Epic issue

### Pull Requests
- Título: `feat(US-XXX): descrição`
- Body: Link para issue + resumo de mudanças
- Reviewers: Pelo menos 1 peer

---

## Métricas de Acompanhamento

### Burndown Chart
Acompanhar story points restantes por dia durante a sprint.

### Velocity
Medir quantos story points o time completa por sprint.

### Code Coverage
Manter > 80% de cobertura de testes.

### Cycle Time
Tempo médio de uma user story desde "In Progress" até "Done".

---

## Glossário de Termos

| Termo | Definição |
|-------|-----------|
| **MVP** | Minimum Viable Product - Versão mínima funcional |
| **Short Code** | Código de 6 caracteres usado na URL curta (ex: "abc123") |
| **Base62** | Sistema numérico com 62 caracteres (0-9, a-z, A-Z) |
| **Gherkin** | Linguagem para escrever critérios de aceite (Given-When-Then) |
| **DoD** | Definition of Done - Critérios para considerar tarefa completa |
| **Story Points** | Unidade de estimativa de esforço |
| **Velocity** | Quantidade de story points completados por sprint |
| **Epic** | Conjunto de user stories relacionadas |

---

## Links Úteis

### Documentação Técnica
- [Architecture Overview](/docs/architecture/ARCHITECTURE-OVERVIEW.md)
- [ADR-001: Code Generation Strategy](/docs/architecture/ADR-001-code-generation-strategy.md)
- [ADR-002: Database Schema](/docs/architecture/ADR-002-database-schema.md)
- [ADR-003: Package Structure](/docs/architecture/ADR-003-package-structure.md)
- [ADR-004: API Contracts](/docs/architecture/ADR-004-api-contracts.md)

### Infraestrutura
- [Infrastructure Proposal](/docs/infrastructure/INFRASTRUCTURE-PROPOSAL.md)

### Projeto
- [CLAUDE.md](/CLAUDE.md) - Contexto global para agentes AI
- [README.md](/README.md) - Setup e instruções do projeto

---

## Atualizações

Este documento é mantido por **@Product** e deve ser atualizado sempre que:
- Novos épicos são criados
- User stories são adicionadas ou modificadas
- Critérios de aceite mudam
- Novas regras de negócio são definidas

---

## Feedback e Contribuições

Para sugerir melhorias nesta documentação:
1. Abra uma issue no GitHub
2. Use label `documentation`
3. Mencione `@Product` na descrição

---

> *Generated by Claude Code - @Product*
> *Última atualização: 2026-01-15*
