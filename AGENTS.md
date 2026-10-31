# Instruções para agentes

Este repositório é um laboratório de aprendizado e experimentação com Spring. Priorize exemplos pequenos, executáveis e fáceis de entender, mesmo quando uma solução de produção exigiria mais componentes. Responda em português do Brasil, salvo solicitação diferente.

## Como trabalhar

- Leia o README e os arquivos de build do laboratório afetado antes de alterar código. Cada pasta na raiz pode ser um projeto independente; não imponha um build único.
- Para novos laboratórios, prefira Java, Gradle Kotlin DSL, Spring Boot estável e versões compatíveis, verificadas na documentação oficial. A escolha de versões pode variar quando o objetivo do experimento justificar; registre-a no README. O laboratório existente usa Java 25 e Gradle Kotlin.
- Implemente apenas a complexidade necessária para ensinar o conceito. Explique decisões relevantes, limitações e o que seria diferente em produção.
- Mantenha instruções reproduzíveis: pré-requisitos, configuração, execução, exemplos de uso, resultado esperado, testes e limpeza de recursos. Use variáveis de ambiente para dados específicos e nunca registre credenciais.
- Prefira execução local com emuladores ou contêineres quando apropriado. Para serviços reais de nuvem, documente autenticação, permissões, custos e limpeza; não crie recursos reais sem solicitação.
- Valide com testes proporcionais à alteração e o build do laboratório afetado. Declare o que foi executado e o que não pôde ser validado. Não alegue que uma integração funciona sem testá-la de ponta a ponta.
- Preserve alterações existentes e não altere outros laboratórios sem necessidade. Siga as instruções específicas de cada pasta e as solicitações explícitas do usuário.

## Laboratório existente

`spring-gcp-pubsub/` contém publisher HTTP e subscriber Pub/Sub, Gradle Kotlin, Java 25, Spring Boot 4.1.2 e Spring Cloud GCP 8.3.1. O README é a referência para rodar localmente e na GCP. No desenvolvimento, `DOCKER_COMPOSE_ENABLED=true` habilita a integração Docker Compose do Spring; ela usa `start-only`, pois o emulador é compartilhado. Crie tópico e assinatura antes de iniciar o subscriber. Pub/Sub pode entregar mensagens mais de uma vez; não prometa entrega exatamente uma vez ou deduplicação.

## Recursos para agentes

Consulte `docs/ia/README.md` para skills, agentes especializados, prompts e compatibilidade. As skills canônicas estão em `.agents/skills/`.
