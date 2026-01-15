# Contributing to NanoLink MVP

Obrigado por considerar contribuir com o NanoLink! Este documento fornece guidelines para desenvolvimento e contribuição ao projeto.

## Índice

1. [Código de Conduta](#código-de-conduta)
2. [Como Contribuir](#como-contribuir)
3. [Configuração do Ambiente](#configuração-do-ambiente)
4. [Padrões de Código](#padrões-de-código)
5. [Processo de Desenvolvimento](#processo-de-desenvolvimento)
6. [Testes](#testes)
7. [Commits e Pull Requests](#commits-e-pull-requests)
8. [Documentação](#documentação)

## Código de Conduta

Este projeto segue um código de conduta profissional:

- Seja respeitoso e inclusivo
- Critique ideias, não pessoas
- Foque em colaboração construtiva
- Mantenha discussões técnicas e objetivas

## Como Contribuir

### Tipos de Contribuição

1. **Reportar Bugs**
   - Use o template de issue "Bug Report"
   - Inclua steps para reproduzir
   - Forneça logs e screenshots se aplicável

2. **Sugerir Features**
   - Use o template de issue "Feature Request"
   - Descreva o problema que resolve
   - Proponha solução e alternativas

3. **Melhorar Documentação**
   - Corrigir erros de escrita
   - Adicionar exemplos
   - Melhorar clareza

4. **Contribuir Código**
   - Escolha uma issue com label `good first issue`
   - Comente na issue que vai trabalhar nela
   - Siga o processo de desenvolvimento abaixo

## Configuração do Ambiente

### Pré-requisitos

- **Java 21** (Amazon Corretto recomendado)
- **Maven 3.9+**
- **Docker e Docker Compose**
- **Git**
- **GitHub CLI** (opcional, mas recomendado)
- **IDE** (IntelliJ IDEA recomendada)

### Setup Local

```bash
# 1. Fork o repositório no GitHub

# 2. Clone seu fork
git clone https://github.com/SEU-USERNAME/enc-brasuca-claude.git
cd enc-brasuca-claude

# 3. Adicione o remote upstream
git remote add upstream https://github.com/magacho/enc-brasuca-claude.git

# 4. Configure variáveis de ambiente
cp .env.example .env
nano .env

# 5. Inicie o banco de dados
docker-compose up -d db

# 6. Execute a aplicação
mvn spring-boot:run

# 7. Verifique se está funcionando
curl http://localhost:8080/actuator/health
```

### Configuração da IDE (IntelliJ IDEA)

1. **Importar Projeto**
   - File > Open > Selecione o diretório do projeto
   - Aguarde indexação do Maven

2. **Configurar JDK**
   - File > Project Structure > Project SDK
   - Selecione Java 21 (Corretto)

3. **Plugins Recomendados**
   - Spring Boot
   - Database Navigator
   - Docker
   - SonarLint

4. **Code Style**
   - Importe o arquivo `.editorconfig` (se existir)
   - Indentação: 4 espaços
   - Line length: 120 caracteres

## Padrões de Código

### Java

#### ❌ NÃO usar Lombok

```java
// ❌ ERRADO
@Data
@AllArgsConstructor
public class UrlEntity {
    private Long id;
    private String code;
}
```

```java
// ✅ CORRETO
public class UrlEntity {
    private Long id;
    private String code;

    public UrlEntity(Long id, String code) {
        this.id = id;
        this.code = code;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    // ... outros getters/setters
}
```

**Razão**: Código explícito é melhor para agentes de IA e debugging.

#### Naming Conventions

```java
// Classes: PascalCase
public class UrlService {}

// Métodos: camelCase (verbos)
public String generateCode() {}

// Variáveis: camelCase
private String originalUrl;

// Constantes: UPPER_SNAKE_CASE
private static final int MAX_RETRIES = 3;

// Packages: lowercase
package com.nanolink.service;
```

#### Javadoc

```java
/**
 * Generates a unique Base62 code for URL shortening.
 *
 * @param length the desired length of the code (typically 6)
 * @return a random Base62 string
 * @throws IllegalArgumentException if length is less than 1
 */
public String generateCode(int length) {
    // implementation
}
```

### Organização de Classes

```java
public class UrlService {
    // 1. Constantes
    private static final int MAX_RETRIES = 3;

    // 2. Campos (injeção de dependências)
    private final UrlRepository urlRepository;
    private final CodeGenerator codeGenerator;

    // 3. Construtor
    public UrlService(UrlRepository urlRepository, CodeGenerator codeGenerator) {
        this.urlRepository = urlRepository;
        this.codeGenerator = codeGenerator;
    }

    // 4. Métodos públicos
    public ShortenUrlResponse shortenUrl(String originalUrl) {
        // implementation
    }

    // 5. Métodos privados (helpers)
    private boolean isCodeUnique(String code) {
        // implementation
    }
}
```

### SQL (Migrations)

```sql
-- Sempre incluir comentários
-- Migration: V4__add_expiration_column.sql
-- Author: @YourName
-- Date: YYYY-MM-DD
-- Description: Adds optional expiration date to URLs

-- Usar IF NOT EXISTS para idempotência
ALTER TABLE urls ADD COLUMN IF NOT EXISTS expires_at TIMESTAMP;

-- Adicionar comentários em colunas
COMMENT ON COLUMN urls.expires_at IS 'Optional expiration timestamp for short URLs';

-- Sempre rodar ANALYZE após mudanças estruturais
ANALYZE urls;
```

## Processo de Desenvolvimento

### Workflow Git

```bash
# 1. Sincronize com upstream
git checkout main
git pull upstream main

# 2. Crie uma branch para sua feature
git checkout -b feature/add-expiration-support

# 3. Faça suas mudanças
# ... editar código ...

# 4. Commit com mensagem semântica
git commit -m "feat: add expiration support to URLs"

# 5. Push para seu fork
git push origin feature/add-expiration-support

# 6. Abra Pull Request no GitHub
```

### Branch Naming

- `feature/nome-da-feature` - Nova funcionalidade
- `fix/nome-do-bug` - Correção de bug
- `docs/nome-do-doc` - Documentação
- `refactor/nome-do-refactor` - Refatoração
- `test/nome-do-teste` - Adicionar testes

### Criando Issues

```bash
# Via GitHub CLI
gh issue create \
  --title "[TIPO] Descrição curta" \
  --body "Descrição detalhada..." \
  --label "tipo,prioridade"

# Tipos de labels:
# - bug: Algo não está funcionando
# - enhancement: Nova funcionalidade
# - documentation: Melhorias na documentação
# - good first issue: Bom para iniciantes
# - help wanted: Precisa de ajuda da comunidade
```

## Testes

### Estrutura de Testes

```
src/test/java/com/nanolink/
├── controller/          # Testes de controllers (MockMvc)
├── service/            # Testes de serviços (lógica de negócio)
├── repository/         # Testes de repositórios (Testcontainers)
└── integration/        # Testes end-to-end
```

### Tipos de Testes

#### 1. Testes Unitários

```java
@ExtendWith(MockitoExtension.class)
class CodeGeneratorTest {

    @InjectMocks
    private CodeGenerator codeGenerator;

    @Test
    void shouldGenerateCodeWithCorrectLength() {
        // Given
        int expectedLength = 6;

        // When
        String code = codeGenerator.generate(expectedLength);

        // Then
        assertThat(code).hasSize(expectedLength);
        assertThat(code).matches("[a-zA-Z0-9]+");
    }
}
```

#### 2. Testes de Integração

```java
@SpringBootTest
@Testcontainers
class UrlRepositoryIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private UrlRepository urlRepository;

    @Test
    void shouldSaveAndRetrieveUrl() {
        // Given
        UrlEntity url = new UrlEntity();
        url.setCode("test123");
        url.setOriginalUrl("https://example.com");

        // When
        UrlEntity saved = urlRepository.save(url);

        // Then
        assertThat(saved.getId()).isNotNull();
        assertThat(urlRepository.findByCode("test123")).isPresent();
    }
}
```

#### 3. Testes de Controllers

```java
@WebMvcTest(UrlController.class)
class UrlControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UrlService urlService;

    @Test
    void shouldShortenUrl() throws Exception {
        // Given
        ShortenUrlRequest request = new ShortenUrlRequest("https://example.com");
        ShortenUrlResponse response = new ShortenUrlResponse(
            "abc123",
            "http://localhost:8080/abc123",
            "https://example.com",
            LocalDateTime.now()
        );
        when(urlService.shortenUrl(anyString())).thenReturn(response);

        // When & Then
        mockMvc.perform(post("/api/shorten")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"originalUrl\":\"https://example.com\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.code").value("abc123"));
    }
}
```

### Executando Testes

```bash
# Todos os testes
mvn test

# Apenas unitários
mvn test -Dgroups=unit

# Apenas integração
mvn test -Dgroups=integration

# Com cobertura
mvn clean verify

# Testes específicos
mvn test -Dtest=UrlServiceTest
mvn test -Dtest=UrlServiceTest#shouldShortenUrl
```

### Cobertura de Código

- **Mínimo exigido**: 80%
- Gerado via JaCoCo
- Verificado automaticamente no CI

```bash
# Gerar relatório
mvn clean verify

# Visualizar
open target/site/jacoco/index.html
```

## Commits e Pull Requests

### Mensagens de Commit

Seguimos [Conventional Commits](https://www.conventionalcommits.org/):

```
<type>(<scope>): <subject>

<body>

<footer>
```

**Tipos:**
- `feat`: Nova funcionalidade
- `fix`: Correção de bug
- `docs`: Documentação
- `style`: Formatação (não afeta código)
- `refactor`: Refatoração
- `test`: Adicionar testes
- `chore`: Tarefas de manutenção

**Exemplos:**

```bash
feat(service): add expiration support to URLs

Implements automatic expiration for short URLs based on
configurable TTL. Adds new column to database and updates
service logic.

Closes #42

Co-authored-by: Claude Agent <claude@ai.bot>
X-Agent: @Dev
```

```bash
fix(controller): validate URL length before processing

Adds validation to reject URLs longer than 2048 characters,
preventing database errors.

Fixes #38
```

### Pull Requests

#### Template

```markdown
## Descrição
Breve descrição das mudanças.

## Tipo de Mudança
- [ ] Bug fix (mudança que corrige um issue)
- [ ] Nova funcionalidade (mudança que adiciona funcionalidade)
- [ ] Breaking change (fix ou feature que causa incompatibilidade)
- [ ] Documentação

## Como Testar
1. Clone esta branch
2. Execute `mvn spring-boot:run`
3. Teste endpoint `POST /api/shorten`
4. Verifique que...

## Checklist
- [ ] Testes adicionados/atualizados
- [ ] Documentação atualizada
- [ ] Cobertura de código > 80%
- [ ] CI/CD passando
- [ ] Sem warnings do SonarLint

## Issues Relacionadas
Closes #42
Relates to #35
```

#### Code Review

Ao revisar PRs:

1. **Funcionalidade**
   - O código faz o que diz fazer?
   - Há edge cases não cobertos?

2. **Testes**
   - Cobertura adequada?
   - Testes passam localmente?

3. **Qualidade**
   - Código legível e manutenível?
   - Segue padrões do projeto?

4. **Performance**
   - Há N+1 queries?
   - Uso eficiente de recursos?

5. **Segurança**
   - Input validado?
   - Sem vulnerabilidades conhecidas?

## Documentação

### ADRs (Architecture Decision Records)

Ao tomar decisões arquiteturais importantes:

```bash
# Criar novo ADR
touch docs/architecture/ADR-XXX-titulo-da-decisao.md
```

**Template:**

```markdown
# ADR-XXX: Título da Decisão

**Status:** Proposed | Accepted | Rejected | Superseded

**Date:** YYYY-MM-DD

**Deciders:** @Nome1, @Nome2

## Context
Descrição do problema e contexto.

## Decision
Decisão tomada e justificativa.

## Consequences
### Positive
- Vantagem 1
- Vantagem 2

### Negative
- Desvantagem 1
- Desvantagem 2

## Alternatives Considered
### Alternativa 1
Descrição e por que foi rejeitada.

---
> *Generated by Claude Code - @Architect*
```

### Comentários de Código

```java
// ✅ BOM: Explica o "por quê"
// Using Base62 to avoid URL-unsafe characters (like Base64's +, /, =)
private static final String BASE62_CHARS = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";

// ❌ RUIM: Explica o óbvio
// Increment counter by one
counter++;

// ✅ BOM: Documenta comportamento não-óbvio
// Retry up to 3 times to handle rare collision scenarios
// Probability of 3 consecutive collisions: ~0.0001%
for (int attempt = 0; attempt < MAX_RETRIES; attempt++) {
    // ...
}
```

## Dúvidas?

- Abra uma issue com label `question`
- Entre em contato com os maintainers
- Consulte a [documentação](docs/)

## Agradecimentos

Obrigado por contribuir com o NanoLink!

---

> Generated by Claude Code - @DevOps
