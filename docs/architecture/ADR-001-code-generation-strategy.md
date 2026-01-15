# ADR-001: Estratégia de Geração de Códigos Únicos

**Status:** Accepted
**Date:** 2026-01-15
**Deciders:** @Architect, @Dev, @Product

## Context

O NanoLink precisa gerar códigos curtos e únicos para cada URL encurtada. Esses códigos devem ser:
- **Curtos**: Idealmente 6-8 caracteres para URLs realmente "nano"
- **Únicos**: Sem colisões entre diferentes URLs
- **Seguros**: Resistentes a enumeração e previsibilidade
- **Performáticos**: Geração rápida (< 10ms)
- **Escaláveis**: Suportar milhões de URLs sem degradação

Alternativas avaliadas:
1. **Contador incremental** (1, 2, 3...) + Base62
2. **Hash SHA-256** truncado
3. **UUID** truncado
4. **Snowflake ID** + Base62
5. **Random Base62** com retry em colisão

## Decision

Adotaremos a estratégia **Random Base62 com retry em colisão** pelos seguintes motivos:

### Algoritmo escolhido:
```
1. Gerar 6 caracteres aleatórios usando Base62 [a-zA-Z0-9]
2. Verificar se o código já existe no banco (SELECT EXISTS)
3. Se existir, gerar novo código (máximo 3 tentativas)
4. Se não existir, usar o código gerado
```

### Base62 Charset:
```
abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789
(62 caracteres)
```

### Espaço de endereçamento:
- **6 caracteres**: 62^6 = ~56 bilhões de combinações
- **7 caracteres**: 62^7 = ~3.5 trilhões de combinações

Para o MVP, iniciaremos com **6 caracteres**, com possibilidade de expandir para 7 se necessário.

## Consequences

### Positive
- **Simplicidade**: Implementação direta sem dependências externas
- **Performance**: Geração de código local, sem coordenação distribuída
- **Espaço suficiente**: 56 bilhões de combinações para o MVP
- **Legibilidade**: Códigos amigáveis (apenas alfanuméricos)
- **Imprevisibilidade**: Códigos aleatórios dificultam enumeração
- **Horizontal scaling**: Cada instância pode gerar códigos independentemente

### Negative
- **Possibilidade de colisão**: Baixa probabilidade, mas existe
- **Retry overhead**: Em caso de colisão, necessário retry (aumenta latência)
- **Query extra**: Necessário verificar existência no banco antes de inserir

### Mitigação de Riscos
- **Probabilidade de colisão** com 1 milhão de URLs: ~0.003%
- **Retry máximo**: 3 tentativas (probabilidade de falha: ~2.7e-14%)
- **Índice único** no banco garante integridade
- **Monitoramento** de taxa de colisão via métricas

## Alternatives Considered

### 1. Contador Incremental + Base62
```
Exemplo: 1 → "b", 2 → "c", 1000000 → "4c92"
```
**Rejeitado porque:**
- Previsível: usuários podem enumerar todas as URLs
- Problemas de concorrência em ambiente distribuído
- Necessita coordenação centralizada (Redis/Database sequence)

### 2. Hash SHA-256 Truncado
```
Exemplo: SHA256(url) → truncar primeiros 6 caracteres
```
**Rejeitado porque:**
- Mesma URL sempre gera o mesmo código (problema para múltiplos encurtamentos)
- Alta probabilidade de colisão ao truncar (birthday paradox)
- Não permite customização futura do código

### 3. UUID Truncado
```
Exemplo: UUID → remover hífens → pegar 6 caracteres
```
**Rejeitado porque:**
- UUIDs são hexadecimais (apenas 16 caracteres), não Base62
- Códigos mais longos para mesmo espaço de endereçamento
- Desperdício de entropia

### 4. Snowflake ID + Base62
```
Exemplo: Snowflake(timestamp+node+seq) → converter para Base62
```
**Rejeitado porque:**
- Complexidade desnecessária para MVP
- Necessita coordenação de node IDs
- Códigos mais longos (9-11 caracteres)
- Over-engineering para escala atual

## Implementation Notes

### Classe Java (sem Lombok)

```java
package com.nanolink.service;

import java.security.SecureRandom;

public class CodeGenerator {
    private static final String BASE62_CHARS =
        "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int CODE_LENGTH = 6;
    private static final int MAX_RETRIES = 3;
    private final SecureRandom random;

    public CodeGenerator() {
        this.random = new SecureRandom();
    }

    public String generate() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            int index = random.nextInt(BASE62_CHARS.length());
            code.append(BASE62_CHARS.charAt(index));
        }
        return code.toString();
    }
}
```

### Repository Check

```java
@Repository
public interface UrlRepository extends JpaRepository<UrlEntity, Long> {
    boolean existsByCode(String code);
    Optional<UrlEntity> findByCode(String code);
}
```

### Service Logic

```java
public String generateUniqueCode() {
    for (int attempt = 0; attempt < MAX_RETRIES; attempt++) {
        String code = codeGenerator.generate();
        if (!urlRepository.existsByCode(code)) {
            return code;
        }
        log.warn("Code collision detected: {}, attempt: {}", code, attempt + 1);
    }
    throw new CodeGenerationException("Failed to generate unique code after " + MAX_RETRIES + " attempts");
}
```

### Database Constraint

```sql
CREATE UNIQUE INDEX idx_urls_code ON urls(code);
```

### Monitoramento

Métricas a serem expostas via Micrometer:
- `nanolink.code.generation.collisions` (counter)
- `nanolink.code.generation.duration` (timer)
- `nanolink.code.generation.retries` (histogram)

## Future Considerations

### Expansão para 7 caracteres
Se a taxa de colisão ultrapassar 0.1%, considerar aumentar para 7 caracteres:
```java
private static final int CODE_LENGTH = 7; // 3.5 trilhões de combinações
```

### Custom Short Codes
Para features futuras (premium), permitir usuários escolherem códigos customizados:
```java
public String createCustomCode(String customCode) {
    if (customCode.length() < 3 || customCode.length() > 20) {
        throw new InvalidCodeException("Custom code must be 3-20 characters");
    }
    if (!customCode.matches("[a-zA-Z0-9]+")) {
        throw new InvalidCodeException("Custom code must be alphanumeric");
    }
    if (urlRepository.existsByCode(customCode)) {
        throw new CodeAlreadyExistsException("Code already in use");
    }
    return customCode;
}
```

---
> *Generated by Claude Code - @Architect*
