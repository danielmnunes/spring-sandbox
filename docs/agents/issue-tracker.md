# Rastreador de issues: GitHub

As issues e especificações deste repositório ficam no GitHub Issues de
`danielmnunes/spring-sandbox`. Use a CLI `gh` neste repositório.

## Operações

- Criar: `gh issue create --title "..." --body "..."`
- Ler: `gh issue view <número> --json number,title,body,labels,comments`
- Listar: `gh issue list --state open`, com filtros `--label` ou `--state` quando necessários.
- Comentar: `gh issue comment <número> --body "..."`
- Alterar rótulos: `gh issue edit <número> --add-label "..."` ou `--remove-label "..."`
- Encerrar: registre a explicação em um comentário e execute `gh issue close <número>`.

Para textos com várias linhas, use um arquivo e a opção `--body-file`.

Use sub-issues e dependências nativas do GitHub quando disponíveis. Caso não
estejam disponíveis, registre `Part of #<número>` ou
`Blocked by: #<número>, #<número>` no início da descrição. Uma issue está
desbloqueada quando todos os seus bloqueadores estão fechados.

Antes de criar uma issue, confirme o destino com
`gh repo view --json nameWithOwner`.

## Pull requests como solicitações de triagem

**PRs as a request surface: no.**

## Instruções das skills

- “Publish to the issue tracker”: crie uma issue no GitHub.
- “Fetch the relevant ticket”: leia a issue correspondente.
