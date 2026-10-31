# Spring + dados financeiros

Laboratório de transações e saldo usando Spring Boot e KurrentDB (antigo EventStoreDB). Cada conta possui um stream de eventos: `account-opened` registra a abertura e `entry-recorded` registra cada lançamento. A API reconstrói o saldo somando créditos e subtraindo débitos. Valores em reais (BRL) usam `BigDecimal` e são gravados com duas casas decimais, evitando o uso de ponto flutuante para dinheiro.

```text
                              -> reconstrução sob demanda -> GET /accounts/{id}
HTTP -> API Spring -> KurrentDB
                              -> assinatura -> projeção no PostgreSQL -> GET /projections/accounts/{id}
```

Este é um exemplo didático: permite saldo negativo e não executa transferências, conciliação, autenticação, controle de duplicidade ou integração bancária. Os dados são fictícios.

## Pré-requisitos e versões

JDK 25, Docker com Compose e `curl`. O Gradle Wrapper baixa o Gradle. O projeto usa Spring Boot 4.1.2, Gradle Kotlin DSL, KurrentDB 26.2.3, cliente Java oficial 1.2.1 e PostgreSQL 17 para a projeção. A imagem usada tem suporte principal a x86-64; consulte as tags do fornecedor para outras arquiteturas.

## Iniciar

O código da aplicação fica no subprojeto `app/`; o build e o catálogo de versões permanecem independentes neste laboratório.

Na pasta `spring-dados-financeiros`:

```bash
./gradlew :app:bootRun
```

O Spring Boot Docker Compose inicia o KurrentDB e o PostgreSQL. O banco permanece ligado quando a aplicação termina (`start-only`) e os eventos persistem no volume `kurrent-data`; a projeção e seu checkpoint ficam em `projection-data`. As portas 2113 e 5432 são publicadas somente em `127.0.0.1`. A API usa a porta 8080 (`SERVER_PORT` permite alterá-la). Se outro serviço estiver usando uma dessas portas, pare-o antes de iniciar este laboratório. As credenciais PostgreSQL `laboratorio` são apenas para uso local.

O banco local usa `--insecure` e uma conexão sem TLS ou autenticação: configuração exclusiva para desenvolvimento. Para usar servidores já existentes, configure `EVENTSTORE_CONNECTION_STRING`, `DATABASE_URL`, `DATABASE_USER` e `DATABASE_PASSWORD`, e defina `DOCKER_COMPOSE_ENABLED=false`. Em um ambiente real, configure TLS e autenticação; a assinatura filtrada do `$all` exige permissões adequadas no KurrentDB. O suporte Docker Compose é uma dependência de desenvolvimento, usada com `bootRun`.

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
curl -sS "http://localhost:8080/projections/accounts/status"
curl -sS "http://localhost:8080/projections/accounts/$ACCOUNT_ID"
```

O saldo esperado é `74.75` e o extrato terá dois lançamentos. Quando a projeção alcançar os eventos, o endpoint `/projections/accounts/$ACCOUNT_ID` retornará o mesmo saldo e a revisão `2`. Valores devem ser positivos, com até 17 dígitos inteiros e duas casas decimais. Conteúdo inválido retorna HTTP 400; contas inexistentes retornam 404. Ao gravar, a revisão do stream é verificada para detectar alterações concorrentes: nesse caso a API responde 409 e a operação pode ser tentada novamente após consulta. Como não há chave de idempotência, repetir um POST já concluído cria outro lançamento.

## Como funciona a projeção

O KurrentDB é a fonte de verdade. A assinatura lê os eventos dos streams `financial-account-*` desde o checkpoint persistido e depois acompanha novos eventos. Cada `account-opened` cria uma linha; cada `entry-recorded` altera o saldo da conta. A atualização e o checkpoint global (posições commit e prepare) são salvos na mesma transação PostgreSQL. Assim, após reiniciar a aplicação ela retoma **depois** do último evento confirmado; posições já processadas são ignoradas. O código verifica também a sequência de revisões por conta.

A consulta direta `/accounts/{id}` reconstrói o saldo a partir do stream, enquanto `/projections/accounts/{id}` lê a tabela de projeção. A segunda é **eventualmente consistente**: mesmo com a assinatura em `LIVE`, um evento recém-gravado pode ainda não ter sido projetado. Uma conta recém-criada pode retornar 404 na projeção até ser processada; consulte novamente. `/projections/accounts/status` mostra `STARTING`, `CATCHING_UP`, `LIVE`, `FAILED` ou `STOPPED`. Durante reconstrução ou falha a consulta retorna 503. Em caso de falha ou desconexão, a assinatura é marcada como `FAILED`; reinicie a aplicação para retomar do checkpoint. Não há reconexão automática neste exemplo.

Para observar a retomada, encerre a aplicação, mantenha os volumes, inicie-a novamente e consulte o status e a projeção. Se remover **apenas** o volume `projection-data` com a aplicação e os contêineres parados, a projeção e o checkpoint serão recriados do início a partir dos eventos preservados em `kurrent-data`. O exemplo foi desenhado para uma única instância da aplicação. Em produção, use coordenação de consumidores, migrações de esquema, observabilidade, recuperação automática e controle de acesso apropriados.

## Testar e limpar

```bash
./gradlew clean build
```

Os testes verificam reconstrução do saldo, serialização e a transação da projeção usando H2 em memória, incluindo repetição e falha por ordem inválida. Eles não substituem o teste com KurrentDB e PostgreSQL. Para validar a integração real, execute a sequência HTTP acima com Docker. `docker compose down` para os bancos preservando os dados; `docker compose down -v` remove os volumes **e todos os eventos, projeções e checkpoints locais deste laboratório**. O exemplo lê o stream inteiro para a consulta direta e não implementa snapshots.
