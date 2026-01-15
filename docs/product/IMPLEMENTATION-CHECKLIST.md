# NanoLink MVP - Implementation Checklist

**Data:** 2026-01-15
**Owner:** @Product + @Dev

Este checklist serve como guia de implementação para o MVP do NanoLink, com todos os itens rastreáveis e marcáveis.

---

## Sprint 1: Fundação (Semanas 1-2)

### US-001: Schema da Entidade URL
- [ ] Criar arquivo SQL `V1__create_urls_table.sql`
- [ ] Definir tabela `urls` com todas as colunas
- [ ] Adicionar constraint UNIQUE em `code`
- [ ] Criar índice em `code` (performance)
- [ ] Criar índice em `created_at DESC` (analytics)
- [ ] Criar índice em `access_count DESC` (ranking)
- [ ] Criar função PL/pgSQL `update_updated_at_column()`
- [ ] Criar trigger `trigger_urls_updated_at`
- [ ] Testar criação em banco limpo
- [ ] Validar integridade de constraints

**Critério de Aceite:** Migration aplicada com sucesso, índices criados

---

### US-002: JPA Entity para URL
- [ ] Criar classe `UrlEntity` no pacote `com.nanolink.entity`
- [ ] Adicionar anotação `@Entity` e `@Table(name = "urls")`
- [ ] Mapear campo `id` com `@Id` e `@GeneratedValue(IDENTITY)`
- [ ] Mapear campo `code` com `@Column(unique=true, length=20)`
- [ ] Mapear campo `originalUrl` com `@Column(columnDefinition="TEXT")`
- [ ] Mapear campos de timestamp com `LocalDateTime`
- [ ] Implementar construtor padrão (JPA requer)
- [ ] Implementar construtor com parâmetros
- [ ] Criar getters e setters explícitos (SEM Lombok)
- [ ] Adicionar método `incrementAccessCount()`
- [ ] Adicionar callback `@PrePersist` para `createdAt`
- [ ] Adicionar callback `@PreUpdate` para `updatedAt`
- [ ] Criar teste unitário da entity

**Critério de Aceite:** Entity mapeia corretamente para tabela PostgreSQL

---

### US-003: Repository JPA
- [ ] Criar interface `UrlRepository` estendendo `JpaRepository`
- [ ] Adicionar método `boolean existsByCode(String code)`
- [ ] Adicionar método `Optional<UrlEntity> findByCode(String code)`
- [ ] Criar query customizada `incrementAccessCount(String code)`
- [ ] Adicionar anotações `@Modifying` e `@Query`
- [ ] Query deve usar UPDATE nativo SQL
- [ ] Query deve retornar `int` (linhas afetadas)
- [ ] Criar testes de integração com Testcontainers
- [ ] Testar `existsByCode()` com dados reais
- [ ] Testar `findByCode()` com código existente
- [ ] Testar `findByCode()` com código inexistente
- [ ] Testar `incrementAccessCount()` atomicamente

**Critério de Aceite:** Todos os métodos funcionam com PostgreSQL real

---

### US-010: Migration V1 - Criar Tabela URLs
- [ ] Criar diretório `src/main/resources/db/migration`
- [ ] Criar arquivo `V1__create_urls_table.sql`
- [ ] Copiar SQL do ADR-002 (schema completo)
- [ ] Adicionar INSERT de dados de exemplo para testes
- [ ] Validar sintaxe SQL no PostgreSQL 16
- [ ] Testar aplicação em banco limpo
- [ ] Verificar idempotência (não reaplicar se já existe)
- [ ] Documentar no README como rodar migrations manualmente

**Critério de Aceite:** Migration aplicada automaticamente no startup

---

### US-011: Configurar Flyway
- [ ] Adicionar dependency `flyway-core` no `pom.xml`
- [ ] Configurar `spring.flyway.enabled=true`
- [ ] Configurar `spring.flyway.baseline-on-migrate=true`
- [ ] Configurar `spring.flyway.locations=classpath:db/migration`
- [ ] Testar startup com banco limpo
- [ ] Testar startup com migrations já aplicadas
- [ ] Verificar tabela `flyway_schema_history` no banco
- [ ] Adicionar logs de Flyway no startup

**Critério de Aceite:** Flyway executa migrations automaticamente

---

## Sprint 2: Core Features (Semanas 3-4)

### US-007: Gerador de Códigos Base62
- [ ] Criar classe `CodeGenerator` no pacote `com.nanolink.service`
- [ ] Definir charset Base62: "0-9a-zA-Z" (62 caracteres)
- [ ] Usar `SecureRandom` para geração criptograficamente segura
- [ ] Implementar método `generate()` retornando String de 6 chars
- [ ] Externalizar comprimento do código (`code.length=6`)
- [ ] Adicionar anotação `@Service`
- [ ] Criar testes unitários:
  - [ ] Código tem comprimento correto
  - [ ] Código contém apenas caracteres Base62
  - [ ] 1000 códigos gerados são únicos
  - [ ] Distribuição uniforme de caracteres
- [ ] Adicionar JavaDoc explicando algoritmo

**Critério de Aceite:** Gerador produz códigos aleatórios únicos Base62

---

### US-008: Lógica de Retry em Colisão
- [ ] Criar exception `CodeGenerationException`
- [ ] Configurar `code.generation.max-retries=3`
- [ ] Implementar loop de retry em `UrlService`
- [ ] Chamar `codeGenerator.generate()`
- [ ] Verificar unicidade com `urlRepository.existsByCode()`
- [ ] Se existir, incrementar contador e retry
- [ ] Após 3 tentativas, lançar `CodeGenerationException`
- [ ] Adicionar log WARNING a cada colisão
- [ ] Adicionar métrica customizada `nanolink.code.generation.collisions`
- [ ] Criar testes:
  - [ ] Sucesso na 1ª tentativa
  - [ ] Colisão na 1ª, sucesso na 2ª
  - [ ] Falha após 3 tentativas
  - [ ] Métrica é incrementada corretamente

**Critério de Aceite:** Sistema resiliente a colisões com max 3 retries

---

### US-009: Service Layer - UrlService
- [ ] Criar classe `UrlService` no pacote `com.nanolink.service`
- [ ] Injetar `UrlRepository` via construtor
- [ ] Injetar `CodeGenerator` via construtor
- [ ] Configurar base URL (`app.base-url=http://localhost:8080`)
- [ ] Implementar método `shortenUrl(String originalUrl)`
  - [ ] Gerar código único (com retry)
  - [ ] Criar `UrlEntity`
  - [ ] Salvar no repositório
  - [ ] Construir e retornar `ShortenUrlResponse`
- [ ] Implementar método `getOriginalUrlAndIncrementCount(String code)`
  - [ ] Buscar por código
  - [ ] Se não encontrar, lançar `UrlNotFoundException`
  - [ ] Incrementar contador atomicamente
  - [ ] Retornar `originalUrl`
  - [ ] Marcar como `@Transactional`
- [ ] Implementar método `getStats(String code)`
  - [ ] Buscar por código
  - [ ] Se não encontrar, lançar `UrlNotFoundException`
  - [ ] Mapear para `UrlStatsResponse`
  - [ ] Retornar DTO
- [ ] Criar testes unitários com Mockito
- [ ] Criar testes de integração com banco real

**Critério de Aceite:** Service Layer orquestra toda lógica de negócio

---

### US-004: Endpoint POST /api/shorten
- [ ] Criar record `ShortenUrlRequest` em `com.nanolink.dto.request`
  - [ ] Adicionar validação `@NotBlank`
  - [ ] Adicionar validação `@Pattern(regexp="^https?://.*")`
  - [ ] Adicionar validação `@Size(max=2048)`
- [ ] Criar record `ShortenUrlResponse` em `com.nanolink.dto.response`
  - [ ] Campos: code, shortUrl, originalUrl, createdAt
  - [ ] Usar `@JsonFormat` para timestamps
- [ ] Criar classe `UrlController` em `com.nanolink.controller`
- [ ] Injetar `UrlService` via construtor
- [ ] Implementar método `shortenUrl(@Valid @RequestBody ...)`
  - [ ] Chamar `urlService.shortenUrl()`
  - [ ] Retornar `ResponseEntity.created()` com header Location
  - [ ] Status HTTP 201
- [ ] Criar testes com MockMvc:
  - [ ] POST com URL válida retorna 201
  - [ ] Response contém todos os campos
  - [ ] Header Location está presente
  - [ ] POST com URL vazia retorna 400
  - [ ] POST com URL sem protocolo retorna 400
  - [ ] POST com URL > 2048 chars retorna 400

**Critério de Aceite:** Endpoint encurta URLs e valida input corretamente

---

### US-005: Endpoint GET /{code}
- [ ] Implementar método `redirect(@PathVariable String code)`
- [ ] Chamar `urlService.getOriginalUrlAndIncrementCount(code)`
- [ ] Criar `RedirectView` com URL original
- [ ] Configurar status HTTP 302 (Found)
- [ ] Retornar `RedirectView`
- [ ] Criar exception handler para `UrlNotFoundException`
  - [ ] Retornar 404 Not Found
  - [ ] Retornar `ErrorResponse` com mensagem
- [ ] Criar testes com MockMvc:
  - [ ] GET com código existente retorna 302
  - [ ] Header Location aponta para URL original
  - [ ] Contador é incrementado
  - [ ] GET com código inexistente retorna 404
  - [ ] Múltiplos GETs incrementam contador corretamente
- [ ] Testar concorrência com múltiplas threads

**Critério de Aceite:** Redirecionamento funciona e incrementa contador

---

## Sprint 3: Analytics e CI/CD (Semanas 5-6)

### US-006: Endpoint GET /api/stats/{code}
- [ ] Criar record `UrlStatsResponse` em `com.nanolink.dto.response`
  - [ ] Campos: code, shortUrl, originalUrl, accessCount, createdAt, lastAccessedAt
- [ ] Implementar método `getStats(@PathVariable String code)`
- [ ] Chamar `urlService.getStats(code)`
- [ ] Retornar `ResponseEntity.ok(response)`
- [ ] Criar testes com MockMvc:
  - [ ] GET stats de código existente retorna 200
  - [ ] Response contém todos os campos
  - [ ] accessCount é preciso
  - [ ] lastAccessedAt pode ser null
  - [ ] GET stats de código inexistente retorna 404

**Critério de Aceite:** Estatísticas são retornadas corretamente

---

### US-012: Workflow de Testes Automatizados
- [ ] Criar arquivo `.github/workflows/ci.yml`
- [ ] Configurar trigger em `push` e `pull_request` para branch `main`
- [ ] Adicionar job `test` com:
  - [ ] Checkout do código
  - [ ] Setup Java 21
  - [ ] Cache de dependências Maven
  - [ ] Service container PostgreSQL 16
  - [ ] Executar `mvn clean test`
  - [ ] Upload de relatório JaCoCo como artifact
- [ ] Configurar matrix strategy para testar Java 17 e 21
- [ ] Adicionar badge de status no README
- [ ] Testar workflow fazendo push de teste
- [ ] Verificar que testes de integração usam PostgreSQL real

**Critério de Aceite:** CI roda testes automaticamente em cada push

---

### US-013: Workflow de Build e Docker
- [ ] Criar job `build` dependente de `test`
- [ ] Executar `mvn clean package -DskipTests`
- [ ] Verificar que JAR foi gerado em `target/`
- [ ] Executar `docker build -t nanolink:latest .`
- [ ] Adicionar tags:
  - [ ] `latest` para último commit em main
  - [ ] SHA do commit (ex: `a1b2c3d`)
  - [ ] Versão semântica se for release tag
- [ ] Configurar login no GitHub Container Registry
- [ ] Executar `docker push` para ghcr.io
- [ ] Adicionar cache de layers do Docker
- [ ] Testar build localmente
- [ ] Verificar que imagem está em ghcr.io/magacho/nanolink

**Critério de Aceite:** Imagem Docker é buildada e publicada automaticamente

---

### US-014: Deploy Automático em Desenvolvimento
- [ ] Criar GitHub Environment "development"
- [ ] Adicionar secrets:
  - [ ] `DEV_SSH_HOST`
  - [ ] `DEV_SSH_USER`
  - [ ] `DEV_SSH_KEY`
- [ ] Criar job `deploy` dependente de `build`
- [ ] Executar SSH no servidor de dev
- [ ] Executar `docker-compose pull`
- [ ] Executar `docker-compose up -d`
- [ ] Adicionar step de health check:
  - [ ] Aguardar até 60s
  - [ ] Fazer GET /actuator/health
  - [ ] Verificar status "UP"
- [ ] Se falhar, executar rollback:
  - [ ] Reverter para versão anterior
  - [ ] Notificar time
- [ ] Testar deploy fazendo push em main
- [ ] Verificar que aplicação reiniciou com nova versão

**Critério de Aceite:** Deploy automático funciona com health check e rollback

---

## Tarefas Transversais (Todas as Sprints)

### Documentação
- [ ] Criar/Atualizar README.md com:
  - [ ] Instruções de setup local
  - [ ] Como rodar com Docker Compose
  - [ ] Como executar testes
  - [ ] Como contribuir
- [ ] Adicionar JavaDoc em todas as classes públicas
- [ ] Documentar cada ADR tomado
- [ ] Criar CHANGELOG.md

### Qualidade de Código
- [ ] Configurar SonarQube (opcional)
- [ ] Garantir cobertura de testes > 80%
- [ ] Resolver todos os warnings do compilador
- [ ] Seguir convenções de código Java
- [ ] Nenhum uso de Lombok

### Observabilidade
- [ ] Configurar Actuator endpoints
- [ ] Adicionar métricas customizadas:
  - [ ] `nanolink.code.generation.collisions`
  - [ ] `nanolink.url.shorten.total`
  - [ ] `nanolink.url.redirect.total`
- [ ] Configurar logs estruturados
- [ ] Adicionar health checks customizados

### Segurança
- [ ] Scan de vulnerabilidades com Trivy
- [ ] Validar todos os inputs
- [ ] Usar prepared statements (JPA já faz isso)
- [ ] Configurar CORS adequadamente

### Infraestrutura
- [ ] Criar `docker-compose.yml` para ambiente local
- [ ] Criar `.env.example` com variáveis necessárias
- [ ] Configurar volumes para persistência do PostgreSQL
- [ ] Documentar requisitos de sistema

---

## Definition of Done (DoD)

Cada user story só é considerada completa quando:

- [ ] Código implementado e commitado
- [ ] Testes unitários escritos e passando
- [ ] Testes de integração escritos e passando
- [ ] Cobertura de testes > 80% para novos códigos
- [ ] Code review aprovado por peer
- [ ] Documentação atualizada (JavaDoc + README)
- [ ] Pipeline CI/CD passando
- [ ] Testado manualmente em ambiente local
- [ ] Issue no GitHub fechada com resumo

---

## Métricas de Progresso

### Por Sprint

| Sprint | User Stories | Story Points | Status |
|--------|--------------|--------------|--------|
| Sprint 1 | US-001 a US-011 | 10 | ⬜ Não iniciado |
| Sprint 2 | US-007, US-008, US-009, US-004, US-005 | 18 | ⬜ Não iniciado |
| Sprint 3 | US-006, US-012, US-013, US-014 | 20 | ⬜ Não iniciado |

**Total de Story Points:** 48

---

## Issues no GitHub

Para cada User Story, criar issue com:

**Template:**
```markdown
## US-XXX: [Título]

**Como** [persona]
**Eu quero** [ação]
**Para que** [benefício]

### Acceptance Criteria
[Copiar critérios Gherkin do PRD]

### Tasks
- [ ] Task 1
- [ ] Task 2
...

### Dependencies
- #issue-number (se houver)

### Story Points
X pontos

---
Labels: user-story, sprint-X, ai-generated
Assignee: @dev-team
Milestone: Sprint X
```

---

## Comandos Úteis

### Desenvolvimento Local
```bash
# Subir banco de dados
docker-compose up -d postgres

# Rodar aplicação
./mvnw spring-boot:run

# Rodar testes
./mvnw test

# Gerar relatório de cobertura
./mvnw test jacoco:report

# Build JAR
./mvnw clean package
```

### Docker
```bash
# Build imagem
docker build -t nanolink:local .

# Rodar container
docker run -p 8080:8080 nanolink:local

# Subir stack completa
docker-compose up -d
```

### GitHub CLI
```bash
# Criar issue
gh issue create --title "US-001: Schema" --body "..." --label "user-story"

# Listar issues
gh issue list

# Fechar issue
gh issue close 123 --comment "Implementado com sucesso"
```

---

## Riscos e Mitigações

| Risco | Probabilidade | Impacto | Mitigação |
|-------|--------------|---------|-----------|
| Colisões frequentes de código | Baixa | Alto | Algoritmo Base62 com 56B combinações + retry |
| Performance do PostgreSQL | Média | Alto | Índices otimizados + connection pool |
| Falha no CI/CD | Média | Médio | Testes locais antes de push + rollback automático |
| Falta de cobertura de testes | Alta | Médio | Gatilho de qualidade (> 80%) no CI |

---

## Contatos

| Dúvida sobre | Contatar |
|--------------|----------|
| Requisitos de negócio | @Product |
| Arquitetura técnica | @Architect |
| Implementação de código | @Dev |
| Infraestrutura e deploy | @DevOps |
| Estratégia de testes | @QA |

---

> *Generated by Claude Code - @Product*
> *Última atualização: 2026-01-15*
