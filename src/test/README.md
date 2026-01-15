# NanoLink MVP - Test Suite

This directory contains the complete test suite for the NanoLink MVP, following the testing strategy defined in ADR-006.

## Test Structure

```
src/test/java/com/nanolink/
├── BaseTest.java                          # Base class for all tests
├── NanoLinkApplicationTests.java          # Application context test
├── unit/                                  # Unit tests (50% of pyramid)
│   ├── CodeGeneratorTest.java            # Base62 code generation tests
│   ├── UrlEntityTest.java                # Entity behavior tests
│   └── UrlServiceTest.java               # Service logic with mocks
├── integration/                           # Integration tests (30% of pyramid)
│   └── UrlRepositoryIntegrationTest.java # Database integration tests
├── api/                                   # API tests (15% of pyramid)
│   └── UrlControllerTest.java            # REST endpoint tests
└── fixtures/                              # Test data builders
    ├── UrlEntityTestBuilder.java         # Entity builder
    └── TestDataFactory.java              # Test data factory
```

## Running Tests

### Run all tests
```bash
mvn test
```

### Run specific test class
```bash
mvn test -Dtest=UrlServiceTest
```

### Run tests with coverage report
```bash
mvn clean test jacoco:report
```

### Check coverage thresholds
```bash
mvn clean verify
```

### View coverage report
```bash
# After running tests, open:
target/site/jacoco/index.html
```

## Test Pyramid Distribution

| Test Type      | Percentage | Description                                    |
|----------------|-----------|------------------------------------------------|
| Unit Tests     | 50%       | Fast, isolated tests with mocked dependencies  |
| Integration    | 30%       | Database and component interaction tests       |
| API Tests      | 15%       | REST endpoint tests with MockMvc               |
| E2E Tests      | 5%        | Manual smoke tests (not automated in MVP)      |

## Coverage Requirements

- **Line Coverage**: Minimum 80%
- **Branch Coverage**: Minimum 75%
- **Method Coverage**: Minimum 85%

Coverage is enforced by JaCoCo during the `verify` phase.

## Test Naming Convention

Tests follow the pattern: `should[ExpectedBehavior]When[StateUnderTest]`

Examples:
- `shouldGenerateCodeAndSaveOnFirstAttempt()`
- `shouldReturn404WithInvalidCode()`
- `shouldIncrementAccessCountAtomically()`

## Test Categories

### Unit Tests

**Purpose**: Test individual components in isolation

**Characteristics**:
- Fast execution (< 100ms per test)
- No external dependencies
- Use Mockito for mocking

**Location**: `src/test/java/com/nanolink/unit/`

### Integration Tests

**Purpose**: Test component interactions with real dependencies

**Characteristics**:
- Medium speed (< 1s per test)
- Use H2 in-memory database
- Test actual database queries

**Annotations**: `@DataJpaTest`, `@ActiveProfiles("test")`

**Location**: `src/test/java/com/nanolink/integration/`

### API Tests

**Purpose**: Test REST endpoints and HTTP contracts

**Characteristics**:
- Test full request/response cycle
- Use MockMvc for HTTP simulation
- Mock service layer

**Annotations**: `@WebMvcTest`, `@MockBean`

**Location**: `src/test/java/com/nanolink/api/`

## Test Configuration

Tests use a separate configuration profile defined in:
- `src/test/resources/application-test.yml`

Key configurations:
- H2 in-memory database (PostgreSQL compatibility mode)
- Flyway disabled for unit tests
- Debug logging for NanoLink packages
- Actuator endpoints disabled

## Test Fixtures and Builders

### UrlEntityTestBuilder

Fluent builder for creating `UrlEntity` test instances:

```java
UrlEntity entity = new UrlEntityTestBuilder()
    .withCode("abc123")
    .withOriginalUrl("https://example.com")
    .withAccessCount(42L)
    .build();
```

### TestDataFactory

Static factory for common test data:

```java
String url = TestDataFactory.VALID_URL_1;
String code = TestDataFactory.VALID_CODE_1;
String longUrl = TestDataFactory.generateLongUrl(2048);
```

## Best Practices

1. **Arrange-Act-Assert**: Structure tests with clear Given-When-Then sections
2. **One assertion per test**: Focus on a single behavior per test
3. **Descriptive names**: Use `@DisplayName` for readable test descriptions
4. **Isolate tests**: Each test should be independent and not rely on others
5. **Mock external dependencies**: Use Mockito to isolate the system under test
6. **Test edge cases**: Include boundary conditions and error scenarios

## CI/CD Integration

Tests are automatically executed in the CI/CD pipeline:
- On every commit to main
- On every pull request
- Coverage report is uploaded to Codecov
- Build fails if coverage thresholds are not met

## Writing New Tests

When adding new tests:

1. Determine the appropriate test type (unit/integration/api)
2. Place the test in the correct package
3. Extend `BaseTest` if needed
4. Use test builders and factories for consistent test data
5. Follow naming conventions
6. Add `@DisplayName` for clarity
7. Ensure tests are independent and can run in any order

## Troubleshooting

### Tests fail with "No tests found"
- Ensure test classes end with `Test` or `Tests`
- Check that tests are in `src/test/java` directory
- Verify test methods have `@Test` annotation

### Coverage threshold not met
- Run `mvn jacoco:report` to see detailed coverage
- Open `target/site/jacoco/index.html` to identify uncovered code
- Add tests for uncovered branches and lines

### H2 database errors
- Check that `application-test.yml` is correctly configured
- Verify H2 dependency is in scope `test`
- Ensure Flyway is disabled in test profile

## References

- [ADR-006: Testing Strategy](/docs/architecture/ADR-006-testing-strategy.md)
- [Product Requirements](/docs/product/PRODUCT-REQUIREMENTS.md)
- [JUnit 5 Documentation](https://junit.org/junit5/docs/current/user-guide/)
- [Mockito Documentation](https://javadoc.io/doc/org.mockito/mockito-core/latest/org/mockito/Mockito.html)
- [Spring Boot Testing](https://docs.spring.io/spring-boot/docs/current/reference/html/features.html#features.testing)

---

> Generated by Claude Code - @QA
