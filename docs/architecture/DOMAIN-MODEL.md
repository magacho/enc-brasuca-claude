# NanoLink MVP - Modelo de Domínio

**Projeto:** NanoLink - Serviço de Encurtamento de URLs
**Versão:** 1.0 (MVP)
**Data:** 2026-01-15
**Arquiteto:** @Architect

## Índice

1. [Visão Geral](#visão-geral)
2. [Entidades de Domínio](#entidades-de-domínio)
3. [Relacionamentos](#relacionamentos)
4. [Regras de Negócio](#regras-de-negócio)
5. [Diagrama ER](#diagrama-er)
6. [Constraints e Validações](#constraints-e-validações)
7. [Ciclo de Vida](#ciclo-de-vida)

## Visão Geral

O modelo de domínio do NanoLink MVP é intencionalmente minimalista, focado na funcionalidade core:
- **Encurtar URLs longas** em códigos curtos únicos
- **Redirecionar** usuários para a URL original
- **Rastrear estatísticas** básicas de acesso

### Princípios de Design
- **Simplicidade**: Uma única entidade principal (URL)
- **Imutabilidade**: URLs não podem ser editadas após criação
- **Rastreabilidade**: Timestamps para auditoria
- **Performance**: Otimizado para leitura (redirecionamento)

## Entidades de Domínio

### 1. UrlEntity (Tabela: `urls`)

Entidade principal que representa uma URL encurtada.

#### Atributos

| Atributo | Tipo | Restrições | Descrição |
|----------|------|-----------|-----------|
| `id` | `Long` | PK, Auto-increment, NOT NULL | Identificador único interno |
| `code` | `String` | UNIQUE, NOT NULL, 6-20 chars | Código curto Base62 |
| `originalUrl` | `String` | NOT NULL, max 2048 chars | URL original completa |
| `accessCount` | `Long` | NOT NULL, DEFAULT 0 | Contador de redirecionamentos |
| `createdAt` | `LocalDateTime` | NOT NULL, Auto | Data/hora de criação |
| `updatedAt` | `LocalDateTime` | NOT NULL, Auto | Data/hora de última atualização |
| `lastAccessedAt` | `LocalDateTime` | NULLABLE | Data/hora do último acesso |

#### Implementação Java (sem Lombok)

```java
package com.nanolink.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Entidade de domínio representando uma URL encurtada.
 *
 * <p>Invariantes:
 * <ul>
 *   <li>code deve ser único no sistema</li>
 *   <li>originalUrl não pode ser alterada após criação</li>
 *   <li>accessCount só pode aumentar (nunca diminuir)</li>
 *   <li>createdAt é imutável</li>
 * </ul>
 */
@Entity
@Table(name = "urls")
public class UrlEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, unique = true, length = 20)
    private String code;

    @Column(name = "original_url", nullable = false, columnDefinition = "TEXT")
    private String originalUrl;

    @Column(name = "access_count", nullable = false)
    private Long accessCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "last_accessed_at")
    private LocalDateTime lastAccessedAt;

    // ========== Constructors ==========

    /**
     * Default constructor (required by JPA).
     */
    public UrlEntity() {
        this.accessCount = 0L;
    }

    /**
     * Business constructor para criar nova URL encurtada.
     *
     * @param code código único gerado
     * @param originalUrl URL original a ser encurtada
     */
    public UrlEntity(String code, String originalUrl) {
        this.code = code;
        this.originalUrl = originalUrl;
        this.accessCount = 0L;
    }

    // ========== JPA Lifecycle Callbacks ==========

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    // ========== Business Methods ==========

    /**
     * Incrementa contador de acessos e atualiza timestamp.
     *
     * <p>Este método deve ser chamado quando a URL é acessada (redirecionamento).
     */
    public void incrementAccessCount() {
        this.accessCount++;
        this.lastAccessedAt = LocalDateTime.now();
    }

    /**
     * Verifica se a URL nunca foi acessada.
     *
     * @return true se accessCount == 0
     */
    public boolean isNeverAccessed() {
        return this.accessCount == 0;
    }

    /**
     * Verifica se a URL é "popular" (> 100 acessos).
     *
     * @return true se accessCount > 100
     */
    public boolean isPopular() {
        return this.accessCount > 100;
    }

    // ========== Getters and Setters ==========

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getOriginalUrl() {
        return originalUrl;
    }

    /**
     * IMPORTANTE: originalUrl é imutável após criação.
     * Setter é privado para evitar mudanças acidentais.
     */
    private void setOriginalUrl(String originalUrl) {
        this.originalUrl = originalUrl;
    }

    public Long getAccessCount() {
        return accessCount;
    }

    public void setAccessCount(Long accessCount) {
        this.accessCount = accessCount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * IMPORTANTE: createdAt é imutável.
     * Setter é privado para evitar mudanças.
     */
    private void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public LocalDateTime getLastAccessedAt() {
        return lastAccessedAt;
    }

    public void setLastAccessedAt(LocalDateTime lastAccessedAt) {
        this.lastAccessedAt = lastAccessedAt;
    }

    // ========== equals, hashCode, toString ==========

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        UrlEntity that = (UrlEntity) o;

        // Usa 'code' como identificador de negócio
        return code != null && code.equals(that.code);
    }

    @Override
    public int hashCode() {
        // Usa 'code' como identificador de negócio
        return code != null ? code.hashCode() : 0;
    }

    @Override
    public String toString() {
        return "UrlEntity{" +
            "id=" + id +
            ", code='" + code + '\'' +
            ", originalUrl='" + originalUrl + '\'' +
            ", accessCount=" + accessCount +
            ", createdAt=" + createdAt +
            ", lastAccessedAt=" + lastAccessedAt +
            '}';
    }
}
```

## Relacionamentos

### Modelo MVP (Fase 1)
O MVP possui apenas **uma entidade** (UrlEntity), sem relacionamentos.

```mermaid
erDiagram
    URLS {
        bigserial id PK
        varchar code UK
        text original_url
        bigint access_count
        timestamp created_at
        timestamp updated_at
        timestamp last_accessed_at
    }
```

### Modelo Futuro (Fase 2+)

```mermaid
erDiagram
    USERS ||--o{ URLS : creates
    URLS ||--o{ ACCESS_LOGS : generates

    USERS {
        bigserial id PK
        varchar email UK
        varchar password_hash
        timestamp created_at
    }

    URLS {
        bigserial id PK
        bigint user_id FK
        varchar code UK
        text original_url
        bigint access_count
        timestamp created_at
        timestamp expires_at
    }

    ACCESS_LOGS {
        bigserial id PK
        bigint url_id FK
        inet ip_address
        text user_agent
        varchar country_code
        timestamp accessed_at
    }
```

## Regras de Negócio

### RN-001: Unicidade de Código
**Descrição:** Cada código curto deve ser único no sistema.

**Implementação:**
- Constraint UNIQUE no banco: `uk_urls_code`
- Verificação antes de inserir: `UrlRepository.existsByCode(code)`
- Retry em caso de colisão (máx 3 tentativas)

**Exemplo:**
```java
// ❌ FALHA: código duplicado
urlRepository.save(new UrlEntity("abc123", "https://example.com"));
urlRepository.save(new UrlEntity("abc123", "https://another.com")); // EXCEPTION!
```

### RN-002: Imutabilidade de URL Original
**Descrição:** Uma vez criada, a URL original não pode ser alterada.

**Justificativa:** Mudanças quebrariam histórico de acessos e expectativas dos usuários.

**Implementação:**
- Setter privado em `UrlEntity.setOriginalUrl()`
- Sem endpoint PATCH/PUT para edição
- Apenas DELETE permitido (futuro)

### RN-003: Contador de Acessos Monotônico
**Descrição:** O contador de acessos (`accessCount`) só pode aumentar, nunca diminuir.

**Implementação:**
- Query SQL: `UPDATE urls SET access_count = access_count + 1 WHERE code = ?`
- Método de negócio: `urlEntity.incrementAccessCount()`
- Não permitir `setAccessCount()` direto

### RN-004: Código deve ser Base62
**Descrição:** Códigos devem conter apenas caracteres alfanuméricos [a-zA-Z0-9].

**Implementação:**
- Regex validation: `^[a-zA-Z0-9]{6,20}$`
- Charset em `CodeGenerator`: `abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789`

### RN-005: URL Original deve ser válida
**Descrição:** URL original deve começar com http:// ou https:// e ter formato válido.

**Implementação:**
```java
@NotBlank(message = "URL cannot be empty")
@Pattern(regexp = "^https?://.*", message = "URL must start with http:// or https://")
@Size(max = 2048, message = "URL must not exceed 2048 characters")
String originalUrl;
```

### RN-006: Mesma URL pode ter múltiplos códigos
**Descrição:** Usuários podem encurtar a mesma URL múltiplas vezes, gerando códigos diferentes.

**Justificativa:**
- Facilita uso (não precisa buscar código existente)
- Permite tracking independente
- Simplifica implementação (sem lookup)

**Exemplo:**
```java
// ✅ PERMITIDO: mesma URL, códigos diferentes
shortenUrl("https://example.com") → "abc123"
shortenUrl("https://example.com") → "xyz789"
```

## Diagrama ER (Entidade-Relacionamento)

### Schema Físico (PostgreSQL)

```mermaid
erDiagram
    URLS {
        bigserial id PK "Auto-increment primary key"
        varchar_20 code UK "Base62 unique code"
        text original_url "Original long URL"
        bigint access_count "Redirect counter"
        timestamp created_at "Creation timestamp"
        timestamp updated_at "Last update timestamp"
        timestamp last_accessed_at "Last access timestamp"
    }

    FLYWAY_SCHEMA_HISTORY {
        integer installed_rank PK
        varchar_50 version
        varchar_200 description
        varchar_20 type
        varchar_1000 script
        integer checksum
        varchar_100 installed_by
        timestamp installed_on
        integer execution_time
        boolean success
    }

    URLS ||--o{ FLYWAY_SCHEMA_HISTORY : "managed by"
```

### Índices

```sql
-- Primary Key Index (automatic)
CREATE UNIQUE INDEX urls_pkey ON urls(id);

-- Unique Business Key Index
CREATE UNIQUE INDEX idx_urls_code ON urls(code);

-- Analytics Indexes
CREATE INDEX idx_urls_created_at ON urls(created_at DESC);
CREATE INDEX idx_urls_access_count ON urls(access_count DESC);
```

## Constraints e Validações

### Constraints de Banco de Dados

| Constraint | Tipo | Descrição |
|-----------|------|-----------|
| `urls_pkey` | PRIMARY KEY | Chave primária em `id` |
| `uk_urls_code` | UNIQUE | Garante unicidade do código |
| `urls.code NOT NULL` | NOT NULL | Código obrigatório |
| `urls.original_url NOT NULL` | NOT NULL | URL original obrigatória |
| `urls.access_count NOT NULL` | NOT NULL | Contador sempre presente |
| `urls.created_at NOT NULL` | NOT NULL | Timestamp obrigatório |

### Validações de Aplicação (Bean Validation)

```java
// DTO: ShortenUrlRequest
public record ShortenUrlRequest(
    @NotBlank(message = "URL cannot be empty")
    @Pattern(regexp = "^https?://.*", message = "URL must start with http:// or https://")
    @Size(max = 2048, message = "URL must not exceed 2048 characters")
    String originalUrl
) {}
```

### Validações de Negócio (Service Layer)

```java
public ShortenUrlResponse shortenUrl(String originalUrl) {
    // 1. Validar formato da URL (já feito por Bean Validation)

    // 2. Gerar código único
    String code = generateUniqueCode(); // Retry até 3 vezes

    // 3. Criar entidade
    UrlEntity entity = new UrlEntity(code, originalUrl);

    // 4. Persistir (constraint UNIQUE no banco garante integridade)
    UrlEntity saved = urlRepository.save(entity);

    return buildResponse(saved);
}
```

## Ciclo de Vida

### 1. Criação de URL Encurtada

```mermaid
sequenceDiagram
    participant Client
    participant Controller
    participant Service
    participant CodeGen as CodeGenerator
    participant Repo as Repository
    participant DB as PostgreSQL

    Client->>Controller: POST /api/shorten<br/>{originalUrl}
    Controller->>Service: shortenUrl(originalUrl)

    Service->>CodeGen: generate()
    CodeGen-->>Service: "abc123"

    Service->>Repo: existsByCode("abc123")
    Repo->>DB: SELECT EXISTS(...)
    DB-->>Repo: false
    Repo-->>Service: false

    Service->>Service: new UrlEntity(code, url)
    Service->>Repo: save(entity)
    Repo->>DB: INSERT INTO urls

    Note over DB: Trigger: onCreate()<br/>createdAt = NOW()<br/>updatedAt = NOW()

    DB-->>Repo: UrlEntity (id=1)
    Repo-->>Service: UrlEntity
    Service-->>Controller: ShortenUrlResponse
    Controller-->>Client: 201 Created
```

### 2. Redirecionamento

```mermaid
sequenceDiagram
    participant User
    participant Controller
    participant Service
    participant Repo as Repository
    participant DB as PostgreSQL

    User->>Controller: GET /abc123

    Controller->>Service: getOriginalUrl("abc123")
    Service->>Repo: findByCode("abc123")
    Repo->>DB: SELECT * FROM urls WHERE code='abc123'
    DB-->>Repo: UrlEntity

    Service->>Repo: incrementAccessCount("abc123")
    Repo->>DB: UPDATE urls SET<br/>access_count = access_count + 1,<br/>last_accessed_at = NOW()

    Note over DB: Trigger: onUpdate()<br/>updatedAt = NOW()

    Service-->>Controller: "https://example.com/original"
    Controller-->>User: 302 Found<br/>Location: https://example.com/original

    User->>User: Browser redirects
```

### 3. Consulta de Estatísticas

```mermaid
sequenceDiagram
    participant Client
    participant Controller
    participant Service
    participant Repo as Repository
    participant DB as PostgreSQL

    Client->>Controller: GET /api/stats/abc123
    Controller->>Service: getStats("abc123")
    Service->>Repo: findByCode("abc123")
    Repo->>DB: SELECT * FROM urls WHERE code='abc123'
    DB-->>Repo: UrlEntity
    Repo-->>Service: UrlEntity

    Service->>Service: mapToStatsResponse(entity)
    Service-->>Controller: UrlStatsResponse
    Controller-->>Client: 200 OK<br/>{code, url, accessCount, ...}
```

## Evolução do Modelo

### Fase 1 - MVP (Atual)
- ✅ Entidade `UrlEntity`
- ✅ Atributos básicos
- ✅ Contador de acessos

### Fase 2 - Analytics
- 🔲 Tabela `access_logs` (logs detalhados)
- 🔲 Atributos: IP, user-agent, referer
- 🔲 Geolocalização (país, cidade)

### Fase 3 - User Management
- 🔲 Tabela `users`
- 🔲 Relacionamento `urls.user_id → users.id`
- 🔲 URLs privadas vs públicas

### Fase 4 - Premium Features
- 🔲 `urls.expires_at` (expiração)
- 🔲 `urls.custom_domain` (domínio personalizado)
- 🔲 `urls.qr_code_url` (QR code)
- 🔲 `urls.password_hash` (URLs protegidas)

## Referências
- [Domain-Driven Design - Eric Evans](https://www.domainlanguage.com/ddd/)
- [JPA Best Practices](https://vladmihalcea.com/jpa-hibernate-best-practices/)
- [Entity Modeling Patterns](https://martinfowler.com/eaaCatalog/)

---
> *Generated by Claude Code - @Architect*
