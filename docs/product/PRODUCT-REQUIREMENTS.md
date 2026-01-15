# NanoLink MVP - Product Requirements Document (PRD)

**Projeto:** NanoLink - Serviço de Encurtamento de URLs
**Versão:** 1.0 (MVP)
**Data:** 2026-01-15
**Product Manager:** @Product

---

## Índice

1. [Visão Geral do Produto](#visão-geral-do-produto)
2. [Objetivos de Negócio](#objetivos-de-negócio)
3. [Personas](#personas)
4. [Épicos e User Stories](#épicos-e-user-stories)
5. [Regras de Negócio](#regras-de-negócio)
6. [Priorização](#priorização)

---

## Visão Geral do Produto

O **NanoLink** é um serviço de encurtamento de URLs que permite a usuários transformar URLs longas em links curtos e rastreáveis. O MVP foca nas funcionalidades essenciais para validação do produto no mercado.

### Proposta de Valor

> "Transforme URLs longas em links curtos e rastreáveis em menos de 1 segundo, sem necessidade de cadastro."

### Métricas de Sucesso (MVP)

- **Tempo de resposta**: < 200ms para encurtamento, < 100ms para redirecionamento
- **Disponibilidade**: > 99% de uptime
- **Taxa de adoção**: 100 URLs/dia no primeiro mês
- **Taxa de erro**: < 0.1% de falhas na geração de códigos únicos

---

## Objetivos de Negócio

### Objetivos Primários (MVP)
1. Validar demanda por serviço de encurtamento de URLs
2. Estabelecer base técnica sólida e escalável
3. Coletar métricas de uso para iterações futuras

### Objetivos Secundários (Post-MVP)
1. Implementar analytics avançados
2. Adicionar autenticação de usuários
3. Oferecer planos premium com features customizadas

---

## Personas

### Persona 1: Maria - Marketing Digital
- **Idade**: 28 anos
- **Função**: Analista de Marketing
- **Necessidades**:
  - Compartilhar links em redes sociais com caracteres limitados
  - Rastrear quantos cliques seus links recebem
  - URLs que pareçam confiáveis
- **Dores**:
  - URLs longas quebram layout de posts
  - Falta de visibilidade sobre performance de campanhas

### Persona 2: João - Desenvolvedor
- **Idade**: 32 anos
- **Função**: Engenheiro de Software
- **Necessidades**:
  - API RESTful bem documentada
  - Redirecionamentos rápidos (< 100ms)
  - Código open-source para self-hosting
- **Dores**:
  - Serviços proprietários com vendor lock-in
  - Falta de controle sobre dados

### Persona 3: Ana - Usuário Final
- **Idade**: 22 anos
- **Função**: Estudante
- **Necessidades**:
  - Encurtar URLs rapidamente
  - Não precisar criar conta
  - Interface simples
- **Dores**:
  - Serviços complexos com muitos passos
  - Obrigatoriedade de cadastro

---

## Épicos e User Stories

## [EPIC-001] Modelo de Domínio - Entidade URL

**Epic Goal:** Estabelecer o modelo de dados fundamental para armazenar URLs encurtadas e suas estatísticas.

**Business Value:** Base de dados estruturada permite confiabilidade, auditoria e escalabilidade do sistema.

**Success Metrics:**
- 100% de integridade referencial (nenhum código duplicado)
- Tempo de consulta por código < 5ms
- Suporte para 10+ milhões de URLs sem degradação

**Prioridade:** CRITICAL - Sem isso, nenhuma funcionalidade pode ser implementada

---

### [US-001] Definir Schema da Entidade URL

**Como** arquiteto de dados
**Eu quero** definir o schema da tabela `urls` no PostgreSQL
**Para que** possamos armazenar URLs encurtadas com integridade e rastreabilidade

**Acceptance Criteria:**

```gherkin
Feature: Schema da Tabela URLs

  Scenario: Criar tabela com todos os campos necessários
    Given o banco de dados PostgreSQL está rodando
    When executo a migration Flyway V1__create_urls_table.sql
    Then a tabela "urls" deve ser criada com sucesso
    And deve ter as colunas: id, code, original_url, access_count, created_at, updated_at, last_accessed_at
    And a coluna "id" deve ser BIGSERIAL PRIMARY KEY
    And a coluna "code" deve ter constraint UNIQUE
    And a coluna "access_count" deve ter default 0

  Scenario: Índices de performance estão criados
    Given a tabela "urls" existe
    When verifico os índices da tabela
    Then deve existir índice único em "code"
    And deve existir índice em "created_at DESC"
    And deve existir índice em "access_count DESC"

  Scenario: Trigger de updated_at funciona
    Given existe uma URL com code "test123"
    When atualizo o campo "access_count" da URL
    Then o campo "updated_at" deve ser atualizado automaticamente
    And o novo valor de "updated_at" deve ser maior que o anterior
```

**Dependencies:**
- PostgreSQL 16 instalado e configurado
- Flyway configurado no Spring Boot

**Technical Notes:**
- Usar BIGSERIAL para suportar > 9 quintilhões de registros
- VARCHAR(20) para `code` permite códigos de 6-20 caracteres
- TEXT para `original_url` suporta URLs de até 2048 caracteres
- Trigger PL/pgSQL para auto-update de `updated_at`

**Story Points:** 3

---

### [US-002] Implementar JPA Entity para URL

**Como** desenvolvedor backend
**Eu quero** criar a entidade JPA `UrlEntity` sem Lombok
**Para que** possamos mapear objetos Java para a tabela PostgreSQL de forma explícita

**Acceptance Criteria:**

```gherkin
Feature: Entidade JPA UrlEntity

  Scenario: Entity está corretamente mapeada
    Given a classe UrlEntity existe no pacote com.nanolink.entity
    When inspeciono a anotação @Entity
    Then a tabela deve estar mapeada como "urls"
    And todos os campos devem ter anotações @Column corretas
    And o campo "id" deve ter @GeneratedValue com IDENTITY strategy

  Scenario: Getters e Setters explícitos funcionam
    Given criei uma instância de UrlEntity
    When chamo setCode("abc123")
    And chamo getCode()
    Then deve retornar "abc123"
    And não deve haver dependência de Lombok

  Scenario: Método incrementAccessCount atualiza corretamente
    Given uma UrlEntity com accessCount = 5
    When chamo incrementAccessCount()
    Then accessCount deve ser 6
    And lastAccessedAt deve ser atualizado para now()

  Scenario: Callbacks JPA funcionam
    Given uma nova UrlEntity sem timestamps
    When salvo a entidade no repositório
    Then @PrePersist deve setar createdAt
    And @PrePersist deve setar updatedAt
    And ambos devem ter valores de LocalDateTime.now()
```

**Dependencies:**
- Schema PostgreSQL criado (US-001)
- Spring Data JPA configurado

**Technical Notes:**
- Não usar Lombok conforme diretriz do projeto
- Usar LocalDateTime para timestamps
- Implementar método de negócio `incrementAccessCount()` na entity
- Usar @PrePersist e @PreUpdate para callbacks

**Story Points:** 2

---

### [US-003] Criar Repository JPA

**Como** desenvolvedor backend
**Eu quero** criar a interface `UrlRepository` com queries customizadas
**Para que** possamos acessar dados de URLs de forma eficiente

**Acceptance Criteria:**

```gherkin
Feature: UrlRepository com queries customizadas

  Scenario: Métodos básicos do JpaRepository funcionam
    Given UrlRepository extends JpaRepository<UrlEntity, Long>
    When chamo urlRepository.save(urlEntity)
    Then a URL deve ser persistida no banco
    And deve retornar a entity com ID gerado

  Scenario: Verificar existência de código único
    Given existem 3 URLs no banco com codes "aaa111", "bbb222", "ccc333"
    When chamo urlRepository.existsByCode("bbb222")
    Then deve retornar true
    When chamo urlRepository.existsByCode("zzz999")
    Then deve retornar false

  Scenario: Buscar URL por código
    Given existe uma URL com code "test123" e originalUrl "https://example.com"
    When chamo urlRepository.findByCode("test123")
    Then deve retornar Optional<UrlEntity> com a URL
    And originalUrl deve ser "https://example.com"

  Scenario: Incrementar contador atomicamente
    Given existe uma URL com code "popular" e accessCount = 100
    When chamo urlRepository.incrementAccessCount("popular")
    Then deve executar UPDATE nativo SQL
    And accessCount deve ser incrementado para 101
    And lastAccessedAt deve ser atualizado
    And deve retornar 1 (número de linhas afetadas)

  Scenario: Tentativa de incrementar código inexistente
    Given não existe URL com code "ghost"
    When chamo urlRepository.incrementAccessCount("ghost")
    Then deve retornar 0 (nenhuma linha afetada)
```

**Dependencies:**
- UrlEntity implementada (US-002)
- PostgreSQL rodando com dados de teste

**Technical Notes:**
- Usar @Query com UPDATE nativo para `incrementAccessCount`
- Marcar query de update com @Modifying
- Retornar `int` do update para indicar sucesso (1) ou falha (0)
- Testar com Testcontainers para PostgreSQL real

**Story Points:** 3

---

## [EPIC-002] Endpoints REST - API do NanoLink

**Epic Goal:** Implementar API RESTful completa para encurtamento, redirecionamento e estatísticas de URLs.

**Business Value:** Interface HTTP permite integração fácil com qualquer cliente (browser, mobile, scripts).

**Success Metrics:**
- 100% de aderência aos contratos definidos no ADR-004
- Latência P95 < 200ms para POST /api/shorten
- Latência P95 < 100ms para GET /{code}
- Taxa de erro < 1% em produção

**Prioridade:** CRITICAL

---

### [US-004] Endpoint POST /api/shorten

**Como** usuário do NanoLink
**Eu quero** enviar uma URL longa via POST
**Para que** eu receba um link curto como resposta

**Acceptance Criteria:**

```gherkin
Feature: Encurtar URL via API

  Scenario: Encurtamento bem-sucedido
    Given a API está rodando em http://localhost:8080
    And o banco de dados está acessível
    When faço POST para /api/shorten
    And envio JSON {"originalUrl": "https://example.com/very-long-url"}
    Then recebo status HTTP 201 Created
    And recebo header Location com a URL curta
    And recebo JSON response com campos: code, shortUrl, originalUrl, createdAt
    And o campo "code" deve ter 6 caracteres alfanuméricos
    And o campo "shortUrl" deve ser "http://localhost:8080/{code}"
    And o campo "originalUrl" deve ser "https://example.com/very-long-url"

  Scenario: Validação de URL vazia
    Given a API está rodando
    When faço POST para /api/shorten
    And envio JSON {"originalUrl": ""}
    Then recebo status HTTP 400 Bad Request
    And recebo JSON error com message "URL cannot be empty"

  Scenario: Validação de URL sem protocolo
    Given a API está rodando
    When faço POST para /api/shorten
    And envio JSON {"originalUrl": "example.com"}
    Then recebo status HTTP 400 Bad Request
    And recebo JSON error com message "URL must start with http:// or https://"

  Scenario: Validação de URL muito longa
    Given a API está rodando
    When faço POST para /api/shorten
    And envio JSON com originalUrl de 2049 caracteres
    Then recebo status HTTP 400 Bad Request
    And recebo JSON error com message "URL must not exceed 2048 characters"

  Scenario: Erro ao gerar código único após 3 tentativas
    Given o banco já tem códigos que causam 3 colisões consecutivas
    When faço POST para /api/shorten
    And envio JSON {"originalUrl": "https://example.com/test"}
    Then recebo status HTTP 500 Internal Server Error
    And recebo JSON error com message "Failed to generate unique code after 3 attempts"
```

**Dependencies:**
- UrlService implementado com lógica de encurtamento (US-007)
- UrlRepository funcionando (US-003)
- Bean Validation configurado

**Technical Notes:**
- Usar @Valid para validação automática do DTO
- Retornar ResponseEntity.created() com header Location
- DTO deve usar Java Records
- Validation annotations: @NotBlank, @Pattern, @Size

**Story Points:** 5

---

### [US-005] Endpoint GET /{code}

**Como** usuário que clica em um link curto
**Eu quero** ser redirecionado automaticamente para a URL original
**Para que** eu acesse o conteúdo desejado sem passos extras

**Acceptance Criteria:**

```gherkin
Feature: Redirecionamento automático

  Scenario: Redirecionamento bem-sucedido
    Given existe URL com code "abc123" e originalUrl "https://example.com"
    When faço GET para http://localhost:8080/abc123
    Then recebo status HTTP 302 Found
    And recebo header Location: "https://example.com"
    And sou redirecionado automaticamente para https://example.com
    And o contador accessCount da URL deve ser incrementado
    And o campo lastAccessedAt deve ser atualizado

  Scenario: Código não encontrado
    Given não existe URL com code "ghost"
    When faço GET para http://localhost:8080/ghost
    Then recebo status HTTP 404 Not Found
    And recebo JSON error com message "Short URL not found: ghost"

  Scenario: Múltiplos acessos incrementam contador
    Given existe URL com code "popular" e accessCount = 0
    When faço GET para /popular (1ª vez)
    And faço GET para /popular (2ª vez)
    And faço GET para /popular (3ª vez)
    Then accessCount deve ser 3
    And todas as requisições devem retornar 302 Found
```

**Dependencies:**
- UrlService.getOriginalUrlAndIncrementCount() implementado (US-008)
- UrlRepository.incrementAccessCount() funcionando (US-003)

**Technical Notes:**
- Usar RedirectView com HttpStatus.FOUND (302)
- NÃO usar 301 (permanente) para permitir mudanças futuras
- Incremento deve ser atômico (uso de @Transactional)
- Testar concorrência com múltiplas threads

**Story Points:** 3

---

### [US-006] Endpoint GET /api/stats/{code}

**Como** usuário que criou um link curto
**Eu quero** visualizar estatísticas de acesso
**Para que** eu saiba quantas vezes meu link foi clicado

**Acceptance Criteria:**

```gherkin
Feature: Estatísticas de acesso

  Scenario: Visualizar stats de URL existente
    Given existe URL com:
      | code           | abc123                     |
      | originalUrl    | https://example.com        |
      | accessCount    | 42                         |
      | createdAt      | 2026-01-15T10:00:00Z       |
      | lastAccessedAt | 2026-01-15T18:30:00Z       |
    When faço GET para /api/stats/abc123
    Then recebo status HTTP 200 OK
    And recebo JSON com campos: code, shortUrl, originalUrl, accessCount, createdAt, lastAccessedAt
    And accessCount deve ser 42
    And createdAt deve ser "2026-01-15T10:00:00Z"
    And lastAccessedAt deve ser "2026-01-15T18:30:00Z"

  Scenario: Stats de código não encontrado
    Given não existe URL com code "ghost"
    When faço GET para /api/stats/ghost
    Then recebo status HTTP 404 Not Found
    And recebo JSON error com message "Short URL not found: ghost"

  Scenario: Stats de URL nunca acessada
    Given existe URL com code "new123" criada recentemente
    And accessCount é 0
    And lastAccessedAt é null
    When faço GET para /api/stats/new123
    Then recebo status HTTP 200 OK
    And accessCount deve ser 0
    And lastAccessedAt deve ser null
```

**Dependencies:**
- UrlService.getStats() implementado (US-009)
- UrlRepository.findByCode() funcionando (US-003)

**Technical Notes:**
- Response DTO deve incluir todos os campos de auditoria
- Formato de timestamp ISO-8601 com @JsonFormat
- Permitir que lastAccessedAt seja null
- Cache HTTP pode ser adicionado em versão futura

**Story Points:** 2

---

## [EPIC-003] Lógica de Encurtamento de URLs

**Epic Goal:** Implementar algoritmo robusto para geração de códigos únicos curtos e seguros.

**Business Value:** Geração confiável de códigos garante unicidade e previne colisões.

**Success Metrics:**
- Taxa de colisão < 0.01% (1 em 10.000)
- Tempo de geração < 50ms incluindo retry
- 100% de códigos únicos (nenhuma duplicação no banco)

**Prioridade:** CRITICAL

---

### [US-007] Implementar Gerador de Códigos Base62

**Como** desenvolvedor do NanoLink
**Eu quero** criar um gerador de códigos aleatórios Base62
**Para que** possamos criar identificadores curtos, legíveis e URL-safe

**Acceptance Criteria:**

```gherkin
Feature: Gerador de códigos Base62

  Scenario: Gerar código de 6 caracteres
    Given o serviço CodeGenerator está configurado com length=6
    When chamo codeGenerator.generate()
    Then recebo uma string de 6 caracteres
    And todos os caracteres devem estar no conjunto [a-zA-Z0-9]
    And não deve conter caracteres especiais como - ou _

  Scenario: Códigos são aleatórios
    Given o serviço CodeGenerator está configurado
    When gero 1000 códigos
    Then todos devem ser diferentes entre si
    And a distribuição de caracteres deve ser uniforme
    And não deve haver padrões previsíveis

  Scenario: Configurar comprimento customizado
    Given o serviço CodeGenerator está configurado com length=8
    When chamo codeGenerator.generate()
    Then recebo uma string de 8 caracteres

  Scenario: Base62 cobre todos os caracteres esperados
    Given gero 10.000 códigos
    When analiso o conjunto de caracteres únicos
    Then deve conter todas as 62 possibilidades:
      | Tipo       | Range      | Count |
      | Dígitos    | 0-9        | 10    |
      | Minúsculas | a-z        | 26    |
      | Maiúsculas | A-Z        | 26    |
```

**Dependencies:**
- Java SecureRandom para geração criptograficamente segura
- Configuração externalizada (application.properties)

**Technical Notes:**
- Usar SecureRandom ao invés de Random para segurança
- Charset Base62: "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
- 6 caracteres = 62^6 = 56,8 bilhões de combinações
- Não usar Base64 devido a caracteres problemáticos (+, /, =)

**Story Points:** 3

---

### [US-008] Implementar Lógica de Retry em Colisão

**Como** desenvolvedor do NanoLink
**Eu quero** implementar retry automático quando houver colisão de códigos
**Para que** o sistema seja resiliente mesmo com alta taxa de uso

**Acceptance Criteria:**

```gherkin
Feature: Retry em caso de colisão de código

  Scenario: Geração bem-sucedida na primeira tentativa
    Given o banco de dados está vazio
    When chamo urlService.shortenUrl("https://example.com")
    Then um código único deve ser gerado na 1ª tentativa
    And o retry não deve ser acionado
    And a URL deve ser salva com sucesso

  Scenario: Colisão na primeira tentativa, sucesso na segunda
    Given o código "abc123" já existe no banco
    And o próximo código gerado será "abc123" (forçado em teste)
    When chamo urlService.shortenUrl("https://example.com")
    Then a 1ª tentativa detecta colisão via existsByCode()
    And uma 2ª tentativa gera novo código "xyz789"
    And a URL é salva com código "xyz789"
    And log de WARNING é emitido sobre colisão

  Scenario: Falha após 3 tentativas (máximo de retries)
    Given simulo que todas as 3 tentativas geram códigos existentes
    When chamo urlService.shortenUrl("https://example.com")
    Then após 3 tentativas falharem
    Then uma CodeGenerationException deve ser lançada
    And a mensagem deve ser "Failed to generate unique code after 3 attempts"
    And a URL não deve ser salva no banco

  Scenario: Métrica de colisões é incrementada
    Given o contador de colisões está em 0
    When ocorre uma colisão
    Then a métrica "nanolink.code.generation.collisions" deve ser incrementada
    And deve estar disponível no /actuator/metrics
```

**Dependencies:**
- CodeGenerator implementado (US-007)
- UrlRepository.existsByCode() funcionando (US-003)
- Micrometer configurado para métricas

**Technical Notes:**
- Max retries configurável via application.properties (default: 3)
- Usar while loop com contador ao invés de recursão
- Logar cada tentativa com nível DEBUG
- Logar colisões com nível WARNING
- Lançar CodeGenerationException customizada após max retries

**Story Points:** 5

---

### [US-009] Service Layer - UrlService

**Como** desenvolvedor backend
**Eu quero** criar a camada de serviço `UrlService` com toda lógica de negócio
**Para que** controllers apenas orquestrem e não contenham regras

**Acceptance Criteria:**

```gherkin
Feature: UrlService com lógica de negócio

  Scenario: shortenUrl() integra geração e persistência
    Given UrlService está corretamente injetado com dependencies
    When chamo urlService.shortenUrl("https://example.com/long-url")
    Then deve gerar código único via CodeGenerator
    And deve verificar unicidade via UrlRepository.existsByCode()
    And deve criar nova UrlEntity
    And deve salvar via UrlRepository.save()
    And deve construir ShortenUrlResponse com shortUrl completa
    And deve retornar o response DTO

  Scenario: getOriginalUrlAndIncrementCount() é transacional
    Given existe URL com code "test123"
    When chamo urlService.getOriginalUrlAndIncrementCount("test123")
    Then deve buscar URL via findByCode()
    And deve incrementar contador atomicamente
    And deve retornar a originalUrl como String
    And operação deve ser @Transactional

  Scenario: getOriginalUrlAndIncrementCount() lança exceção se não encontrar
    Given não existe URL com code "ghost"
    When chamo urlService.getOriginalUrlAndIncrementCount("ghost")
    Then deve lançar UrlNotFoundException
    And a mensagem deve ser "Short URL not found: ghost"

  Scenario: getStats() retorna DTO completo
    Given existe URL com code "stats123"
    When chamo urlService.getStats("stats123")
    Then deve buscar URL via findByCode()
    And deve mapear entity para UrlStatsResponse
    And deve incluir todos os campos: code, shortUrl, originalUrl, accessCount, createdAt, lastAccessedAt
    And deve retornar o response DTO

  Scenario: Injeção de dependências funciona
    Given UrlService depende de UrlRepository e CodeGenerator
    When Spring Boot inicializa o contexto
    Then as dependências devem ser injetadas via construtor
    And não deve usar @Autowired em campos
```

**Dependencies:**
- UrlRepository (US-003)
- CodeGenerator (US-007)
- DTOs de Request e Response

**Technical Notes:**
- Usar constructor injection para testabilidade
- Método de incremento deve ser @Transactional
- Construir shortUrl completa usando configuração (base URL)
- Mapear exceptions de repository para exceptions customizadas

**Story Points:** 5

---

## [EPIC-004] Database Migrations com Flyway

**Epic Goal:** Implementar versionamento de schema com Flyway para garantir evolução controlada do banco.

**Business Value:** Migrations automatizadas previnem erros manuais e facilitam deploys em múltiplos ambientes.

**Success Metrics:**
- 100% de sucesso em aplicar migrations em ambientes limpos
- Zero rollbacks manuais necessários
- Tempo de migration < 5 segundos

**Prioridade:** HIGH

---

### [US-010] Migration V1 - Criar Tabela URLs

**Como** DBA ou DevOps
**Eu quero** criar a migration inicial do banco de dados
**Para que** o schema seja criado automaticamente no startup

**Acceptance Criteria:**

```gherkin
Feature: Flyway Migration V1

  Scenario: Aplicar migration em banco limpo
    Given o banco de dados PostgreSQL está rodando
    And não existem tabelas criadas
    And Flyway está configurado com baseline-on-migrate=true
    When a aplicação Spring Boot inicia
    Then Flyway deve aplicar V1__create_urls_table.sql
    And a tabela "urls" deve ser criada
    And os índices devem ser criados
    And a função e trigger de updated_at devem ser criados
    And a tabela flyway_schema_history deve registrar a migration

  Scenario: Verificar integridade da migration
    Given a migration V1 foi aplicada
    When consulto a estrutura da tabela urls
    Then deve ter 7 colunas: id, code, original_url, access_count, created_at, updated_at, last_accessed_at
    And os tipos devem estar corretos conforme ADR-002
    And constraints UNIQUE e NOT NULL devem existir

  Scenario: Migration é idempotente
    Given a migration V1 já foi aplicada
    When a aplicação reinicia
    Then Flyway deve detectar que V1 já está aplicada
    And não deve tentar reaplicar
    And a aplicação deve iniciar normalmente

  Scenario: Rollback manual é possível
    Given a migration V1 foi aplicada
    When executo DROP TABLE urls CASCADE;
    And deleto registro de V1 da flyway_schema_history
    And reinicio a aplicação
    Then a migration deve ser reaplicada com sucesso
```

**Dependencies:**
- Flyway dependency no pom.xml
- PostgreSQL rodando e acessível
- Configuração correta do datasource

**Technical Notes:**
- Arquivo: src/main/resources/db/migration/V1__create_urls_table.sql
- Nomenclatura obrigatória: V{versão}__{descrição}.sql
- Incluir INSERT de dados de exemplo para testes
- Testar em PostgreSQL 16 (mesma versão de produção)

**Story Points:** 3

---

### [US-011] Configurar Flyway no Spring Boot

**Como** desenvolvedor backend
**Eu quero** configurar Flyway no application.properties
**Para que** migrations sejam executadas automaticamente

**Acceptance Criteria:**

```gherkin
Feature: Configuração Flyway

  Scenario: Configurações básicas funcionam
    Given o arquivo application.properties existe
    When adiciono propriedades do Flyway:
      | Property                       | Value                    |
      | spring.flyway.enabled          | true                     |
      | spring.flyway.baseline-on-migrate | true                  |
      | spring.flyway.locations        | classpath:db/migration   |
    Then ao iniciar a aplicação
    And Flyway deve estar habilitado
    And deve buscar migrations em src/main/resources/db/migration

  Scenario: Baseline permite aplicar em banco existente
    Given o banco já tem tabelas de outros projetos
    And spring.flyway.baseline-on-migrate=true
    When a aplicação inicia pela primeira vez
    Then Flyway deve criar baseline na versão 0
    And depois aplicar migrations a partir da V1

  Scenario: Falha em migration impede startup
    Given existe uma migration V2 com SQL inválido
    When tento iniciar a aplicação
    Then o startup deve falhar
    And a exception deve indicar qual migration falhou
    And o estado do banco deve permanecer na versão anterior (V1)
```

**Dependencies:**
- Spring Boot 3.2.1 com Flyway auto-configuration
- PostgreSQL datasource configurado

**Technical Notes:**
- Flyway é auto-configurado pelo Spring Boot
- validate-on-migrate pode ser habilitado para ambientes de produção
- out-of-order=false garante ordem sequencial
- Considerar placeholder-replacement para ambientes diferentes

**Story Points:** 2

---

## [EPIC-005] CI/CD Pipeline com GitHub Actions

**Epic Goal:** Automatizar build, testes e deploy do NanoLink via GitHub Actions.

**Business Value:** Pipeline automatizado aumenta confiabilidade, reduz erros humanos e acelera time-to-market.

**Success Metrics:**
- 100% de commits passam por CI antes de merge
- Tempo de pipeline < 5 minutos
- Deploy automático em ambiente de desenvolvimento

**Prioridade:** HIGH

---

### [US-012] Workflow de Testes Automatizados

**Como** desenvolvedor
**Eu quero** que todos os testes rodem automaticamente no push
**Para que** bugs sejam detectados antes de chegar em produção

**Acceptance Criteria:**

```gherkin
Feature: CI Pipeline - Testes Automatizados

  Scenario: Testes rodam em cada push para main
    Given o arquivo .github/workflows/ci.yml existe
    When faço push para branch main
    Then GitHub Actions deve iniciar workflow "CI"
    And deve executar mvn test
    And deve executar testes unitários e de integração
    And deve gerar relatório JaCoCo de cobertura

  Scenario: Pipeline falha se testes falharem
    Given existe um teste falhando
    When faço push para main
    Then o workflow deve falhar
    And o status do commit deve ficar vermelho
    And deve notificar no Slack/email (futuro)

  Scenario: Múltiplas versões de Java são testadas
    Given o workflow está configurado com matrix strategy
    When o workflow executa
    Then deve testar com Java 21 (versão alvo)
    And opcionalmente testar com Java 17 para compatibilidade

  Scenario: Testes usam PostgreSQL real via services
    Given o workflow define service container para PostgreSQL
    When os testes de integração rodam
    Then devem conectar no PostgreSQL do GitHub Actions
    And não devem usar banco H2 em memória
    And devem validar migrations Flyway reais
```

**Dependencies:**
- Repositório Git configurado
- GitHub Actions habilitado
- Testes implementados (cobertos em épicos anteriores)

**Technical Notes:**
- Usar matrix para testar múltiplas versões de Java
- Service container para PostgreSQL 16
- Cache de dependências Maven para acelerar build
- Artifact do relatório JaCoCo para visualização

**Story Points:** 5

---

### [US-013] Workflow de Build e Docker

**Como** DevOps
**Eu quero** que a aplicação seja empacotada em imagem Docker automaticamente
**Para que** possamos fazer deploy consistente em qualquer ambiente

**Acceptance Criteria:**

```gherkin
Feature: CI/CD Pipeline - Build Docker

  Scenario: Build Maven e Docker após testes passarem
    Given os testes passaram com sucesso
    When o workflow de build executa
    Then deve rodar mvn clean package
    And deve gerar nanolink-mvp.jar em target/
    And deve executar docker build -t nanolink:latest
    And a imagem Docker deve ser criada com sucesso

  Scenario: Imagem Docker tem tags corretos
    Given o build foi bem-sucedido
    When verifico as tags da imagem
    Then deve ter tag "latest" para último commit
    And deve ter tag com SHA do commit (ex: nanolink:a1b2c3d)
    And deve ter tag com versão semântica se for release tag (ex: nanolink:1.0.0)

  Scenario: Push para Docker Registry
    Given a imagem foi criada com sucesso
    And o workflow está rodando em branch main
    When executo docker push
    Then a imagem deve ser enviada para GitHub Container Registry (ghcr.io)
    And deve estar disponível em ghcr.io/magacho/nanolink:latest

  Scenario: Build otimizado usa cache de layers
    Given já fiz build anteriormente
    When faço novo build com mudança apenas em código Java
    Then as layers de dependências Maven devem ser reusadas
    And apenas layers de código devem ser rebuilded
    And o tempo de build deve ser < 2 minutos
```

**Dependencies:**
- Dockerfile existente no repositório
- Secrets configurados no GitHub (GHCR_TOKEN)
- Docker buildx para multi-stage builds

**Technical Notes:**
- Multi-stage build para otimizar tamanho da imagem
- Base image: amazoncorretto:21-alpine
- Usar BuildKit cache mounts para Maven dependencies
- Scan de vulnerabilidades com Trivy (futuro)

**Story Points:** 5

---

### [US-014] Deploy Automático em Desenvolvimento

**Como** DevOps
**Eu quero** que mudanças em main sejam deployadas automaticamente em dev
**Para que** possamos testar rapidamente novas features

**Acceptance Criteria:**

```gherkin
Feature: CD Pipeline - Deploy Automático

  Scenario: Deploy em ambiente de desenvolvimento
    Given o build e testes passaram
    And a branch é main
    When o workflow de deploy executa
    Then deve fazer SSH no servidor de dev
    And deve executar docker-compose pull
    And deve executar docker-compose up -d
    And a aplicação deve reiniciar com nova versão

  Scenario: Health check após deploy
    Given o deploy foi executado
    When o workflow verifica saúde da aplicação
    Then deve fazer GET /actuator/health
    And deve aguardar até 60 segundos para aplicação ficar UP
    And se health check falhar, deve fazer rollback

  Scenario: Notificação de deploy bem-sucedido
    Given o deploy finalizou com sucesso
    When o workflow completa
    Then deve enviar notificação no Slack (futuro)
    And deve criar release note no GitHub (futuro)

  Scenario: Rollback automático em caso de falha
    Given o deploy falhou no health check
    When o workflow detecta a falha
    Then deve reverter para versão anterior
    And deve notificar o time
    And o pipeline deve falhar com exit code 1
```

**Dependencies:**
- Servidor de desenvolvimento configurado
- SSH keys no GitHub Secrets
- Docker Compose configurado no servidor
- Health check endpoint implementado

**Technical Notes:**
- Usar GitHub Environment "development" com proteção
- Secrets específicos por environment (DEV_SSH_KEY)
- Timeout de 5 minutos para deploy completo
- Considerar usar Kubernetes em versão futura

**Story Points:** 8

---

## Regras de Negócio

### RN-001: Unicidade de Códigos
**Regra:** Nenhum código pode ser duplicado no banco de dados.

**Rationale:** Códigos duplicados causariam redirecionamentos ambíguos.

**Implementação:**
- Constraint UNIQUE na coluna `code`
- Validação `existsByCode()` antes de salvar
- Retry automático em caso de colisão

---

### RN-002: Tamanho de Código
**Regra:** Códigos devem ter exatamente 6 caracteres no MVP.

**Rationale:**
- 6 caracteres = 62^6 = 56 bilhões de combinações
- Suficiente para MVP sem overhead de tamanho

**Implementação:**
- CodeGenerator configurado com length=6
- Pode ser aumentado em versões futuras se necessário

---

### RN-003: Validação de URLs
**Regra:** URLs originais devem:
- Começar com `http://` ou `https://`
- Ter no máximo 2048 caracteres
- Ser uma URL válida

**Rationale:**
- Protocolo obrigatório previne ambiguidade (example.com vs https://example.com)
- 2048 caracteres é o limite recomendado pela RFC 7230
- URLs inválidas causariam redirecionamentos quebrados

**Implementação:**
- Bean Validation no DTO com @Pattern e @Size
- Validação adicional no service se necessário

---

### RN-004: Tipo de Redirecionamento
**Regra:** Usar HTTP 302 (Found) ao invés de 301 (Moved Permanently)

**Rationale:**
- 302 permite mudanças futuras (alterar URL de destino)
- 301 é cacheado permanentemente por browsers
- MVP não garante imutabilidade de URLs

**Implementação:**
- RedirectView com HttpStatus.FOUND
- Documentar no ADR-004

---

### RN-005: Incremento de Contador
**Regra:** Cada redirecionamento deve incrementar `access_count` atomicamente.

**Rationale:**
- Estatísticas precisas dependem de incremento confiável
- Concorrência pode causar race conditions

**Implementação:**
- UPDATE nativo SQL: `SET access_count = access_count + 1`
- @Transactional no método de serviço
- Testar com múltiplas threads simultâneas

---

### RN-006: Dados de Auditoria
**Regra:** Toda URL deve ter:
- `created_at`: timestamp de criação (não modificável)
- `updated_at`: timestamp de última modificação (auto-atualizado)
- `last_accessed_at`: timestamp de último acesso (nullable)

**Rationale:**
- Permite debugging e análise de comportamento
- Requisito para analytics futuros
- Compliance com auditoria de dados

**Implementação:**
- @PrePersist para `created_at`
- Trigger PostgreSQL para `updated_at`
- Update manual de `last_accessed_at` no redirecionamento

---

### RN-007: Tentativas de Geração
**Regra:** Sistema deve tentar gerar código único no máximo 3 vezes.

**Rationale:**
- Evitar loops infinitos em caso de bug
- 3 tentativas balanceia resiliência e latência
- Probabilidade de 3 colisões consecutivas é extremamente baixa (< 0.0001%)

**Implementação:**
- Loop com contador MAX_RETRIES = 3
- Lançar CodeGenerationException após max
- Logar WARNING em cada colisão

---

## Priorização

### MoSCoW Method

#### Must Have (MVP Blockers)
| ID | User Story | Justificativa |
|----|------------|---------------|
| US-001 | Definir Schema da Entidade URL | Sem banco, nada funciona |
| US-002 | Implementar JPA Entity | Base do ORM |
| US-003 | Criar Repository JPA | Acesso aos dados |
| US-004 | Endpoint POST /api/shorten | Core feature #1 |
| US-005 | Endpoint GET /{code} | Core feature #2 |
| US-007 | Gerador de Códigos Base62 | Lógica central |
| US-008 | Lógica de Retry em Colisão | Garantir confiabilidade |
| US-009 | Service Layer - UrlService | Orquestra lógica de negócio |
| US-010 | Migration V1 - Criar Tabela URLs | Schema versionado |
| US-011 | Configurar Flyway | Automação de migrations |

#### Should Have (Alta prioridade, mas não blocker)
| ID | User Story | Justificativa |
|----|------------|---------------|
| US-006 | Endpoint GET /api/stats/{code} | Analytics básico |
| US-012 | Workflow de Testes Automatizados | Qualidade e confiança |
| US-013 | Workflow de Build e Docker | Empacotamento consistente |

#### Could Have (Desejável para MVP)
| ID | User Story | Justificativa |
|----|------------|---------------|
| US-014 | Deploy Automático em Desenvolvimento | Acelera iterações |

#### Won't Have (Futuras iterações)
- Custom short codes (usuário escolhe o código)
- Autenticação de usuários
- Analytics avançados (geolocalização, devices)
- QR code generation
- Link expiration
- Rate limiting por IP

---

## Ordem de Implementação Sugerida

### Sprint 1: Fundação (2 semanas)
1. US-001: Schema PostgreSQL
2. US-002: JPA Entity
3. US-003: Repository
4. US-010: Migration Flyway
5. US-011: Configurar Flyway

**Entrega:** Banco de dados funcional com entities e migrations

---

### Sprint 2: Core Features (2 semanas)
1. US-007: Gerador Base62
2. US-008: Retry Logic
3. US-009: Service Layer
4. US-004: Endpoint POST /api/shorten
5. US-005: Endpoint GET /{code}

**Entrega:** Funcionalidade de encurtamento e redirecionamento funcionando end-to-end

---

### Sprint 3: Analytics e CI/CD (2 semanas)
1. US-006: Endpoint GET /api/stats
2. US-012: Testes Automatizados (CI)
3. US-013: Build Docker (CI/CD)
4. US-014: Deploy Automático (CD)

**Entrega:** MVP completo com pipeline automatizado

---

## Dependências entre User Stories

```mermaid
graph TD
    US001[US-001: Schema] --> US002[US-002: Entity]
    US001 --> US010[US-010: Migration V1]
    US002 --> US003[US-003: Repository]
    US003 --> US009[US-009: Service Layer]
    US007[US-007: Code Generator] --> US008[US-008: Retry Logic]
    US008 --> US009
    US009 --> US004[US-004: POST /shorten]
    US009 --> US005[US-005: GET /{code}]
    US009 --> US006[US-006: GET /stats]
    US010 --> US011[US-011: Config Flyway]
    US004 --> US012[US-012: CI Tests]
    US005 --> US012
    US006 --> US012
    US012 --> US013[US-013: Docker Build]
    US013 --> US014[US-014: Auto Deploy]
```

---

## Critérios de Aceite Globais (Aplicam-se a todas as User Stories)

### Performance
- [ ] Todas as queries de banco < 50ms (p95)
- [ ] Endpoints REST respondem em < 200ms (p95)
- [ ] Nenhum N+1 query problem

### Qualidade de Código
- [ ] Cobertura de testes > 80%
- [ ] Nenhum warning do SonarQube (severity: major)
- [ ] Código sem Lombok (conforme diretriz do projeto)
- [ ] Javadoc em classes e métodos públicos

### Segurança
- [ ] Nenhuma vulnerabilidade crítica (Trivy scan)
- [ ] Validação de input em todos os endpoints
- [ ] Prepared statements para queries (prevenção SQL injection)

### Observabilidade
- [ ] Logs estruturados em todos os métodos críticos
- [ ] Métricas customizadas publicadas no /actuator/metrics
- [ ] Health check retorna status correto

### Documentação
- [ ] README atualizado com instruções de setup
- [ ] OpenAPI/Swagger gerado automaticamente
- [ ] ADRs criados para decisões arquiteturais

---

## Roadmap Pós-MVP

### Versão 1.1 - Analytics (Q2 2026)
- Tabela `access_logs` com tracking detalhado
- Dashboard de analytics por URL
- Exportação de dados em CSV

### Versão 1.2 - Autenticação (Q3 2026)
- Sistema de usuários com JWT
- Gerenciamento de URLs por usuário
- API keys para integrações

### Versão 1.3 - Features Premium (Q4 2026)
- Custom short codes
- QR code generation
- Link expiration
- Rate limiting configurável

### Versão 2.0 - Escalabilidade (2027)
- Redis cache layer
- Read replicas do PostgreSQL
- Kubernetes deployment
- Multi-region support

---

## Glossário

| Termo | Definição |
|-------|-----------|
| **Short Code** | Identificador alfanumérico único de 6 caracteres usado na URL curta (ex: "abc123") |
| **Base62** | Sistema numérico com 62 caracteres (0-9, a-z, A-Z) usado para códigos |
| **Redirecionamento 302** | HTTP redirect temporário que não é cacheado permanentemente |
| **Colisão** | Evento raro onde o código gerado já existe no banco de dados |
| **Access Count** | Contador de quantas vezes uma URL curta foi acessada |
| **Flyway** | Ferramenta de versionamento de schema de banco de dados |
| **ADR** | Architecture Decision Record - Documento de decisão arquitetural |
| **DTO** | Data Transfer Object - Objeto usado para transferir dados entre camadas |

---

## Contatos e Revisores

| Papel | Nome | Responsabilidade |
|-------|------|------------------|
| Product Manager | @Product | Requisitos e priorização |
| Tech Lead | @Architect | Decisões arquiteturais |
| Backend Developer | @Dev | Implementação |
| DevOps Engineer | @DevOps | Infraestrutura e CI/CD |
| QA Engineer | @QA | Estratégia de testes |

---

## Change Log

| Data | Versão | Mudanças | Autor |
|------|--------|----------|-------|
| 2026-01-15 | 1.0 | Criação inicial do PRD | @Product |

---

> *Generated by Claude Code - @Product*
