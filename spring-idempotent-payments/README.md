# Pagamentos fictícios com idempotência

API didática que mostra como repetir um `POST` após uma resposta perdida sem criar outro pagamento. Não há processamento financeiro real, autenticação ou autorização.

## Pré-requisitos

- JDK 25; Spring Boot 4.1.2 é compatível com essa versão.
- Docker com Compose e acesso ao daemon; `curl` para os exemplos.
- O Gradle Wrapper baixa o Gradle 9.8.2. O projeto foi gerado com Spring Boot CLI e Gradle Kotlin DSL.

## Iniciar

Na pasta deste laboratório, execute:

```bash
./gradlew bootRun
```

O Spring Boot Docker Compose inicia PostgreSQL 17 e configura a conexão. O banco usa um volume local; dados persistem entre reinícios. Ao encerrar a aplicação com Ctrl+C, o Compose para o banco se a aplicação o tiver iniciado. Se o serviço já estiver rodando, o Spring Boot não o para. As credenciais no `compose.yaml` são apenas para demonstração local.

`PAYMENTS_LOCK_TIMEOUT_MS` ajusta o limite de espera por bloqueio no banco, em milissegundos (padrão: 5000). Exemplo: `PAYMENTS_LOCK_TIMEOUT_MS=1000 ./gradlew bootRun`.

## Experimentar

Em outro terminal, escolha uma chave para a intenção de pagamento:

```bash
KEY=$(cat /proc/sys/kernel/random/uuid)
curl -i http://localhost:8080/payments \
  -H 'Content-Type: application/json' \
  -H "Idempotency-Key: $KEY" \
  -d '{"amount":10.5,"currency":"BRL"}'
```

A resposta esperada é `201 Created`, com `Location: /payments/{id}` e corpo contendo UUID, `amount: 10.50`, moeda `BRL` e `status: CONFIRMED`. Consulte o endereço devolvido com `curl -i http://localhost:8080/payments/ID`, substituindo `ID` pelo UUID.

Repita usando a mesma chave e uma representação equivalente:

```bash
curl -i http://localhost:8080/payments \
  -H 'Content-Type: application/json' \
  -H "Idempotency-Key: $KEY" \
  -d '{"currency":"BRL","amount":10.50}'
```

O status, corpo e `Location` são os mesmos; não é criado outro pagamento. Tente agora `"amount":11`: a API retorna `409 Conflict`. Uma chave ausente, vazia, com espaços ou acima de 255 caracteres, assim como um pedido inválido, retorna `400`. A chave é global, ASCII visível, diferencia maiúsculas de minúsculas e deve ser reutilizada apenas para a mesma intenção. Um UUID é uma escolha prática.

O valor deve ser número JSON positivo, com até duas casas decimais no literal e no valor, e no máximo `999999999999.99`. A moeda obrigatória é `BRL`. A API rejeita campos desconhecidos ou duplicados e conversão implícita de tipos. Erros usam Problem Details.

## Como funciona

O servidor valida antes de consultar a chave. Normaliza o valor para duas casas e calcula SHA-256 sobre `valor|moeda`. A chave única é registrada com a impressão e a resposta original, na mesma transação que cria o pagamento. A restrição única do PostgreSQL coordena chamadas simultâneas: a segunda espera o commit ou rollback da primeira. Se o limite de espera for atingido, responde `503` com `Retry-After: 1`; tente novamente com a mesma chave.

As chaves não expiram enquanto o banco existir, então o armazenamento cresce continuamente. A operação é atômica apenas no PostgreSQL. Em produção, seriam necessários identidade, autorização, escopo da chave por cliente, política de retenção/limpeza e estratégia para efeitos em provedores externos. Transação local não garante que um efeito externo ocorra uma única vez.

## Testes e limpeza

```bash
./gradlew clean build
```

Os testes de integração iniciam seu próprio PostgreSQL via Testcontainers, exigem Docker e exercitam criação, repetição, concorrência, validação, rollback e timeout. O Docker Compose da aplicação não é iniciado durante os testes.

Depois de encerrar a aplicação, para remover o contêiner e **apagar todos os pagamentos e chaves** do volume deste laboratório:

```bash
docker compose down --volumes
```
