# Spring Boot + Google Cloud Pub/Sub

Exemplo com duas aplicações Java 25: `publisher` recebe uma mensagem HTTP e publica no Pub/Sub; `subscriber` consome a mensagem, registra seu conteúdo no log e confirma o recebimento. Ambas usam Spring Boot 4.1.2, Spring Cloud GCP 8.3.1 e Gradle com Kotlin DSL.

## Pré-requisitos

- JDK 25. O Gradle Wrapper baixa a versão necessária do Gradle.
- Para o ambiente local, Docker com Compose e `curl`.
- Para a GCP, Google Cloud CLI (`gcloud`), projeto com faturamento e API Pub/Sub habilitada.

## Executar com o emulador

Na pasta `spring-gcp-pubsub`:

```bash
docker compose up -d
export GCP_PROJECT_ID=pubsub-local
export PUBSUB_EMULATOR_HOST=localhost:8085
./scripts/create-resources.sh
```

Aguarde o emulador iniciar antes de executar o script. Em dois terminais, com as mesmas variáveis de ambiente:

```bash
./gradlew :subscriber:bootRun
```

```bash
./gradlew :publisher:bootRun
```

Em outro terminal, envie uma mensagem de texto:

```bash
curl -i -X POST http://localhost:8080/messages \
  -H 'Content-Type: text/plain' \
  --data 'Olá, Pub/Sub!'
```

A API retorna `202 Accepted` e o ID da mensagem após a publicação. Confira o texto no log do subscriber. Para encerrar, interrompa as aplicações e execute `docker compose down`.

## Executar na GCP

Habilite a API Pub/Sub e configure as credenciais padrão da aplicação:

```bash
gcloud auth application-default login
export GCP_PROJECT_ID=SEU_PROJECT_ID
unset PUBSUB_EMULATOR_HOST
./scripts/create-resources.sh
```

A identidade usada precisa de permissões para criar tópico e assinatura, publicar mensagens e consumir mensagens. Inicie as duas aplicações e envie uma mensagem como no exemplo local. Em ambientes gerenciados da GCP, use uma conta de serviço com as permissões necessárias em vez de credenciais de usuário. A utilização de recursos reais pode gerar custos.

O script cria um tópico e uma assinatura novos; caso já existam, use-os diretamente ou escolha outros nomes. Os nomes são configuráveis pelas variáveis `PUBSUB_TOPIC` (padrão `demo-topic`) e `PUBSUB_SUBSCRIPTION` (padrão `demo-subscription`). Configure os mesmos valores ao criar os recursos e iniciar as aplicações. Na GCP, remova os recursos manualmente quando não forem mais necessários.

## Compilar

```bash
./gradlew clean build
```

O Pub/Sub oferece entrega pelo menos uma vez: uma mensagem pode ser recebida novamente. Este exemplo registra mensagens e não implementa deduplicação ou dead-letter.
