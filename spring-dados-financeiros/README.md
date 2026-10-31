# Spring + dados financeiros

Laboratório de transações e saldo usando Spring Boot e KurrentDB (antigo EventStoreDB). Cada conta possui um stream de eventos: `account-opened` registra a abertura e `entry-recorded` registra cada lançamento. A API reconstrói o saldo somando créditos e subtraindo débitos. Valores em reais (BRL) usam `BigDecimal` e são gravados com duas casas decimais, evitando o uso de ponto flutuante para dinheiro.

```text
HTTP -> API Spring -> eventos no KurrentDB -> reconstrução do saldo
```

Este é um exemplo didático: permite saldo negativo e não executa transferências, conciliação, autenticação, controle de duplicidade ou integração bancária. Os dados são fictícios.

## Pré-requisitos e versões

JDK 25, Docker com Compose e `curl`. O Gradle Wrapper baixa o Gradle. O projeto usa Spring Boot 4.1.2, Gradle Kotlin DSL, KurrentDB 26.2.3 e cliente Java oficial 1.2.1. A imagem usada tem suporte principal a x86-64; consulte as tags do fornecedor para outras arquiteturas.

## Iniciar

Na pasta `spring-dados-financeiros`:

```bash
./gradlew bootRun
```

O Spring Boot Docker Compose inicia o KurrentDB. O banco permanece ligado quando a aplicação termina (`start-only`) e os eventos persistem no volume `kurrent-data`. A porta 2113 é publicada somente em `127.0.0.1`. A API usa a porta 8080 (`SERVER_PORT` permite alterá-la). Se o laboratório `spring-eventstoredb` já estiver usando a porta 2113, pare seu contêiner antes de iniciar este laboratório.

O banco local usa `--insecure` e uma conexão sem TLS ou autenticação: configuração exclusiva para desenvolvimento. Para conectar a outro servidor, configure `EVENTSTORE_CONNECTION_STRING` e `DOCKER_COMPOSE_ENABLED=false`; em um ambiente real, configure TLS e autenticação. O suporte Docker Compose é uma dependência de desenvolvimento, usada com `bootRun`.

A versão anterior deste laboratório usava PostgreSQL. Os dados anteriores não são migrados automaticamente para o KurrentDB; o volume antigo permanece separado.

## Experimente

Crie uma conta:

```bash
curl -sS -X POST http://localhost:8080/accounts \
  -H 'Content-Type: application/json' -d '{"owner":"Maria"}'
```

A resposta HTTP 201 contém o `id`, o titular, `currency: "BRL"` e saldo inicial zero. Copie o ID e registre um crédito e um débito:

```bash
export ACCOUNT_ID='COLE_O_ID_AQUI'
curl -sS -X POST "http://localhost:8080/accounts/$ACCOUNT_ID/entries" \
  -H 'Content-Type: application/json' \
  -d '{"type":"CREDIT","amount":100.10,"description":"Depósito"}'
curl -sS -X POST "http://localhost:8080/accounts/$ACCOUNT_ID/entries" \
  -H 'Content-Type: application/json' \
  -d '{"type":"DEBIT","amount":25.35,"description":"Compra"}'
curl -sS "http://localhost:8080/accounts/$ACCOUNT_ID"
curl -sS "http://localhost:8080/accounts/$ACCOUNT_ID/entries"
```

O saldo esperado é `74.75` e o extrato terá dois lançamentos. Valores devem ser positivos, com até 17 dígitos inteiros e duas casas decimais. Conteúdo inválido retorna HTTP 400; contas inexistentes retornam 404. Ao gravar, a revisão do stream é verificada para detectar alterações concorrentes: nesse caso a API responde 409 e a operação pode ser tentada novamente após consulta. Como não há chave de idempotência, repetir um POST já concluído cria outro lançamento.

## Testar e limpar

```bash
./gradlew clean build
```

Os testes verificam reconstrução do saldo, ordem dos lançamentos e serialização dos eventos com um armazenamento em memória; não substituem o teste com KurrentDB. Para validar a integração real, execute a sequência HTTP acima com Docker. `docker compose down` para o banco preservando os dados; `docker compose down -v` remove o volume **e todos os eventos locais deste laboratório**. O exemplo lê o stream inteiro em cada consulta e não implementa projeções ou snapshots.
