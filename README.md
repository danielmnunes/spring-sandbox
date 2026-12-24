# Spring Sandbox

Um espaço para aprender e testar recursos do ecossistema Spring por meio de exemplos independentes e executáveis.

## Laboratórios

- [Spring + dados financeiros](spring-dados-financeiros/README.md): transações e saldo com Spring, KurrentDB e projeção em PostgreSQL.
- [Spring + EventStoreDB](spring-eventstoredb/README.md): event sourcing de pedidos com Spring e KurrentDB.
- [Spring + Google Cloud Pub/Sub](spring-gcp-pubsub/README.md): duas aplicações que publicam e consomem mensagens, com emulador local e suporte à GCP.
- [Pagamentos fictícios com idempotência](spring-idempotent-payments/README.md): API HTTP com PostgreSQL, repetição segura e concorrência.
- [Resiliência em chamadas HTTP](spring-http-resilience/README.md): timeout, tentativas, backoff e circuit breaker.
- [Observabilidade entre serviços](spring-observabilidade/README.md): traces distribuídos, métricas e logs correlacionados com Jaeger.
- [Autorização OAuth2 e JWT](spring-oauth2-jwt/README.md): API de pedidos protegida, com Keycloak local e escopos separados.
- [Migrations: Flyway × Liquibase](poc-migration/README.md): duas apps espelhadas para comparar SQL versionado e changesets YAML, com Spotless e JaCoCo 100%.

Cada laboratório tem seus próprios pré-requisitos, comandos, versões e instruções no respectivo README. A [CI](.github/workflows/ci.yml) executa `./gradlew check` em cada projeto da matriz com Java 25.

## Usar agentes de IA

O repositório inclui instruções, skills, agentes especializados e prompts reutilizáveis para apoiar estudos e desenvolvimento. Comece pelo [guia de agentes](docs/ia/README.md), consulte a [skill Herdr](.agents/skills/herdr/SKILL.md) para orquestrar sessões e worktrees, e veja as instruções gerais em [AGENTS.md](AGENTS.md).

## Licença

O código e a documentação originais deste repositório estão sob [MIT](LICENSE). As skills de terceiros em `.agents/skills/` mantêm suas fontes e atribuições em `skills-lock.json` e nos arquivos `CREDITS.md` de cada skill.
