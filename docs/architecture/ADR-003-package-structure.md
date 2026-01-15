# ADR-003: Estrutura de Pacotes e Arquitetura em Camadas

**Status:** Accepted
**Date:** 2026-01-15
**Deciders:** @Architect, @Dev

## Context

O NanoLink precisa de uma estrutura de pacotes clara e bem organizada que:
- Siga as melhores práticas de Spring Boot
- Facilite manutenção e evolução do código
- Separe responsabilidades (Separation of Concerns)
- Permita testes unitários e de integração eficientes
- Seja intuitiva para novos desenvolvedores (humanos e agentes de IA)

Considerações importantes:
- **Sem Lombok**: Código explícito para melhor compatibilidade com agentes de IA
- **Clean Architecture**: Separação clara de camadas
- **SOLID Principles**: Especialmente Single Responsibility e Dependency Inversion

## Decision

Adotaremos uma arquitetura em camadas (Layered Architecture) com a seguinte estrutura de pacotes:

```
com.nanolink
├── NanoLinkApplication.java          # Main class
├── controller/                        # REST Controllers (Web Layer)
│   ├── UrlController.java
│   └── HealthController.java
├── service/                           # Business Logic (Service Layer)
│   ├── UrlService.java
│   ├── CodeGenerator.java
│   └── StatsService.java
├── repository/                        # Data Access (Persistence Layer)
│   └── UrlRepository.java
├── entity/                            # JPA Entities (Domain Model)
│   └── UrlEntity.java
├── dto/                               # Data Transfer Objects
│   ├── request/
│   │   └── ShortenUrlRequest.java
│   └── response/
│       ├── ShortenUrlResponse.java
│       └── UrlStatsResponse.java
├── exception/                         # Custom Exceptions
│   ├── CodeGenerationException.java
│   ├── UrlNotFoundException.java
│   └── InvalidUrlException.java
├── config/                            # Configuration Classes
│   ├── WebConfig.java
│   └── SecurityConfig.java
└── util/                              # Utility Classes
    └── UrlValidator.java
```

### Diagrama de Camadas

```mermaid
graph TB
    subgraph "Presentation Layer"
        Controller[Controllers<br/>REST Endpoints]
    end

    subgraph "Service Layer"
        Service[Services<br/>Business Logic]
        CodeGen[Code Generator]
    end

    subgraph "Persistence Layer"
        Repository[Repositories<br/>Data Access]
    end

    subgraph "Domain Layer"
        Entity[Entities<br/>Domain Model]
        DTO[DTOs<br/>Data Transfer]
    end

    Client[HTTP Client] --> Controller
    Controller --> DTO
    Controller --> Service
    Service --> Repository
    Service --> CodeGen
    Repository --> Entity

    style Controller fill:#e1f5ff
    style Service fill:#fff4e1
    style Repository fill:#f0ffe1
    style Entity fill:#ffe1f5
```

### Fluxo de Dependências

```
Controller → Service → Repository → Entity
    ↓          ↓
   DTO    Code Generator
```

**Princípio**: Camadas externas dependem de camadas internas, nunca o contrário.

## Consequences

### Positive
- **Separação clara de responsabilidades**: Cada camada tem um propósito específico
- **Testabilidade**: Fácil mockar dependências entre camadas
- **Manutenibilidade**: Mudanças em uma camada não afetam outras
- **Legibilidade**: Estrutura intuitiva para novos desenvolvedores
- **Escalabilidade**: Fácil adicionar novos endpoints/serviços
- **Compatibilidade com IA**: Código explícito (sem Lombok) facilita análise por agentes

### Negative
- **Boilerplate**: Mais código (getters/setters sem Lombok)
- **Over-engineering para MVP**: Estrutura robusta para aplicação simples
- **Duplicação de código**: DTOs e Entities têm campos similares

### Mitigações
- **MapStruct** (futuramente): Para mapping entre DTOs e Entities
- **Records Java 17+**: Para DTOs imutáveis (reduz boilerplate)
- **Code generation**: Agentes de IA podem gerar código repetitivo

## Alternatives Considered

### 1. Estrutura por Feature (Vertical Slicing)
```
com.nanolink
├── shorten/
│   ├── ShortenController.java
│   ├── ShortenService.java
│   └── ShortenRequest.java
├── redirect/
│   ├── RedirectController.java
│   └── RedirectService.java
└── stats/
    ├── StatsController.java
    └── StatsService.java
```
**Rejeitado porque:**
- Dificulta reutilização de código (repository, entity)
- Menos familiar para desenvolvedores Spring Boot
- Complexidade desnecessária para MVP com poucas features

### 2. Hexagonal Architecture (Ports & Adapters)
```
com.nanolink
├── domain/        # Core business logic
├── application/   # Use cases
├── infrastructure/
│   ├── web/       # REST adapters
│   └── persistence/ # Database adapters
```
**Rejeitado porque:**
- Over-engineering para escopo do MVP
- Curva de aprendizado mais alta
- Mais adequado para sistemas complexos com múltiplos adapters

### 3. Monolith com Módulos Maven
```
nanolink/
├── nanolink-core/       # Domain + Use Cases
├── nanolink-web/        # REST API
└── nanolink-persistence/ # Database
```
**Rejeitado porque:**
- Complexidade de build desnecessária
- MVP não justifica multi-module
- Pode ser adotado em versão futura se necessário

## Implementation Notes

### Main Application Class

```java
package com.nanolink;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class NanoLinkApplication {

    public static void main(String[] args) {
        SpringApplication.run(NanoLinkApplication.class, args);
    }
}
```

### Controller Example

```java
package com.nanolink.controller;

import com.nanolink.dto.request.ShortenUrlRequest;
import com.nanolink.dto.response.ShortenUrlResponse;
import com.nanolink.service.UrlService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class UrlController {

    private final UrlService urlService;

    public UrlController(UrlService urlService) {
        this.urlService = urlService;
    }

    @PostMapping("/shorten")
    public ResponseEntity<ShortenUrlResponse> shortenUrl(@Valid @RequestBody ShortenUrlRequest request) {
        ShortenUrlResponse response = urlService.shortenUrl(request.getOriginalUrl());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
```

### Service Example

```java
package com.nanolink.service;

import com.nanolink.dto.response.ShortenUrlResponse;
import com.nanolink.entity.UrlEntity;
import com.nanolink.repository.UrlRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UrlService {

    private final UrlRepository urlRepository;
    private final CodeGenerator codeGenerator;

    public UrlService(UrlRepository urlRepository, CodeGenerator codeGenerator) {
        this.urlRepository = urlRepository;
        this.codeGenerator = codeGenerator;
    }

    @Transactional
    public ShortenUrlResponse shortenUrl(String originalUrl) {
        String code = generateUniqueCode();
        UrlEntity entity = new UrlEntity(code, originalUrl);
        UrlEntity saved = urlRepository.save(entity);

        return new ShortenUrlResponse(
            saved.getCode(),
            buildShortUrl(saved.getCode()),
            saved.getOriginalUrl(),
            saved.getCreatedAt()
        );
    }

    private String generateUniqueCode() {
        for (int i = 0; i < 3; i++) {
            String code = codeGenerator.generate();
            if (!urlRepository.existsByCode(code)) {
                return code;
            }
        }
        throw new CodeGenerationException("Failed to generate unique code");
    }

    private String buildShortUrl(String code) {
        return "https://nano.link/" + code;
    }
}
```

### DTO Examples (Using Java Records)

```java
package com.nanolink.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ShortenUrlRequest(
    @NotBlank(message = "URL cannot be empty")
    @Pattern(regexp = "^https?://.*", message = "URL must start with http:// or https://")
    String originalUrl
) {}
```

```java
package com.nanolink.dto.response;

import java.time.LocalDateTime;

public record ShortenUrlResponse(
    String code,
    String shortUrl,
    String originalUrl,
    LocalDateTime createdAt
) {}
```

### Exception Handler

```java
package com.nanolink.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(UrlNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleUrlNotFound(UrlNotFoundException ex) {
        ErrorResponse error = new ErrorResponse(
            HttpStatus.NOT_FOUND.value(),
            ex.getMessage(),
            System.currentTimeMillis()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    @ExceptionHandler(CodeGenerationException.class)
    public ResponseEntity<ErrorResponse> handleCodeGeneration(CodeGenerationException ex) {
        ErrorResponse error = new ErrorResponse(
            HttpStatus.INTERNAL_SERVER_ERROR.value(),
            ex.getMessage(),
            System.currentTimeMillis()
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
    }
}

record ErrorResponse(int status, String message, long timestamp) {}
```

## Testing Strategy

### Unit Tests Structure
```
src/test/java/com/nanolink/
├── controller/
│   └── UrlControllerTest.java          # MockMvc tests
├── service/
│   ├── UrlServiceTest.java             # Mockito tests
│   └── CodeGeneratorTest.java          # Pure unit tests
└── repository/
    └── UrlRepositoryTest.java          # @DataJpaTest
```

### Integration Tests
```
src/test/java/com/nanolink/
└── integration/
    └── UrlShortenIntegrationTest.java  # @SpringBootTest
```

### Test Example (Service Layer)

```java
package com.nanolink.service;

import com.nanolink.entity.UrlEntity;
import com.nanolink.repository.UrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UrlServiceTest {

    @Mock
    private UrlRepository urlRepository;

    @Mock
    private CodeGenerator codeGenerator;

    @InjectMocks
    private UrlService urlService;

    @BeforeEach
    void setUp() {
        // Setup common mocks if needed
    }

    @Test
    void shortenUrl_shouldGenerateUniqueCodeAndSave() {
        // Given
        String originalUrl = "https://example.com/very-long-url";
        String generatedCode = "abc123";

        when(codeGenerator.generate()).thenReturn(generatedCode);
        when(urlRepository.existsByCode(generatedCode)).thenReturn(false);
        when(urlRepository.save(any(UrlEntity.class))).thenAnswer(i -> i.getArgument(0));

        // When
        var response = urlService.shortenUrl(originalUrl);

        // Then
        assertNotNull(response);
        assertEquals(generatedCode, response.code());
        assertEquals(originalUrl, response.originalUrl());
        verify(urlRepository, times(1)).save(any(UrlEntity.class));
    }
}
```

## Code Style Guidelines

### Naming Conventions
- **Classes**: PascalCase (e.g., `UrlService`)
- **Methods**: camelCase (e.g., `shortenUrl`)
- **Constants**: UPPER_SNAKE_CASE (e.g., `MAX_RETRIES`)
- **Packages**: lowercase (e.g., `com.nanolink.service`)

### Documentation
- **Public APIs**: Javadoc obrigatório
- **Complex logic**: Comentários inline quando necessário
- **DTOs**: Javadoc nos campos para descrever propósito

### Code Formatting
- **Indentation**: 4 spaces
- **Line length**: Max 120 caracteres
- **Imports**: Organizar e remover não utilizados

## Future Enhancements

### Phase 2: Add Validation Layer
```
com.nanolink.validation/
└── UrlValidator.java
```

### Phase 3: Add Mapper Layer
```
com.nanolink.mapper/
├── UrlMapper.java
└── StatsMapper.java
```

### Phase 4: Add Cache Layer
```
com.nanolink.cache/
└── UrlCacheService.java
```

---
> *Generated by Claude Code - @Architect*
