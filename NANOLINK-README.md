# NanoLink MVP - URL Shortener Service

[![CI - Build and Test](https://github.com/magacho/enc-brasuca-claude/actions/workflows/ci.yml/badge.svg)](https://github.com/magacho/enc-brasuca-claude/actions/workflows/ci.yml)
[![Docker Build and Push](https://github.com/magacho/enc-brasuca-claude/actions/workflows/docker.yml/badge.svg)](https://github.com/magacho/enc-brasuca-claude/actions/workflows/docker.yml)
[![codecov](https://codecov.io/gh/magacho/enc-brasuca-claude/branch/main/graph/badge.svg)](https://codecov.io/gh/magacho/enc-brasuca-claude)

NanoLink é um serviço moderno de encurtamento de URLs construído com Java 21 e Spring Boot 3, focado em simplicidade, performance e confiabilidade.

## Características

- **Encurtamento Rápido**: Gera códigos únicos de 6 caracteres em Base62
- **Redirecionamento Eficiente**: Latência < 100ms para redirecionamentos
- **Estatísticas de Acesso**: Rastreamento automático de cliques
- **Alta Disponibilidade**: Retry automático em caso de colisões
- **API RESTful**: Endpoints bem documentados com OpenAPI/Swagger
- **Containerizado**: Docker pronto para produção
- **CI/CD Automatizado**: GitHub Actions com testes e deploy

## Stack Tecnológico

- **Linguagem**: Java 21 (Amazon Corretto)
- **Framework**: Spring Boot 3.2.1
- **Banco de Dados**: PostgreSQL 16
- **Migrations**: Flyway
- **Build**: Maven 3.9
- **Containerização**: Docker + Docker Compose
- **CI/CD**: GitHub Actions

## Início Rápido

### Pré-requisitos

- Docker e Docker Compose instalados
- Java 21 (para desenvolvimento local)
- Maven 3.9+ (para desenvolvimento local)

### Executar com Docker Compose

```bash
# Clone o repositório
git clone https://github.com/magacho/enc-brasuca-claude.git
cd enc-brasuca-claude

# Copie o arquivo de configuração
cp .env.example .env

# Edite .env com suas configurações (opcional)
nano .env

# Inicie os serviços
docker-compose up -d

# Aguarde os health checks
docker-compose ps

# Acesse a aplicação
curl http://localhost:8080/actuator/health
```

A aplicação estará disponível em `http://localhost:8080`

### Desenvolvimento Local

```bash
# Instalar dependências
mvn clean install

# Iniciar PostgreSQL via Docker
docker run --name nanolink-postgres \
  -e POSTGRES_DB=nanolink \
  -e POSTGRES_USER=nanolink \
  -e POSTGRES_PASSWORD=changeme \
  -p 5432:5432 \
  -d postgres:16-alpine

# Configurar variáveis de ambiente
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/nanolink
export SPRING_DATASOURCE_USERNAME=nanolink
export SPRING_DATASOURCE_PASSWORD=changeme

# Executar aplicação
mvn spring-boot:run

# OU executar JAR
mvn clean package
java -jar target/nanolink-mvp-*.jar
```

## Uso da API

### Encurtar URL

```bash
curl -X POST http://localhost:8080/api/shorten \
  -H "Content-Type: application/json" \
  -d '{"originalUrl": "https://example.com/very-long-url"}'

# Resposta:
# {
#   "code": "abc123",
#   "shortUrl": "http://localhost:8080/abc123",
#   "originalUrl": "https://example.com/very-long-url",
#   "createdAt": "2026-01-15T10:30:00Z"
# }
```

### Acessar URL Curta (Redirecionamento)

```bash
curl -L http://localhost:8080/abc123
# Redireciona para: https://example.com/very-long-url
```

### Visualizar Estatísticas

```bash
curl http://localhost:8080/api/stats/abc123

# Resposta:
# {
#   "code": "abc123",
#   "shortUrl": "http://localhost:8080/abc123",
#   "originalUrl": "https://example.com/very-long-url",
#   "accessCount": 42,
#   "createdAt": "2026-01-15T10:30:00Z",
#   "lastAccessedAt": "2026-01-15T18:45:00Z"
# }
```

### Documentação Interativa

Acesse o Swagger UI em: `http://localhost:8080/swagger-ui.html`

## Arquitetura

```
┌─────────────┐      ┌──────────────┐      ┌────────────┐
│   Client    │─────▶│  Spring Boot │─────▶│ PostgreSQL │
│  (Browser)  │◀─────│   REST API   │◀─────│     16     │
└─────────────┘      └──────────────┘      └────────────┘
                            │
                            ▼
                     ┌──────────────┐
                     │    Flyway    │
                     │  Migrations  │
                     └──────────────┘
```

### Camadas da Aplicação

- **Controller**: Endpoints REST (validação de input)
- **Service**: Lógica de negócio (geração de códigos, retry)
- **Repository**: Acesso ao banco de dados (JPA)
- **Entity**: Modelo de domínio (mapeamento ORM)

## Estrutura do Projeto

```
.
├── src/
│   ├── main/
│   │   ├── java/com/nanolink/
│   │   │   ├── controller/       # REST controllers
│   │   │   ├── service/          # Business logic
│   │   │   ├── repository/       # Data access
│   │   │   ├── entity/           # JPA entities
│   │   │   ├── dto/              # Data transfer objects
│   │   │   └── exception/        # Custom exceptions
│   │   └── resources/
│   │       ├── db/migration/     # Flyway migrations
│   │       └── application.yml   # Configuration
│   └── test/                     # Tests
├── docs/
│   ├── architecture/             # ADRs and diagrams
│   ├── product/                  # Product requirements
│   └── infrastructure/           # Infrastructure docs
├── .github/
│   └── workflows/                # CI/CD pipelines
├── Dockerfile                    # Multi-stage Docker build
├── docker-compose.yml            # Local environment
└── pom.xml                       # Maven configuration
```

## Testes

```bash
# Executar todos os testes
mvn test

# Executar testes com cobertura
mvn clean verify

# Visualizar relatório de cobertura
open target/site/jacoco/index.html

# Executar apenas testes unitários
mvn test -Dgroups=unit

# Executar apenas testes de integração
mvn test -Dgroups=integration
```

Cobertura mínima exigida: **80%**

## Configuração

### Variáveis de Ambiente

| Variável | Descrição | Padrão |
|----------|-----------|--------|
| `APP_PORT` | Porta da aplicação | `8080` |
| `SPRING_PROFILE` | Perfil Spring Boot | `dev` |
| `DB_NAME` | Nome do banco de dados | `nanolink` |
| `DB_USER` | Usuário do banco | `nanolink` |
| `DB_PASSWORD` | Senha do banco | `changeme` |
| `BASE_URL` | URL base para links curtos | `http://localhost:8080` |
| `CODE_LENGTH` | Tamanho dos códigos | `6` |
| `CODE_MAX_RETRIES` | Tentativas máximas de geração | `3` |

### Perfis Spring Boot

- **dev**: Desenvolvimento local (logs verbosos, SQL visível)
- **test**: Testes automatizados (banco em memória)
- **prod**: Produção (otimizado para performance)

## Database Migrations

O projeto usa Flyway para versionamento do schema:

```
src/main/resources/db/migration/
├── V1__create_urls_table.sql          # Schema inicial
├── V2__add_indexes.sql                # Índices de performance
└── V3__add_updated_at_trigger.sql     # Trigger de auditoria
```

Migrations são aplicadas automaticamente no startup.

### Comandos Flyway

```bash
# Visualizar status das migrations
mvn flyway:info

# Aplicar migrations manualmente
mvn flyway:migrate

# Validar migrations
mvn flyway:validate

# Limpar banco (APENAS DEV!)
mvn flyway:clean
```

## CI/CD

O projeto possui pipelines automatizados via GitHub Actions:

### Pipeline de CI (`.github/workflows/ci.yml`)

- Executa em push e pull requests
- Testa com Java 21
- Gera relatório de cobertura JaCoCo
- Valida threshold de 80% de cobertura
- Comenta cobertura em PRs

### Pipeline de Docker (`.github/workflows/docker.yml`)

- Executa em push para `main`
- Constrói imagem Docker multi-stage
- Faz push para GitHub Container Registry
- Executa scan de vulnerabilidades (Trivy)
- Gera tags: `latest`, `SHA`, `version`

### Imagem Docker

```bash
# Puxar última versão
docker pull ghcr.io/magacho/enc-brasuca-claude:latest

# Executar container
docker run -d \
  -p 8080:8080 \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://host.docker.internal:5432/nanolink \
  -e SPRING_DATASOURCE_USERNAME=nanolink \
  -e SPRING_DATASOURCE_PASSWORD=changeme \
  ghcr.io/magacho/enc-brasuca-claude:latest
```

## Monitoramento

### Health Check

```bash
curl http://localhost:8080/actuator/health

# Resposta:
# {
#   "status": "UP",
#   "components": {
#     "db": {"status": "UP"},
#     "diskSpace": {"status": "UP"},
#     "ping": {"status": "UP"}
#   }
# }
```

### Métricas

```bash
# Métricas Prometheus
curl http://localhost:8080/actuator/prometheus

# Métricas customizadas
curl http://localhost:8080/actuator/metrics/nanolink.code.generation.collisions
```

## Performance

### Benchmarks

- **POST /api/shorten**: P95 < 200ms
- **GET /{code}**: P95 < 100ms
- **GET /api/stats/{code}**: P95 < 150ms

### Otimizações

- Índices otimizados no PostgreSQL
- Connection pooling com HikariCP
- Cache HTTP (futuro)
- Read replicas (futuro)

## Segurança

- Container executa como usuário não-root
- Validação de input em todos os endpoints
- Prepared statements (prevenção SQL injection)
- HTTPS recomendado em produção
- Scan de vulnerabilidades via Trivy

## Contribuindo

Veja [CONTRIBUTING.md](CONTRIBUTING.md) para guidelines de desenvolvimento.

## Roadmap

### Versão 1.1 - Analytics (Q2 2026)
- Dashboard de estatísticas
- Exportação de dados em CSV
- Tracking detalhado de acessos

### Versão 1.2 - Autenticação (Q3 2026)
- Sistema de usuários com JWT
- Gerenciamento de URLs por usuário
- API keys para integrações

### Versão 1.3 - Features Premium (Q4 2026)
- Custom short codes
- QR code generation
- Link expiration
- Rate limiting

### Versão 2.0 - Escalabilidade (2027)
- Redis cache layer
- Read replicas do PostgreSQL
- Kubernetes deployment
- Multi-region support

## Documentação Adicional

- [Arquitetura](docs/architecture/README.md)
- [Requisitos de Produto](docs/product/PRODUCT-REQUIREMENTS.md)
- [ADRs (Architecture Decision Records)](docs/architecture/)
- [Infraestrutura](docs/infrastructure/README.md)

## Licença

Este projeto foi desenvolvido como MVP educacional.

## Contato

- **Product Manager**: @Product
- **Tech Lead**: @Architect
- **Backend Developer**: @Dev
- **DevOps Engineer**: @DevOps
- **QA Engineer**: @QA

---

> Generated by Claude Code - @DevOps
