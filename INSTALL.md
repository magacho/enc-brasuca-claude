# 🚀 Instalação Rápida - Claude Code AI DevOps Orchestrator

## Passos de Instalação

### 1. Extrair o ZIP
```bash
# Extraia este ZIP na raiz do seu projeto
unzip claude-code-setup.zip -d /caminho/do/seu/projeto
```

Isso criará a seguinte estrutura:
```
seu-projeto/
├── .claude/
│   ├── agents/          # Agentes especializados
│   │   ├── architect.md
│   │   ├── product.md
│   │   ├── devops.md
│   │   ├── dev.md
│   │   └── qa.md
│   └── skills/          # Comandos slash personalizados
│       ├── task.md
│       └── plan.md
├── docs/
│   └── architecture/    # Diretório para ADRs
├── CLAUDE.md           # Contexto global do projeto
├── README.md           # Documentação completa
└── .gitignore          # Git ignore para Claude Code
```

### 2. Instalar Claude Code CLI (se ainda não tiver)

**macOS, Linux, WSL:**
```bash
curl -fsSL https://claude.ai/install.sh | bash
```

**Windows (PowerShell):**
```powershell
irm https://claude.ai/install.ps1 | iex
```

### 3. Configurar o GitHub CLI

```bash
# Autenticar no GitHub
gh auth login

# Configurar repositório padrão (execute na raiz do projeto)
gh repo set-default
```

### 4. Iniciar Claude Code

```bash
# Navegue até a raiz do seu projeto
cd /caminho/do/seu/projeto

# Inicie o Claude Code
claude
```

### 5. Verificar Agentes

No prompt do Claude Code:
```
/agents
```

Você deve ver os 5 agentes:
- 🟣 architect
- 🔵 product
- 🟠 devops
- 🟢 dev
- 🟡 qa

## ⚡ Comandos Rápidos para Começar

### Criar um épico com user stories
```
/req Implementar sistema de autenticação
```

### Definir arquitetura
```
/arch Sistema de autenticação com JWT
```

### Configurar infraestrutura
```
/defenv Backend API REST com Spring Boot
```

### Criar uma task rápida
```
/task Adicionar validação de email no formulário
```

### Planejar uma feature completa
```
/plan Adicionar autenticação de dois fatores
```

### Implementar uma issue
```
/code 123
```

### Executar testes
```
/test
```

### Gerar pipeline CI/CD
```
/pipeline full
```

## 📝 Personalização

### Editar Contexto Global
Edite o arquivo `CLAUDE.md` na raiz para adicionar informações específicas do seu projeto:
- Stack tecnológico
- Padrões de código
- Convenções do time
- Regras de negócio

### Adicionar Agentes Customizados
Crie novos arquivos em `.claude/agents/`:
```markdown
---
name: security
description: Security auditing and vulnerability scanning
tools:
  - Read
  - Grep
  - Bash
model: sonnet
background_color: "#F44336"
---

You are a security specialist...
```

### Adicionar Skills Customizadas
Crie novos comandos em `.claude/skills/`:
```markdown
---
name: deploy
description: Deploy application to production
---

Deploy workflow steps...
```

## 🆘 Troubleshooting

### Agentes não aparecem
```bash
# Reinicie a sessão do Claude Code
# ou force reload
/agents
```

### Permissões negadas
```bash
# Verifique permissões dos arquivos
chmod +r .claude/agents/*
chmod +r .claude/skills/*
```

### GitHub CLI não funciona
```bash
# Re-autenticar
gh auth login

# Verificar status
gh auth status
```

## 📚 Documentação Completa

Para documentação detalhada, consulte o arquivo `README.md` incluído neste pacote.

## ✅ Próximos Passos

1. ✅ Extrair ZIP na raiz do projeto
2. ✅ Instalar Claude Code CLI
3. ✅ Configurar GitHub CLI
4. ✅ Executar `claude` no projeto
5. ✅ Testar com `/agents`
6. 🚀 Começar a usar!

---

> *Sistema convertido de GEMINI.md para Claude Code*
> *Mantendo toda funcionalidade e semântica original*
