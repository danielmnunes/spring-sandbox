# Agentes de IA no Spring Sandbox

Este conjunto ajuda agentes de código a criar, explicar e revisar laboratórios Spring. As instruções compartilhadas estão em [`AGENTS.md`](../../AGENTS.md); solicitações explícitas do usuário e regras do ambiente continuam prevalecendo. Abra o repositório na ferramenta e permita a leitura dos arquivos do projeto conforme o mecanismo de confiança dela.

## Compatibilidade

| Ferramenta | Instruções e skills | Agentes especializados |
| --- | --- | --- |
| Codex | `AGENTS.md` e `.agents/skills/*/SKILL.md` | Papéis declarados em `.codex/config.toml` apontam para os perfis em `.claude/agents/`; a disponibilidade depende da versão e do ambiente. |
| Claude Code | `CLAUDE.md` importa `AGENTS.md`; `.claude/skills/` encaminha para as skills compartilhadas. | Descobre `.claude/agents/`. Peça, por exemplo, para usar `spring-reviewer`. |
| Grok Build CLI | `AGENTS.md` e `.agents/skills/`; também há compatibilidade com `.claude/` quando habilitada. | Pode descobrir `.claude/agents/` por compatibilidade com Claude. Consulte `grok inspect` para confirmar os recursos carregados. |
| Interfaces de chat | A descoberta de arquivos depende da integração e das permissões. Compartilhe os arquivos relevantes ou peça ao assistente que os leia. | Copie as instruções do perfil desejado para a conversa quando não houver suporte nativo. |

O suporte descrito para Grok se refere ao **Grok Build CLI**, não a todas as interfaces ou ferramentas de terceiros chamadas Grok. Recursos podem variar conforme versão, configuração e confiança no diretório. As entradas em `.claude/skills/` são adaptadores curtos; edite os fluxos canônicos em `.agents/skills/`. Grok pode encontrar tanto os adaptadores Claude quanto as skills canônicas; use `grok inspect` para conferir a descoberta e ajuste sua configuração pessoal caso haja duplicatas.

## Skills

- [`novo-laboratorio-spring`](../../.agents/skills/novo-laboratorio-spring/SKILL.md): cria um laboratório independente e didático.
- [`revisar-laboratorio`](../../.agents/skills/revisar-laboratorio/SKILL.md): revisa implementação, execução e documentação.
- [`integracao-mensageria`](../../.agents/skills/integracao-mensageria/SKILL.md): trata publicação, consumo, confirmação e possíveis duplicações.

Exemplo: peça “Use a skill `novo-laboratorio-spring` para criar um exemplo de Spring Cache”. A seleção automática depende do cliente; também é possível mencionar o caminho do arquivo.

## Agentes

- [`spring-mentor`](../../.claude/agents/spring-mentor.md): criação e explicação de exemplos.
- [`spring-reviewer`](../../.claude/agents/spring-reviewer.md): revisão de código e documentação.
- [`mensageria-reviewer`](../../.claude/agents/mensageria-reviewer.md): revisão de integrações de mensageria.

No Codex, os papéis correspondentes são `spring_mentor`, `spring_reviewer` e `mensageria_reviewer`. A delegação depende dos recursos e permissões do cliente. Os perfis de revisão orientam uma análise sem edição; permissões reais continuam sendo controladas pela ferramenta.

## Prompts reutilizáveis

Copie e preencha os campos entre colchetes:

- [Criar laboratório](prompts/novo-laboratorio.md)
- [Explicar laboratório](prompts/explicar-laboratorio.md)
- [Revisar laboratório](prompts/revisar-laboratorio.md)
- [Explorar Pub/Sub](prompts/explorar-pubsub.md)

## Referências

- [Instruções e skills do Codex](https://developers.openai.com/codex/skills)
- [Skills do Claude Code](https://code.claude.com/docs/en/skills) e [subagentes](https://code.claude.com/docs/en/sub-agents)
- [Regras e compatibilidade do Grok Build](https://github.com/xai-org/grok-build/blob/main/crates/codegen/xai-grok-shell/README.md)
