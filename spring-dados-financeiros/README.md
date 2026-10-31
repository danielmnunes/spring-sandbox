# Spring + dados financeiros

Laboratório de transações e saldo usando Spring Boot, Spring Data JPA e PostgreSQL. A API registra lançamentos em reais (BRL) e calcula o saldo somando créditos e subtraindo débitos. Valores usam `BigDecimal` e a coluna SQL `NUMERIC(19,2)`, evitando o uso de ponto flutuante para dinheiro.

```text
HTTP -> API Spring -> Spring Data JPA -> PostgreSQL
```

Este é um exemplo didático: permite saldo negativo e não executa transferências, conciliação, autenticação, controle de duplicidade ou integração bancária. Os dados são fictícios.

## Pré-requisitos e versões

JDK 25, Docker com Compose e `curl`. O Gradle Wrapper baixa o Gradle. O projeto usa Spring Boot 4.1.2, Gradle Kotlin DSL e PostgreSQL 17.

## Iniciar

Na pasta `spring-dados-financeiros`:

```bash
./gradlew bootRun
```

O Spring Boot Docker Compose sobe o PostgreSQL e usa seus dados de conexão. O banco permanece ligado quando a aplicação é encerrada (`start-only`); a porta 5432 é publicada apenas em `127.0.0.1`. A API usa a porta 8080 (`SERVER_PORT` permite alterá-la). As credenciais `laboratorio` no Compose são **exclusivas do ambiente local de exemplo**.

O Hibernate cria/atualiza o esquema para o laboratório (`ddl-auto: update`); em produção, prefira migrações versionadas. Para usar um PostgreSQL já existente, defina `DOCKER_COMPOSE_ENABLED=false`, `DATABASE_URL`, `DATABASE_USER` e `DATABASE_PASSWORD` antes de iniciar. O Compose é uma dependência de desenvolvimento, usada com `bootRun`.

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

O saldo esperado é `74.75` e o extrato terá dois lançamentos. Valores devem ser positivos, com até 17 dígitos inteiros e duas casas decimais. Conteúdo inválido retorna HTTP 400; contas inexistentes retornam 404. Como não há chave de idempotência, repetir um POST cria outro lançamento.

## Testar e limpar

```bash
./gradlew clean build
```

Os testes verificam persistência e saldo usando H2 em memória; não substituem o teste com PostgreSQL. Para validar a integração real, execute a sequência HTTP acima com Docker. `docker compose down` para o banco preservando os dados; `docker compose down -v` remove o volume **e todos os dados locais deste laboratório**.
