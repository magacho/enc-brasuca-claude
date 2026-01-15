# ADR-006: Estratégia de Testes e Cobertura de Código

**Status:** Accepted
**Date:** 2026-01-15
**Deciders:** @Architect, @QA, @Dev

## Context

O NanoLink MVP precisa de uma estratégia de testes robusta que:
- Garanta qualidade e confiabilidade do código
- Detecte regressões precocemente
- Facilite refatoração segura
- Permita deploys com confiança
- Atenda requisitos de cobertura de código (mínimo 80%)

Tipos de testes necessários:
- **Testes Unitários**: Validam lógica de negócio isolada
- **Testes de Integração**: Validam interação com banco de dados
- **Testes de API**: Validam contratos REST
- **Testes de Performance**: Validam requisitos não-funcionais

## Decision

Adotaremos uma **pirâmide de testes** com foco em testes unitários e integração, usando JUnit 5, Mockito, e Testcontainers.

### Pirâmide de Testes

```mermaid
graph TB
    subgraph "Testing Pyramid"
        E2E[E2E Tests<br/>5%<br/>Manual Smoke Tests]
        API[API Integration Tests<br/>15%<br/>Full Spring Context]
        Integration[Integration Tests<br/>30%<br/>@DataJpaTest]
        Unit[Unit Tests<br/>50%<br/>Mock Dependencies]
    end

    Unit --> Integration
    Integration --> API
    API --> E2E

    style Unit fill:#d4edda
    style Integration fill:#fff3cd
    style API fill:#cce5ff
    style E2E fill:#f8d7da
```

### Distribuição de Testes

| Tipo | Percentual | Quantidade Alvo | Tempo Exec. |
|------|-----------|----------------|------------|
| Unit Tests | 50% | ~50 testes | < 10s |
| Integration Tests | 30% | ~30 testes | < 30s |
| API Tests | 15% | ~15 testes | < 45s |
| E2E Tests | 5% | ~5 testes | Manual |
| **Total** | **100%** | **~100 testes** | **< 1.5min** |

## Consequences

### Positive
- **Confiança em deploys**: Testes automatizados detectam regressões
- **Refatoração segura**: Alta cobertura permite mudanças sem medo
- **Documentação viva**: Testes servem como exemplos de uso
- **Feedback rápido**: Suite de testes rápida (< 2 minutos)
- **CI/CD friendly**: Testes rodam em pipeline automaticamente
- **Qualidade consistente**: Cobertura > 80% mantida

### Negative
- **Tempo inicial**: Escrever testes leva tempo
- **Manutenção**: Testes precisam ser atualizados junto com código
- **Complexidade**: Configuração de Testcontainers pode ser complexa
- **Custo computacional**: Testes de integração consomem mais recursos

### Trade-offs
- **Cobertura 80% vs 100%**: 80% é pragmático, 100% é perfeccionismo
- **Testes reais vs Mocks**: Balanço entre realismo e velocidade
- **H2 vs Testcontainers**: H2 para unit, Testcontainers para integração

## Implementation Notes

### 1. Unit Tests (50% dos testes)

#### CodeGenerator Tests
```java
package com.nanolink.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.RepeatedTest;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import static org.junit.jupiter.api.Assertions.*;

class CodeGeneratorTest {

    private CodeGenerator codeGenerator;

    @BeforeEach
    void setUp() {
        codeGenerator = new CodeGenerator(new SimpleMeterRegistry());
    }

    @Test
    void generate_shouldReturnSixCharacterCode() {
        String code = codeGenerator.generate();

        assertNotNull(code);
        assertEquals(6, code.length());
    }

    @Test
    void generate_shouldOnlyContainBase62Characters() {
        String code = codeGenerator.generate();

        assertTrue(code.matches("[a-zA-Z0-9]{6}"),
            "Code should only contain alphanumeric characters");
    }

    @RepeatedTest(100)
    void generate_shouldProduceVariedResults() {
        String code1 = codeGenerator.generate();
        String code2 = codeGenerator.generate();

        // Estatisticamente, códigos devem ser diferentes
        // (pode falhar 1 em 56 bilhões de vezes)
        assertNotEquals(code1, code2);
    }

    @Test
    void generate_shouldBeThreadSafe() throws InterruptedException {
        Set<String> codes = ConcurrentHashMap.newKeySet();
        int threadCount = 10;
        int codesPerThread = 1000;

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                for (int j = 0; j < codesPerThread; j++) {
                    codes.add(codeGenerator.generate());
                }
                latch.countDown();
            });
        }

        latch.await();
        executor.shutdown();

        // Quase todos devem ser únicos (colisão < 0.01%)
        assertTrue(codes.size() > 9900); // > 99% únicos
    }
}
```

#### UrlService Tests (com Mocks)
```java
package com.nanolink.service;

import com.nanolink.entity.UrlEntity;
import com.nanolink.exception.CodeGenerationException;
import com.nanolink.exception.UrlNotFoundException;
import com.nanolink.repository.UrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UrlServiceTest {

    @Mock
    private UrlRepository urlRepository;

    @Mock
    private CodeGenerator codeGenerator;

    @InjectMocks
    private UrlService urlService;

    private static final String TEST_URL = "https://example.com/very-long-url";
    private static final String TEST_CODE = "abc123";

    @Test
    void shortenUrl_shouldGenerateCodeAndSave() {
        // Given
        when(codeGenerator.generate()).thenReturn(TEST_CODE);
        when(urlRepository.existsByCode(TEST_CODE)).thenReturn(false);
        when(urlRepository.save(any(UrlEntity.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        // When
        var response = urlService.shortenUrl(TEST_URL);

        // Then
        assertNotNull(response);
        assertEquals(TEST_CODE, response.code());
        assertEquals(TEST_URL, response.originalUrl());
        assertTrue(response.shortUrl().contains(TEST_CODE));

        verify(codeGenerator, times(1)).generate();
        verify(urlRepository, times(1)).existsByCode(TEST_CODE);
        verify(urlRepository, times(1)).save(any(UrlEntity.class));
    }

    @Test
    void shortenUrl_shouldRetryOnCollision() {
        // Given
        String firstCode = "abc123";
        String secondCode = "xyz789";

        when(codeGenerator.generate())
            .thenReturn(firstCode)
            .thenReturn(secondCode);

        when(urlRepository.existsByCode(firstCode)).thenReturn(true);  // Collision
        when(urlRepository.existsByCode(secondCode)).thenReturn(false); // Success

        when(urlRepository.save(any(UrlEntity.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        // When
        var response = urlService.shortenUrl(TEST_URL);

        // Then
        assertEquals(secondCode, response.code());
        verify(codeGenerator, times(2)).generate();
        verify(urlRepository, times(2)).existsByCode(anyString());
    }

    @Test
    void shortenUrl_shouldThrowExceptionAfterMaxRetries() {
        // Given
        when(codeGenerator.generate()).thenReturn(TEST_CODE);
        when(urlRepository.existsByCode(anyString())).thenReturn(true); // Always collision

        // When & Then
        assertThrows(CodeGenerationException.class, () -> {
            urlService.shortenUrl(TEST_URL);
        });

        verify(codeGenerator, times(3)).generate();
        verify(urlRepository, never()).save(any());
    }

    @Test
    void getOriginalUrl_shouldReturnUrlAndIncrementCount() {
        // Given
        UrlEntity entity = new UrlEntity(TEST_CODE, TEST_URL);
        when(urlRepository.findByCode(TEST_CODE)).thenReturn(Optional.of(entity));
        when(urlRepository.incrementAccessCount(TEST_CODE)).thenReturn(1);

        // When
        String originalUrl = urlService.getOriginalUrlAndIncrementCount(TEST_CODE);

        // Then
        assertEquals(TEST_URL, originalUrl);
        verify(urlRepository, times(1)).findByCode(TEST_CODE);
        verify(urlRepository, times(1)).incrementAccessCount(TEST_CODE);
    }

    @Test
    void getOriginalUrl_shouldThrowExceptionWhenNotFound() {
        // Given
        when(urlRepository.findByCode(TEST_CODE)).thenReturn(Optional.empty());

        // When & Then
        assertThrows(UrlNotFoundException.class, () -> {
            urlService.getOriginalUrlAndIncrementCount(TEST_CODE);
        });

        verify(urlRepository, times(1)).findByCode(TEST_CODE);
        verify(urlRepository, never()).incrementAccessCount(anyString());
    }

    @Test
    void getStats_shouldReturnUrlStatistics() {
        // Given
        UrlEntity entity = new UrlEntity(TEST_CODE, TEST_URL);
        entity.setAccessCount(42L);

        when(urlRepository.findByCode(TEST_CODE)).thenReturn(Optional.of(entity));

        // When
        var stats = urlService.getStats(TEST_CODE);

        // Then
        assertNotNull(stats);
        assertEquals(TEST_CODE, stats.code());
        assertEquals(TEST_URL, stats.originalUrl());
        assertEquals(42L, stats.accessCount());
    }
}
```

### 2. Integration Tests (30% dos testes)

#### Repository Tests com @DataJpaTest
```java
package com.nanolink.repository;

import com.nanolink.entity.UrlEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@ActiveProfiles("test")
class UrlRepositoryTest {

    @Autowired
    private UrlRepository urlRepository;

    @Test
    void save_shouldPersistEntity() {
        // Given
        UrlEntity entity = new UrlEntity("abc123", "https://example.com");

        // When
        UrlEntity saved = urlRepository.save(entity);

        // Then
        assertNotNull(saved.getId());
        assertEquals("abc123", saved.getCode());
        assertNotNull(saved.getCreatedAt());
    }

    @Test
    void existsByCode_shouldReturnTrueWhenExists() {
        // Given
        UrlEntity entity = new UrlEntity("abc123", "https://example.com");
        urlRepository.save(entity);

        // When
        boolean exists = urlRepository.existsByCode("abc123");

        // Then
        assertTrue(exists);
    }

    @Test
    void existsByCode_shouldReturnFalseWhenNotExists() {
        // When
        boolean exists = urlRepository.existsByCode("notfound");

        // Then
        assertFalse(exists);
    }

    @Test
    void findByCode_shouldReturnEntityWhenExists() {
        // Given
        UrlEntity entity = new UrlEntity("abc123", "https://example.com");
        urlRepository.save(entity);

        // When
        var found = urlRepository.findByCode("abc123");

        // Then
        assertTrue(found.isPresent());
        assertEquals("abc123", found.get().getCode());
    }

    @Test
    void incrementAccessCount_shouldUpdateCounter() {
        // Given
        UrlEntity entity = new UrlEntity("abc123", "https://example.com");
        urlRepository.save(entity);
        urlRepository.flush();

        // When
        int updated = urlRepository.incrementAccessCount("abc123");

        // Then
        assertEquals(1, updated);

        UrlEntity reloaded = urlRepository.findByCode("abc123").get();
        assertEquals(1L, reloaded.getAccessCount());
        assertNotNull(reloaded.getLastAccessedAt());
    }

    @Test
    void save_shouldEnforceUniqueCodeConstraint() {
        // Given
        UrlEntity entity1 = new UrlEntity("abc123", "https://example.com");
        UrlEntity entity2 = new UrlEntity("abc123", "https://another.com");

        urlRepository.save(entity1);

        // When & Then
        assertThrows(Exception.class, () -> {
            urlRepository.save(entity2);
            urlRepository.flush(); // Force constraint check
        });
    }
}
```

#### Service Integration Tests com Testcontainers
```java
package com.nanolink.integration;

import com.nanolink.dto.response.ShortenUrlResponse;
import com.nanolink.service.UrlService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
class UrlServiceIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
        .withDatabaseName("nanolink_test")
        .withUsername("test")
        .withPassword("test");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private UrlService urlService;

    @Test
    void fullWorkflow_shouldWorkEndToEnd() {
        // 1. Shorten URL
        ShortenUrlResponse response1 = urlService.shortenUrl("https://example.com/test");

        assertNotNull(response1.code());
        assertTrue(response1.shortUrl().contains(response1.code()));

        // 2. Retrieve original URL
        String originalUrl = urlService.getOriginalUrlAndIncrementCount(response1.code());
        assertEquals("https://example.com/test", originalUrl);

        // 3. Check statistics
        var stats = urlService.getStats(response1.code());
        assertEquals(1L, stats.accessCount());

        // 4. Increment again
        urlService.getOriginalUrlAndIncrementCount(response1.code());
        var updatedStats = urlService.getStats(response1.code());
        assertEquals(2L, updatedStats.accessCount());
    }

    @Test
    void shortenUrl_shouldGenerateUniqueCodesForSameUrl() {
        // Encurtar mesma URL múltiplas vezes deve gerar códigos diferentes
        ShortenUrlResponse response1 = urlService.shortenUrl("https://example.com/duplicate");
        ShortenUrlResponse response2 = urlService.shortenUrl("https://example.com/duplicate");

        assertNotEquals(response1.code(), response2.code());
    }

    @Test
    void stressTest_shouldHandle1000Urls() {
        // Inserir 1000 URLs e verificar que todas são únicas
        Set<String> codes = new HashSet<>();

        for (int i = 0; i < 1000; i++) {
            var response = urlService.shortenUrl("https://example.com/url-" + i);
            codes.add(response.code());
        }

        assertEquals(1000, codes.size()); // Todos únicos
    }
}
```

### 3. API Tests (15% dos testes)

#### Controller Tests com MockMvc
```java
package com.nanolink.controller;

import com.nanolink.dto.response.ShortenUrlResponse;
import com.nanolink.dto.response.UrlStatsResponse;
import com.nanolink.exception.UrlNotFoundException;
import com.nanolink.service.UrlService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UrlController.class)
class UrlControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UrlService urlService;

    @Test
    void shortenUrl_shouldReturn201WithValidRequest() throws Exception {
        // Given
        var response = new ShortenUrlResponse(
            "abc123",
            "https://nano.link/abc123",
            "https://example.com/long-url",
            LocalDateTime.now()
        );

        when(urlService.shortenUrl(anyString())).thenReturn(response);

        // When & Then
        mockMvc.perform(post("/api/shorten")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"originalUrl\": \"https://example.com/long-url\"}"))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", "https://nano.link/abc123"))
            .andExpect(jsonPath("$.code").value("abc123"))
            .andExpect(jsonPath("$.originalUrl").value("https://example.com/long-url"));
    }

    @Test
    void shortenUrl_shouldReturn400WithInvalidUrl() throws Exception {
        mockMvc.perform(post("/api/shorten")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"originalUrl\": \"not-a-url\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void shortenUrl_shouldReturn400WithEmptyUrl() throws Exception {
        mockMvc.perform(post("/api/shorten")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"originalUrl\": \"\"}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void redirect_shouldReturn302WithValidCode() throws Exception {
        // Given
        when(urlService.getOriginalUrlAndIncrementCount("abc123"))
            .thenReturn("https://example.com/original");

        // When & Then
        mockMvc.perform(get("/abc123"))
            .andExpect(status().isFound())
            .andExpect(header().string("Location", "https://example.com/original"));
    }

    @Test
    void redirect_shouldReturn404WithInvalidCode() throws Exception {
        // Given
        when(urlService.getOriginalUrlAndIncrementCount("notfound"))
            .thenThrow(new UrlNotFoundException("Short URL not found: notfound"));

        // When & Then
        mockMvc.perform(get("/notfound"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.message").value("Short URL not found: notfound"));
    }

    @Test
    void getStats_shouldReturn200WithValidCode() throws Exception {
        // Given
        var stats = new UrlStatsResponse(
            "abc123",
            "https://nano.link/abc123",
            "https://example.com/original",
            42L,
            LocalDateTime.now(),
            LocalDateTime.now()
        );

        when(urlService.getStats("abc123")).thenReturn(stats);

        // When & Then
        mockMvc.perform(get("/api/stats/abc123"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("abc123"))
            .andExpect(jsonPath("$.accessCount").value(42));
    }
}
```

### Test Configuration

#### application-test.yml
```yaml
spring:
  datasource:
    url: jdbc:h2:mem:testdb
    driver-class-name: org.h2.Driver
    username: sa
    password:

  jpa:
    hibernate:
      ddl-auto: create-drop
    show-sql: true
    properties:
      hibernate:
        format_sql: true
        dialect: org.hibernate.dialect.H2Dialect

  flyway:
    enabled: false  # Desabilitar para testes com H2

logging:
  level:
    com.nanolink: DEBUG
    org.hibernate.SQL: DEBUG
```

## Code Coverage Configuration

### JaCoCo Maven Plugin
```xml
<plugin>
    <groupId>org.jacoco</groupId>
    <artifactId>jacoco-maven-plugin</artifactId>
    <version>0.8.11</version>
    <executions>
        <execution>
            <goals>
                <goal>prepare-agent</goal>
            </goals>
        </execution>
        <execution>
            <id>report</id>
            <phase>test</phase>
            <goals>
                <goal>report</goal>
            </goals>
        </execution>
        <execution>
            <id>check</id>
            <phase>verify</phase>
            <goals>
                <goal>check</goal>
            </goals>
            <configuration>
                <rules>
                    <rule>
                        <element>PACKAGE</element>
                        <limits>
                            <limit>
                                <counter>LINE</counter>
                                <value>COVEREDRATIO</value>
                                <minimum>0.80</minimum>
                            </limit>
                            <limit>
                                <counter>BRANCH</counter>
                                <value>COVEREDRATIO</value>
                                <minimum>0.75</minimum>
                            </limit>
                        </limits>
                    </rule>
                </rules>
            </configuration>
        </execution>
    </executions>
</plugin>
```

### Coverage Targets

| Camada | Line Coverage | Branch Coverage |
|--------|--------------|----------------|
| Controller | 90% | 85% |
| Service | 85% | 80% |
| Repository | 70% | 60% |
| Entity | 60% | N/A |
| **Global** | **80%** | **75%** |

### Generate Coverage Report
```bash
mvn clean test jacoco:report

# Report location: target/site/jacoco/index.html
```

## CI/CD Integration

### GitHub Actions Workflow
```yaml
name: Tests

on: [push, pull_request]

jobs:
  test:
    runs-on: ubuntu-latest

    steps:
      - uses: actions/checkout@v4

      - name: Set up JDK 21
        uses: actions/setup-java@v4
        with:
          java-version: '21'
          distribution: 'temurin'

      - name: Run tests with coverage
        run: mvn clean verify

      - name: Upload coverage to Codecov
        uses: codecov/codecov-action@v3
        with:
          file: target/site/jacoco/jacoco.xml
          fail_ci_if_error: true
          flags: unittests

      - name: Check coverage threshold
        run: |
          mvn jacoco:check || exit 1
```

## Alternatives Considered

### 1. Testcontainers para Todos os Testes
**Rejeitado porque:**
- Muito lento (> 5 minutos para suite completa)
- Desnecessário para testes unitários
- Consome muitos recursos de CI/CD
- H2 é suficiente para testes simples

### 2. Cobertura 100%
**Rejeitado porque:**
- Diminishing returns após 80%
- Testes de getters/setters não agregam valor
- Perfeccionismo atrasa desenvolvimento
- 80% é padrão da indústria

### 3. E2E Tests com Selenium
**Rejeitado porque:**
- MVP não tem frontend complexo
- Smoke tests manuais são suficientes
- Alto custo de manutenção
- Pode ser adicionado em versão futura

## Future Enhancements

### Phase 2: Performance Tests
```java
@Test
void stressTest_shouldHandle100RequestsPerSecond() {
    // JMeter ou Gatling integration
}
```

### Phase 3: Mutation Testing
```xml
<plugin>
    <groupId>org.pitest</groupId>
    <artifactId>pitest-maven</artifactId>
    <version>1.15.0</version>
</plugin>
```

### Phase 4: Contract Testing
```java
@AutoConfigureMockMvc
@AutoConfigureRestDocs
class ApiContractTest {
    // Spring REST Docs para gerar contratos
}
```

---
> *Generated by Claude Code - @Architect*
