# Spring + EventStoreDB (KurrentDB)

Laboratório de **Event Sourcing**: a API registra eventos de pedidos e reconstrói o estado lendo o histórico de cada pedido. EventStoreDB foi renomeado para KurrentDB. Este exemplo usa KurrentDB 26.2.3, cliente Java oficial 1.2.1, Spring Boot 4.1.2, Java 25 e Gradle Kotlin DSL.

```text
HTTP -> API Spring -> eventos no stream order-<id> -> reconstrução do pedido
```

## Conceitos

- `order-created` registra a descrição e o estado inicial `CREATED`.
- `order-status-changed` registra uma transição. Os estados permitidos são `CREATED -> CONFIRMED -> SHIPPED` ou `CREATED/CONFIRMED -> CANCELLED`. `SHIPPED` e `CANCELLED` são finais.
- Um stream por pedido mantém a ordem de seus eventos; o endpoint de pedido reconstrói o estado a partir deles. O histórico expõe ID, tipo, revisão e dados de cada evento.
- A revisão do stream implementa concorrência otimista: se duas requisições alterarem o mesmo pedido a partir da mesma revisão, a escrita concorrente é rejeitada com HTTP 409. Transições inválidas também retornam 409.

## Pré-requisitos

JDK 25, Docker com Compose e `curl`. O wrapper baixa o Gradle. A imagem `kurrentplatform/kurrentdb:26.2.3` tem suporte principal a x86-64; para outras arquiteturas consulte as tags oficiais disponíveis.

## Iniciar localmente

O código da aplicação fica no subprojeto `app/`; o build e o catálogo de versões permanecem independentes neste laboratório.

Na pasta `spring-eventstoredb`, execute:

```bash
./gradlew :app:bootRun
```

A integração Docker Compose do Spring Boot inicia o banco e aguarda a disponibilidade da porta. O contêiner permanece ligado quando a aplicação termina (`start-only`), e os dados ficam no volume `eventstore-data`. A porta 2113 é publicada somente em `127.0.0.1`. A API usa a porta 8080; altere-a com `SERVER_PORT` se necessário.

O servidor local está em modo `--insecure` e a conexão `kurrentdb://localhost:2113?tls=false` não usa TLS nem autenticação. **Somente para desenvolvimento local.** A URL pode ser alterada com `EVENTSTORE_CONNECTION_STRING`. Para usar um servidor já disponível, desative o Compose com `DOCKER_COMPOSE_ENABLED=false`; ao usar um servidor real, configure autenticação e TLS segundo a documentação do fornecedor.

## Experimente

Crie um pedido:

```bash
curl -sS -X POST http://localhost:8080/orders \
  -H 'Content-Type: application/json' \
  -d '{"description":"Livro de Spring"}'
```

A resposta HTTP 201 contém `id`, `description`, `status` igual a `CREATED` e `revision` igual a 0. Copie o ID retornado para a variável abaixo:

```bash
export ORDER_ID='COLE_O_ID_AQUI'
curl -sS -X POST "http://localhost:8080/orders/$ORDER_ID/status" \
  -H 'Content-Type: application/json' -d '{"status":"CONFIRMED"}'
curl -sS -X POST "http://localhost:8080/orders/$ORDER_ID/status" \
  -H 'Content-Type: application/json' -d '{"status":"SHIPPED"}'
curl -sS "http://localhost:8080/orders/$ORDER_ID"
curl -sS "http://localhost:8080/orders/$ORDER_ID/events"
```

O pedido final estará `SHIPPED`, na revisão 2, e o histórico terá três eventos. Para observar uma regra inválida, tente cancelar após o envio com `curl -i` e `{"status":"CANCELLED"}`: a API responde 409. IDs inexistentes retornam 404; JSON inválido ou descrição vazia retornam 400.

## Verificar e limpar

```bash
./gradlew clean build
```

Os testes unitários verificam reconstrução e transições. Para testar a integração, inicie o banco e execute a sequência HTTP acima. Para parar o banco sem apagar os dados, use `docker compose down`; `docker compose down -v` remove o volume **e todo o histórico local do laboratório**.

Este exemplo lê todo o stream a cada consulta e não implementa paginação, snapshots, projeções, autenticação da API ou tratamento completo de indisponibilidade. Em produção, avalie essas necessidades, política de evolução de eventos e segurança. O banco de desenvolvimento não configura um cluster.

Referências: [cliente Java oficial](https://docs.kurrent.io/clients/java/), [instalação](https://docs.kurrent.io/server/v26.2/quick-start/installation) e [concorrência na gravação](https://docs.kurrent.io/clients/java/v1.2/appending-events).
