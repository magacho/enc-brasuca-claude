# ADR-004: Contratos da API REST

**Status:** Accepted
**Date:** 2026-01-15
**Deciders:** @Architect, @Product, @Dev

## Context

O NanoLink MVP precisa de contratos de API bem definidos que:
- Sejam RESTful e sigam convenções HTTP
- Forneçam respostas consistentes e previsíveis
- Incluam validação e tratamento de erros adequado
- Suportem versionamento futuro
- Sejam documentados com OpenAPI/Swagger

As operações principais são:
1. Encurtar URL (POST)
2. Redirecionar para URL original (GET)
3. Obter estatísticas de acesso (GET)
4. Health check (GET)

## Decision

Adotaremos os seguintes contratos de API REST para o NanoLink MVP:

### Base URL
```
Production:  https://nano.link
Development: http://localhost:8080
```

### Endpoints

#### 1. Encurtar URL

**Request:**
```http
POST /api/shorten
Content-Type: application/json

{
  "originalUrl": "https://example.com/very-long-url-that-needs-shortening"
}
```

**Response (201 Created):**
```http
HTTP/1.1 201 Created
Content-Type: application/json
Location: https://nano.link/abc123

{
  "code": "abc123",
  "shortUrl": "https://nano.link/abc123",
  "originalUrl": "https://example.com/very-long-url-that-needs-shortening",
  "createdAt": "2026-01-15T14:30:00Z"
}
```

**Validations:**
- `originalUrl` é obrigatório (não pode ser null/vazio)
- `originalUrl` deve começar com `http://` ou `https://`
- `originalUrl` deve ter comprimento máximo de 2048 caracteres
- `originalUrl` deve ser uma URL válida

**Error Responses:**

*400 Bad Request - URL inválida:*
```json
{
  "status": 400,
  "message": "URL must start with http:// or https://",
  "timestamp": 1737816600000
}
```

*500 Internal Server Error - Falha ao gerar código:*
```json
{
  "status": 500,
  "message": "Failed to generate unique code after 3 attempts",
  "timestamp": 1737816600000
}
```

#### 2. Redirecionar para URL Original

**Request:**
```http
GET /{code}
```

**Response (302 Found):**
```http
HTTP/1.1 302 Found
Location: https://example.com/very-long-url-that-needs-shortening
```

**Error Response (404 Not Found):**
```http
HTTP/1.1 404 Not Found
Content-Type: application/json

{
  "status": 404,
  "message": "Short URL not found: abc123",
  "timestamp": 1737816600000
}
```

**Behavior:**
- Incrementa contador de acessos (`access_count`)
- Atualiza `last_accessed_at`
- Retorna HTTP 302 (redirect temporário) ao invés de 301 (permanente)

#### 3. Obter Estatísticas de Acesso

**Request:**
```http
GET /api/stats/{code}
```

**Response (200 OK):**
```http
HTTP/1.1 200 OK
Content-Type: application/json

{
  "code": "abc123",
  "shortUrl": "https://nano.link/abc123",
  "originalUrl": "https://example.com/very-long-url-that-needs-shortening",
  "accessCount": 42,
  "createdAt": "2026-01-15T14:30:00Z",
  "lastAccessedAt": "2026-01-15T18:45:30Z"
}
```

**Error Response (404 Not Found):**
```json
{
  "status": 404,
  "message": "Short URL not found: abc123",
  "timestamp": 1737816600000
}
```

#### 4. Health Check

**Request:**
```http
GET /actuator/health
```

**Response (200 OK):**
```http
HTTP/1.1 200 OK
Content-Type: application/json

{
  "status": "UP",
  "components": {
    "db": {
      "status": "UP"
    },
    "diskSpace": {
      "status": "UP"
    },
    "ping": {
      "status": "UP"
    }
  }
}
```

**Response (503 Service Unavailable) - Database down:**
```json
{
  "status": "DOWN",
  "components": {
    "db": {
      "status": "DOWN",
      "details": {
        "error": "Connection refused"
      }
    }
  }
}
```

### Diagrama de Fluxo API

```mermaid
sequenceDiagram
    participant Client
    participant Controller
    participant Service
    participant Repository
    participant Database

    Note over Client,Database: Fluxo 1: Encurtar URL
    Client->>Controller: POST /api/shorten
    Controller->>Service: shortenUrl(originalUrl)
    Service->>Service: generateUniqueCode()
    Service->>Repository: existsByCode(code)
    Repository->>Database: SELECT EXISTS
    Database-->>Repository: false
    Repository-->>Service: false
    Service->>Repository: save(UrlEntity)
    Repository->>Database: INSERT INTO urls
    Database-->>Repository: UrlEntity
    Repository-->>Service: UrlEntity
    Service-->>Controller: ShortenUrlResponse
    Controller-->>Client: 201 Created + JSON

    Note over Client,Database: Fluxo 2: Redirecionar
    Client->>Controller: GET /abc123
    Controller->>Service: getOriginalUrl(code)
    Service->>Repository: findByCode(code)
    Repository->>Database: SELECT WHERE code='abc123'
    Database-->>Repository: UrlEntity
    Repository-->>Service: UrlEntity
    Service->>Repository: incrementAccessCount(code)
    Repository->>Database: UPDATE access_count
    Service-->>Controller: originalUrl
    Controller-->>Client: 302 Redirect

    Note over Client,Database: Fluxo 3: Estatísticas
    Client->>Controller: GET /api/stats/abc123
    Controller->>Service: getStats(code)
    Service->>Repository: findByCode(code)
    Repository->>Database: SELECT WHERE code='abc123'
    Database-->>Repository: UrlEntity
    Repository-->>Service: UrlEntity
    Service-->>Controller: UrlStatsResponse
    Controller-->>Client: 200 OK + JSON
```

## Consequences

### Positive
- **RESTful**: Segue convenções HTTP (verbos, status codes)
- **Consistência**: Respostas padronizadas com mesmo formato
- **Validação**: Erros claros e descritivos
- **Performance**: Redirecionamento direto (302) sem JSON overhead
- **Observabilidade**: Health check para monitoramento
- **Documentação**: Contratos explícitos facilitam integração

### Negative
- **Sem autenticação**: URLs são públicas (sem controle de acesso)
- **Sem rate limiting**: Vulnerável a abuse (spam de URLs)
- **Sem paginação**: `/api/stats` não lista múltiplas URLs
- **Sem versionamento explícito**: `/api/v1/...` não implementado

### Trade-offs Aceitos para MVP
- **302 vs 301**: Escolhemos 302 (temporário) para permitir mudanças futuras
- **Sem DELETE endpoint**: MVP não permite deletar URLs
- **Sem PATCH endpoint**: Não é possível editar URL original
- **Estatísticas limitadas**: Apenas contador agregado

## Alternatives Considered

### 1. GraphQL ao invés de REST
```graphql
mutation ShortenUrl($url: String!) {
  shortenUrl(originalUrl: $url) {
    code
    shortUrl
  }
}
```
**Rejeitado porque:**
- Over-engineering para operações simples
- REST é mais adequado para redirecionamentos (302)
- Maior complexidade de implementação e learning curve

### 2. Versionamento na URL (/api/v1/)
```http
POST /api/v1/shorten
GET /api/v1/stats/{code}
```
**Rejeitado porque:**
- MVP não necessita versionamento inicial
- Pode ser adicionado em versão futura sem breaking changes
- Header `Accept: application/vnd.nanolink.v1+json` é alternativa

### 3. JSON no Redirecionamento (ao invés de 302)
```http
GET /{code}
→ 200 OK + { "originalUrl": "...", "redirect": true }
```
**Rejeitado porque:**
- Clientes HTTP esperam 302 redirect
- Browsers não redirecionam automaticamente com 200 OK
- Adiciona latência desnecessária (parse JSON + redirect manual)

### 4. PUT ao invés de POST para Encurtar
```http
PUT /api/urls/{code}
Body: { "originalUrl": "..." }
```
**Rejeitado porque:**
- PUT é idempotente e requer conhecimento prévio do `code`
- POST é semântica correta para "criar novo recurso"
- `code` é gerado pelo servidor, não pelo cliente

## Implementation Notes

### DTOs (Data Transfer Objects)

```java
// Request DTO
package com.nanolink.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ShortenUrlRequest(
    @NotBlank(message = "URL cannot be empty")
    @Pattern(regexp = "^https?://.*", message = "URL must start with http:// or https://")
    @Size(max = 2048, message = "URL must not exceed 2048 characters")
    String originalUrl
) {}
```

```java
// Response DTOs
package com.nanolink.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

public record ShortenUrlResponse(
    String code,
    String shortUrl,
    String originalUrl,
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    LocalDateTime createdAt
) {}

public record UrlStatsResponse(
    String code,
    String shortUrl,
    String originalUrl,
    Long accessCount,
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    LocalDateTime createdAt,
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    LocalDateTime lastAccessedAt
) {}

public record ErrorResponse(
    Integer status,
    String message,
    Long timestamp
) {}
```

### Controllers

```java
package com.nanolink.controller;

import com.nanolink.dto.request.ShortenUrlRequest;
import com.nanolink.dto.response.ShortenUrlResponse;
import com.nanolink.dto.response.UrlStatsResponse;
import com.nanolink.service.UrlService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.view.RedirectView;

import java.net.URI;

@RestController
public class UrlController {

    private final UrlService urlService;

    public UrlController(UrlService urlService) {
        this.urlService = urlService;
    }

    @PostMapping("/api/shorten")
    public ResponseEntity<ShortenUrlResponse> shortenUrl(@Valid @RequestBody ShortenUrlRequest request) {
        ShortenUrlResponse response = urlService.shortenUrl(request.originalUrl());
        URI location = URI.create(response.shortUrl());
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/{code}")
    public RedirectView redirect(@PathVariable String code) {
        String originalUrl = urlService.getOriginalUrlAndIncrementCount(code);
        RedirectView redirectView = new RedirectView();
        redirectView.setUrl(originalUrl);
        redirectView.setStatusCode(HttpStatus.FOUND); // 302
        return redirectView;
    }

    @GetMapping("/api/stats/{code}")
    public ResponseEntity<UrlStatsResponse> getStats(@PathVariable String code) {
        UrlStatsResponse response = urlService.getStats(code);
        return ResponseEntity.ok(response);
    }
}
```

### Exception Handling

```java
package com.nanolink.exception;

import com.nanolink.dto.response.ErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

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

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult()
            .getFieldErrors()
            .stream()
            .map(FieldError::getDefaultMessage)
            .collect(Collectors.joining(", "));

        ErrorResponse error = new ErrorResponse(
            HttpStatus.BAD_REQUEST.value(),
            message,
            System.currentTimeMillis()
        );
        return ResponseEntity.badRequest().body(error);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(Exception ex) {
        ErrorResponse error = new ErrorResponse(
            HttpStatus.INTERNAL_SERVER_ERROR.value(),
            "An unexpected error occurred",
            System.currentTimeMillis()
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
    }
}
```

### OpenAPI/Swagger Configuration

```java
package com.nanolink.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.Contact;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI nanoLinkOpenAPI() {
        return new OpenAPI()
            .info(new Info()
                .title("NanoLink API")
                .description("URL Shortener Service - MVP")
                .version("1.0.0")
                .contact(new Contact()
                    .name("NanoLink Team")
                    .email("support@nano.link")));
    }
}
```

**Acesso à documentação:**
- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs

## Testing Strategy

### cURL Examples

```bash
# 1. Encurtar URL
curl -X POST http://localhost:8080/api/shorten \
  -H "Content-Type: application/json" \
  -d '{"originalUrl": "https://example.com/very-long-url"}'

# 2. Redirecionar (seguir redirect)
curl -L http://localhost:8080/abc123

# 3. Obter estatísticas
curl http://localhost:8080/api/stats/abc123

# 4. Health check
curl http://localhost:8080/actuator/health
```

### Integration Test Example

```java
package com.nanolink.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class UrlApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void fullWorkflow_shortenRedirectAndStats() throws Exception {
        // 1. Shorten URL
        String code = mockMvc.perform(post("/api/shorten")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"originalUrl\": \"https://example.com/test\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.code").exists())
            .andReturn()
            .getResponse()
            .getContentAsString();

        String extractedCode = code.split("\"code\":\"")[1].split("\"")[0];

        // 2. Redirect
        mockMvc.perform(get("/" + extractedCode))
            .andExpect(status().isFound())
            .andExpect(header().string("Location", "https://example.com/test"));

        // 3. Get stats
        mockMvc.perform(get("/api/stats/" + extractedCode))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessCount").value(1));
    }
}
```

## Performance Requirements

| Endpoint | Target Latency (p95) | Target Throughput |
|----------|---------------------|-------------------|
| POST /api/shorten | < 200ms | 100 req/s |
| GET /{code} | < 100ms | 500 req/s |
| GET /api/stats/{code} | < 100ms | 200 req/s |
| GET /actuator/health | < 50ms | 1000 req/s |

## Future Enhancements

### Phase 2: Batch Operations
```http
POST /api/shorten/batch
Body: { "urls": ["url1", "url2", ...] }
```

### Phase 3: Custom Codes
```http
POST /api/shorten
Body: { "originalUrl": "...", "customCode": "my-link" }
```

### Phase 4: Analytics API
```http
GET /api/stats/{code}/analytics
Response: { "clicksByDay": [...], "clicksByCountry": [...] }
```

### Phase 5: QR Code Generation
```http
GET /api/qr/{code}
Response: PNG image
```

---
> *Generated by Claude Code - @Architect*
