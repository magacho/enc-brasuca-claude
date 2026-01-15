# ADR-002: Schema do Banco de Dados PostgreSQL

**Status:** Accepted
**Date:** 2026-01-15
**Deciders:** @Architect, @DevOps, @Dev

## Context

O NanoLink MVP precisa de um schema de banco de dados que:
- Armazene URLs originais e seus códigos curtos
- Rastreie estatísticas de acesso (contador de cliques)
- Suporte consultas rápidas por código (< 50ms)
- Permita auditoria (criação, último acesso)
- Seja escalável para milhões de registros

O banco escolhido é **PostgreSQL** por:
- Robustez e confiabilidade
- Suporte a índices avançados
- Compliance com ACID
- Ampla adoção e suporte da comunidade

## Decision

Utilizaremos um schema minimalista para o MVP com uma única tabela principal `urls` e índices otimizados.

### Schema SQL

```sql
-- Table: urls
CREATE TABLE urls (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(20) NOT NULL UNIQUE,
    original_url TEXT NOT NULL,
    access_count BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_accessed_at TIMESTAMP
);

-- Index for fast lookup by code (primary use case)
CREATE UNIQUE INDEX idx_urls_code ON urls(code);

-- Index for analytics queries (optional, can be added later)
CREATE INDEX idx_urls_created_at ON urls(created_at DESC);

-- Index for finding most accessed URLs (optional, for future features)
CREATE INDEX idx_urls_access_count ON urls(access_count DESC);

-- Trigger to auto-update updated_at
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trigger_urls_updated_at
    BEFORE UPDATE ON urls
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();
```

### Modelagem Entidade-Relacionamento

```mermaid
erDiagram
    URLS {
        bigserial id PK
        varchar code UK "6-20 caracteres Base62"
        text original_url "URL completa"
        bigint access_count "Contador de acessos"
        timestamp created_at "Data de criação"
        timestamp updated_at "Última atualização"
        timestamp last_accessed_at "Último acesso"
    }
```

## Consequences

### Positive
- **Simplicidade**: Uma única tabela facilita manutenção
- **Performance**: Índice único em `code` garante lookup O(log n)
- **Auditoria**: Timestamps automáticos para rastreamento
- **Escalabilidade vertical**: PostgreSQL escala bem até milhões de registros
- **Integridade**: UNIQUE constraint previne códigos duplicados
- **Atomicidade**: ACID garante consistência em concorrência

### Negative
- **Sem histórico de acessos**: Apenas contador agregado (não armazena logs individuais)
- **Escalabilidade horizontal limitada**: Sharding não planejado no MVP
- **Sem soft delete**: Deletar URL é permanente (sem campo `deleted_at`)
- **Sem user ownership**: URLs são anônimas (sem tabela de usuários)

### Trade-offs Aceitos para MVP
- **Analytics limitados**: Apenas `access_count`, sem detalhes (IP, user-agent, geolocalização)
- **Sem rate limiting por URL**: Não previne abuse de redirecionamentos
- **Sem expiração de URLs**: URLs permanecem ativas indefinidamente

## Alternatives Considered

### 1. Tabela de Access Logs Separada
```sql
CREATE TABLE access_logs (
    id BIGSERIAL PRIMARY KEY,
    url_id BIGINT REFERENCES urls(id),
    ip_address INET,
    user_agent TEXT,
    accessed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```
**Rejeitado porque:**
- Over-engineering para MVP (aumento de complexidade)
- Crescimento rápido de dados (1 milhão de acessos = 1 milhão de registros)
- Necessidade de particionamento/archiving precoce
- Consultas mais lentas (JOINs necessários)

**Consideração futura:** Adicionar em versão 2.0 com analytics premium

### 2. NoSQL (MongoDB/Redis)
**Rejeitado porque:**
- PostgreSQL já está definido no stack técnico
- ACID transactions são importantes para integridade
- Índices únicos são mais simples em SQL
- Equipe tem mais experiência com SQL

### 3. Tabela de URLs com Soft Delete
```sql
ALTER TABLE urls ADD COLUMN deleted_at TIMESTAMP;
```
**Rejeitado porque:**
- MVP não tem feature de "deletar URL"
- Complica queries (sempre filtrar `WHERE deleted_at IS NULL`)
- Pode ser adicionado em versão futura se necessário

### 4. Particionamento por Data
```sql
CREATE TABLE urls_2026_01 PARTITION OF urls
    FOR VALUES FROM ('2026-01-01') TO ('2026-02-01');
```
**Rejeitado porque:**
- Desnecessário para MVP (< 1 milhão de URLs esperado)
- Adiciona complexidade de manutenção
- PostgreSQL performa bem até 10+ milhões sem particionamento

## Implementation Notes

### Entity JPA (sem Lombok)

```java
package com.nanolink.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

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
    private Long accessCount = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "last_accessed_at")
    private LocalDateTime lastAccessedAt;

    // Constructors
    public UrlEntity() {
    }

    public UrlEntity(String code, String originalUrl) {
        this.code = code;
        this.originalUrl = originalUrl;
        this.accessCount = 0L;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    // Getters and Setters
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

    public void setOriginalUrl(String originalUrl) {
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

    public void setCreatedAt(LocalDateTime createdAt) {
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

    // Business methods
    public void incrementAccessCount() {
        this.accessCount++;
        this.lastAccessedAt = LocalDateTime.now();
    }
}
```

### Repository Interface

```java
package com.nanolink.repository;

import com.nanolink.entity.UrlEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UrlRepository extends JpaRepository<UrlEntity, Long> {

    boolean existsByCode(String code);

    Optional<UrlEntity> findByCode(String code);

    @Modifying
    @Query("UPDATE UrlEntity u SET u.accessCount = u.accessCount + 1, u.lastAccessedAt = CURRENT_TIMESTAMP WHERE u.code = :code")
    int incrementAccessCount(@Param("code") String code);
}
```

### Flyway Migration Script

```sql
-- File: V1__create_urls_table.sql

CREATE TABLE urls (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(20) NOT NULL UNIQUE,
    original_url TEXT NOT NULL,
    access_count BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_accessed_at TIMESTAMP
);

CREATE UNIQUE INDEX idx_urls_code ON urls(code);
CREATE INDEX idx_urls_created_at ON urls(created_at DESC);
CREATE INDEX idx_urls_access_count ON urls(access_count DESC);

CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trigger_urls_updated_at
    BEFORE UPDATE ON urls
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

-- Insert sample data for testing
INSERT INTO urls (code, original_url, access_count) VALUES
    ('sample', 'https://example.com/very-long-url-for-testing', 0);
```

### Docker Compose Configuration

```yaml
services:
  postgres:
    image: postgres:16-alpine
    container_name: nanolink-db
    environment:
      POSTGRES_DB: nanolink
      POSTGRES_USER: nanolink
      POSTGRES_PASSWORD: nanolink_secret
    ports:
      - "5432:5432"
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

### Application Properties

```properties
# Database Configuration
spring.datasource.url=jdbc:postgresql://localhost:5432/nanolink
spring.datasource.username=nanolink
spring.datasource.password=nanolink_secret
spring.datasource.driver-class-name=org.postgresql.Driver

# JPA Configuration
spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect
spring.jpa.hibernate.ddl-auto=validate
spring.jpa.show-sql=false
spring.jpa.properties.hibernate.format_sql=true

# Flyway Migration
spring.flyway.enabled=true
spring.flyway.baseline-on-migrate=true
spring.flyway.locations=classpath:db/migration
```

## Performance Considerations

### Expected Query Performance
- **Lookup by code**: < 5ms (índice único)
- **Insert new URL**: < 20ms (geração + insert)
- **Increment counter**: < 10ms (update atômico)

### Capacity Planning
- **Storage per URL**: ~150 bytes (média)
- **1 milhão de URLs**: ~150 MB
- **10 milhões de URLs**: ~1.5 GB
- **100 milhões de URLs**: ~15 GB

### Connection Pool
```properties
spring.datasource.hikari.maximum-pool-size=10
spring.datasource.hikari.minimum-idle=5
spring.datasource.hikari.connection-timeout=20000
spring.datasource.hikari.idle-timeout=300000
spring.datasource.hikari.max-lifetime=1200000
```

## Future Enhancements

### Phase 2: Analytics
- Adicionar tabela `access_logs` para tracking detalhado
- Armazenar IP, user-agent, referer, geolocalização
- Implementar agregações para dashboards

### Phase 3: User Management
- Adicionar tabela `users` para ownership de URLs
- Relacionamento `urls.user_id` → `users.id`
- Permitir usuários gerenciarem suas URLs

### Phase 4: Expiration
- Adicionar campo `expires_at TIMESTAMP`
- Criar job para cleanup de URLs expiradas
- Implementar TTL configurável

---
> *Generated by Claude Code - @Architect*
