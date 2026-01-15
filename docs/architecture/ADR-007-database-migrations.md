# ADR-007: Database Migrations com Flyway

**Status:** Accepted
**Date:** 2026-01-15
**Deciders:** @Architect, @DevOps, @Dev

## Context

O NanoLink MVP precisa de uma estratégia de gerenciamento de schema de banco de dados que:
- Versionamento de mudanças no schema
- Aplicação consistente de migrations em todos os ambientes
- Rollback seguro quando necessário
- Rastreabilidade de mudanças
- Zero-downtime deployments (futuro)

Ferramentas consideradas:
- **Flyway**: Simples, baseado em SQL/Java
- **Liquibase**: Mais poderoso, baseado em XML/YAML/SQL
- **JPA DDL Auto**: Automático, mas sem controle

## Decision

Adotaremos **Flyway** como ferramenta de database migrations pelos seguintes motivos:
- Simplicidade: Migrations em SQL puro
- Integração nativa com Spring Boot
- Versionamento semântico claro
- Baixa curva de aprendizado
- Ampla adoção na comunidade Java

### Estratégia de Migrations

```
src/main/resources/db/migration/
├── V1__create_urls_table.sql          # Schema inicial
├── V2__add_indexes.sql                # Otimizações
├── V3__add_custom_code_support.sql    # Feature futura
└── R__insert_sample_data.sql          # Repeatable (dev only)
```

## Consequences

### Positive
- **Versionamento**: Cada mudança é versionada (V1, V2, V3...)
- **Auditoria**: Tabela `flyway_schema_history` rastreia aplicações
- **Idempotência**: Migrations aplicadas apenas uma vez
- **Rollback**: Possível com migrations "undo" (Flyway Teams)
- **Ambientes**: Garante consistência dev/staging/prod
- **CI/CD friendly**: Executa automaticamente no startup

### Negative
- **Rollback limitado**: Flyway Community não tem undo automático
- **Schema drift**: Mudanças manuais no banco quebram Flyway
- **Migration failures**: Falhas podem deixar banco em estado inconsistente
- **Downtime**: Algumas migrations requerem parada do serviço

### Trade-offs
- **SQL puro vs Liquibase XML**: SQL é mais legível, mas menos portável
- **Automático vs Manual**: Flyway on startup vs comando manual
- **Validate vs Repair**: Strict validation pode bloquear deploys

## Implementation Notes

### 1. Configuração Spring Boot

#### pom.xml
```xml
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-core</artifactId>
</dependency>

<!-- Suporte para PostgreSQL -->
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-database-postgresql</artifactId>
</dependency>
```

#### application.yml
```yaml
spring:
  flyway:
    enabled: true
    baseline-on-migrate: true
    baseline-version: 0
    locations: classpath:db/migration
    sql-migration-prefix: V
    sql-migration-separator: __
    sql-migration-suffixes: .sql
    validate-on-migrate: true
    clean-disabled: true  # NUNCA limpar em produção!
    out-of-order: false   # Força ordem sequencial

  datasource:
    url: jdbc:postgresql://localhost:5432/nanolink
    username: nanolink
    password: ${DB_PASSWORD}

  jpa:
    hibernate:
      ddl-auto: validate  # IMPORTANTE: apenas validar, não alterar!
    show-sql: false
```

### 2. Migration Scripts

#### V1__create_urls_table.sql
```sql
-- Migration: Create initial schema for URLs table
-- Author: @Architect
-- Date: 2026-01-15
-- Description: Creates the main 'urls' table with unique code constraint

CREATE TABLE urls (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(20) NOT NULL,
    original_url TEXT NOT NULL,
    access_count BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_accessed_at TIMESTAMP
);

-- Unique constraint on code (core business rule)
ALTER TABLE urls ADD CONSTRAINT uk_urls_code UNIQUE (code);

-- Comments for documentation
COMMENT ON TABLE urls IS 'Stores shortened URLs with access statistics';
COMMENT ON COLUMN urls.code IS 'Unique Base62 code (6-20 characters)';
COMMENT ON COLUMN urls.original_url IS 'Original long URL';
COMMENT ON COLUMN urls.access_count IS 'Number of times the short URL was accessed';
COMMENT ON COLUMN urls.created_at IS 'Timestamp when URL was created';
COMMENT ON COLUMN urls.updated_at IS 'Timestamp of last update (auto-updated)';
COMMENT ON COLUMN urls.last_accessed_at IS 'Timestamp of last access (redirect)';
```

#### V2__add_indexes.sql
```sql
-- Migration: Add performance indexes
-- Author: @Architect
-- Date: 2026-01-15
-- Description: Adds indexes for fast lookups and analytics queries

-- Primary index: Fast lookup by code (most common query)
CREATE UNIQUE INDEX idx_urls_code ON urls(code);

-- Analytics: Find recently created URLs
CREATE INDEX idx_urls_created_at ON urls(created_at DESC);

-- Analytics: Find most accessed URLs
CREATE INDEX idx_urls_access_count ON urls(access_count DESC);

-- Analyze table for query planner
ANALYZE urls;
```

#### V3__add_updated_at_trigger.sql
```sql
-- Migration: Add trigger to auto-update 'updated_at' column
-- Author: @Architect
-- Date: 2026-01-15
-- Description: Creates trigger function to maintain updated_at timestamp

-- Function to update 'updated_at' column
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- Trigger to execute function before UPDATE
CREATE TRIGGER trigger_urls_updated_at
    BEFORE UPDATE ON urls
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

COMMENT ON FUNCTION update_updated_at_column() IS 'Auto-updates updated_at timestamp on row modification';
```

#### V4__add_sample_data.sql (Development Only)
```sql
-- Migration: Add sample data for development/testing
-- Author: @Architect
-- Date: 2026-01-15
-- Description: Inserts sample URLs for local development
-- NOTE: This should be conditional or environment-specific

-- Check if we're in development environment
DO $$
BEGIN
    IF current_database() = 'nanolink_dev' THEN
        INSERT INTO urls (code, original_url, access_count) VALUES
            ('sample', 'https://example.com/very-long-url-for-testing-purposes', 0),
            ('test01', 'https://github.com/nanolink/nanolink-mvp', 5),
            ('demo12', 'https://docs.spring.io/spring-boot/docs/current/reference/html/', 12);

        RAISE NOTICE 'Sample data inserted for development environment';
    ELSE
        RAISE NOTICE 'Skipping sample data insertion (not in development environment)';
    END IF;
END $$;
```

### 3. Repeatable Migrations

#### R__refresh_statistics_view.sql
```sql
-- Repeatable Migration: Refresh statistics view
-- Author: @Architect
-- Date: 2026-01-15
-- Description: Creates/updates materialized view for analytics
-- NOTE: Repeatable migrations run whenever their checksum changes

CREATE OR REPLACE VIEW v_url_statistics AS
SELECT
    DATE_TRUNC('day', created_at) AS date,
    COUNT(*) AS urls_created,
    SUM(access_count) AS total_accesses
FROM urls
GROUP BY DATE_TRUNC('day', created_at)
ORDER BY date DESC;

COMMENT ON VIEW v_url_statistics IS 'Daily statistics of URL creation and access';
```

### 4. Flyway Schema History

Flyway mantém histórico na tabela `flyway_schema_history`:

```sql
SELECT
    installed_rank,
    version,
    description,
    type,
    script,
    checksum,
    installed_by,
    installed_on,
    execution_time,
    success
FROM flyway_schema_history
ORDER BY installed_rank;
```

Exemplo de saída:
```
installed_rank | version | description           | success | installed_on
---------------|---------|----------------------|---------|------------------
1              | 1       | create urls table    | true    | 2026-01-15 10:00
2              | 2       | add indexes          | true    | 2026-01-15 10:01
3              | 3       | add updated at trigger| true    | 2026-01-15 10:01
```

## Migration Best Practices

### 1. Naming Convention
```
V{version}__{description}.sql

V1__create_urls_table.sql         ✅ Correto
V2__add_indexes.sql               ✅ Correto
V3__add-indexes.sql               ❌ Usar underscore, não hífen
V003__add_indexes.sql             ⚠️  OK, mas evitar zero-padding
v4__add_column.sql                ❌ V maiúsculo obrigatório
```

### 2. Idempotência
```sql
-- ❌ NÃO FAZER (falha se já existe)
CREATE TABLE urls (...);

-- ✅ FAZER (seguro para re-executar)
CREATE TABLE IF NOT EXISTS urls (...);

-- ❌ NÃO FAZER (falha se coluna já existe)
ALTER TABLE urls ADD COLUMN new_field VARCHAR(50);

-- ✅ FAZER (seguro)
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'urls' AND column_name = 'new_field'
    ) THEN
        ALTER TABLE urls ADD COLUMN new_field VARCHAR(50);
    END IF;
END $$;
```

### 3. Transações
```sql
-- Flyway executa cada migration em uma transação
-- Se algum comando falhar, toda migration é revertida

-- ❌ Evitar comandos que não suportam transações
CREATE INDEX CONCURRENTLY idx_urls_code ON urls(code);

-- ✅ Usar comandos transacionais em migrations
CREATE INDEX idx_urls_code ON urls(code);
```

### 4. Performance
```sql
-- ❌ NÃO FAZER (lock exclusivo em produção)
ALTER TABLE urls ADD COLUMN new_field VARCHAR(50);

-- ✅ FAZER (lock compartilhado, não bloqueia leituras)
ALTER TABLE urls ADD COLUMN new_field VARCHAR(50) DEFAULT NULL;

-- Para grandes tabelas, considerar:
-- 1. Adicionar coluna com DEFAULT
-- 2. Popular coluna em batches (fora da migration)
-- 3. Adicionar constraint NOT NULL depois
```

### 5. Rollback Strategy
```sql
-- Flyway Community não tem undo automático
-- Estratégia: criar migration "reversa" manualmente

-- V10__add_expiration_column.sql
ALTER TABLE urls ADD COLUMN expires_at TIMESTAMP;

-- Se necessário reverter, criar:
-- V11__remove_expiration_column.sql
ALTER TABLE urls DROP COLUMN IF EXISTS expires_at;
```

## Environment-Specific Configuration

### Development
```yaml
spring:
  flyway:
    enabled: true
    clean-on-validation-error: true  # Permitir limpar em dev
    baseline-on-migrate: true
```

### Staging
```yaml
spring:
  flyway:
    enabled: true
    clean-disabled: true             # Nunca limpar!
    validate-on-migrate: true
    out-of-order: false
```

### Production
```yaml
spring:
  flyway:
    enabled: true
    clean-disabled: true             # CRÍTICO: nunca limpar!
    validate-on-migrate: true
    out-of-order: false
    ignore-missing-migrations: false # Strict validation
```

## Troubleshooting

### Problema 1: Migration Failed
```bash
# Sintoma: Migration falhou, Flyway marca como failed
# Solução 1: Corrigir migration e executar repair

# 1. Conectar ao banco
psql -U nanolink -d nanolink

# 2. Verificar histórico
SELECT * FROM flyway_schema_history WHERE success = false;

# 3. Remover entry falhada
DELETE FROM flyway_schema_history WHERE version = '5';

# 4. Corrigir script V5__....sql

# 5. Reiniciar aplicação (Flyway executará novamente)
```

### Problema 2: Checksum Mismatch
```bash
# Sintoma: Flyway detecta que migration foi alterada
# Solução: Usar flyway repair (apenas em dev!)

mvn flyway:repair

# OU via Spring Boot
spring:
  flyway:
    repair: true  # CUIDADO: apenas em desenvolvimento!
```

### Problema 3: Schema Drift
```bash
# Sintoma: Alguém alterou banco manualmente
# Solução: Sincronizar com migration

# 1. Gerar DDL das mudanças manuais
pg_dump -U nanolink -d nanolink --schema-only > schema.sql

# 2. Criar nova migration com as mudanças
# V{next}__fix_schema_drift.sql

# 3. Aplicar migration
mvn flyway:migrate
```

## Monitoring & Observability

### Flyway Metrics
```java
@Component
public class FlywayMetrics {

    private final Flyway flyway;
    private final MeterRegistry meterRegistry;

    @PostConstruct
    public void registerMetrics() {
        MigrationInfo[] migrations = flyway.info().all();

        meterRegistry.gauge("flyway.migrations.pending",
            Arrays.stream(migrations)
                .filter(m -> m.getState() == MigrationState.PENDING)
                .count());

        meterRegistry.gauge("flyway.migrations.applied",
            Arrays.stream(migrations)
                .filter(m -> m.getState() == MigrationState.SUCCESS)
                .count());

        meterRegistry.gauge("flyway.migrations.failed",
            Arrays.stream(migrations)
                .filter(m -> m.getState() == MigrationState.FAILED)
                .count());
    }
}
```

### Health Check
```yaml
management:
  health:
    flyway:
      enabled: true

# GET /actuator/health
# {
#   "flyway": {
#     "status": "UP",
#     "details": {
#       "migrationsApplied": 5,
#       "migrationsPending": 0
#     }
#   }
# }
```

## Alternatives Considered

### 1. Liquibase
```xml
<changeSet id="1" author="architect">
    <createTable tableName="urls">
        <column name="id" type="bigint" autoIncrement="true">
            <constraints primaryKey="true"/>
        </column>
    </createTable>
</changeSet>
```

**Rejeitado porque:**
- XML/YAML menos legível que SQL puro
- Curva de aprendizado maior
- Over-engineering para MVP
- Flyway é suficiente para necessidades atuais

**Vantagens perdidas:**
- Database-agnostic (portable entre PostgreSQL, MySQL, etc.)
- Rollback automático
- Preconditions e contexts avançados

### 2. JPA DDL Auto (hibernate.ddl-auto=update)
```yaml
spring:
  jpa:
    hibernate:
      ddl-auto: update  # ❌ NÃO USAR EM PRODUÇÃO!
```

**Rejeitado porque:**
- Sem controle sobre mudanças
- Sem versionamento
- Não detecta remoção de colunas
- Não suporta data migrations
- Perigoso em produção

### 3. Manual SQL Scripts
```bash
psql -U nanolink -d nanolink -f scripts/001_create_schema.sql
```

**Rejeitado porque:**
- Sem rastreabilidade automática
- Propenso a erros humanos
- Difícil sincronizar múltiplos ambientes
- Sem integração com CI/CD

## Future Enhancements

### Phase 2: Blue-Green Deployments
```sql
-- Migrations compatíveis com versões anterior e posterior
-- Exemplo: adicionar coluna nullable, popular, tornar NOT NULL

-- V10__add_new_column_step1.sql
ALTER TABLE urls ADD COLUMN new_field VARCHAR(50) DEFAULT NULL;

-- Deploy nova versão (app usa new_field se disponível)

-- V11__add_new_column_step2.sql
UPDATE urls SET new_field = 'default_value' WHERE new_field IS NULL;

-- V12__add_new_column_step3.sql
ALTER TABLE urls ALTER COLUMN new_field SET NOT NULL;
```

### Phase 3: Flyway Teams (Undo)
```sql
-- V10__add_feature.sql
ALTER TABLE urls ADD COLUMN feature_flag BOOLEAN DEFAULT false;

-- U10__add_feature.sql (undo migration)
ALTER TABLE urls DROP COLUMN feature_flag;
```

### Phase 4: Database Sharding
```sql
-- Criar migrations por shard
-- V1__create_schema_shard_0.sql
-- V1__create_schema_shard_1.sql
-- V1__create_schema_shard_2.sql
```

## References
- [Flyway Documentation](https://documentation.red-gate.com/fd)
- [Flyway Best Practices](https://documentation.red-gate.com/fd/bestpractices)
- [Spring Boot Flyway Integration](https://docs.spring.io/spring-boot/docs/current/reference/html/howto.html#howto.data-initialization.migration-tool.flyway)
- [Database Migrations Done Right](https://www.brunton-spall.co.uk/post/2014/05/06/database-migrations-done-right/)

---
> *Generated by Claude Code - @Architect*
