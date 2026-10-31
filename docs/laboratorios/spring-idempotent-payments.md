# API de pagamentos fictícios com idempotência

## Objetivo e escopo

Criar o laboratório independente `spring-idempotent-payments/` para demonstrar repetição segura de uma criação de pagamento e concorrência usando PostgreSQL. Um pedido válido cria imediatamente um pagamento fictício confirmado; não há cobrança real, recusa, cancelamento ou mudança posterior de estado.

A aplicação não terá autenticação nem autorização. Qualquer cliente local poderá criar e consultar pagamentos. Não haverá integração com meios de pagamento reais.

## Contrato da API

`POST /payments` exige `Content-Type: application/json` e o cabeçalho `Idempotency-Key`. A chave é global, sensível a maiúsculas e minúsculas e deve conter de 1 a 255 caracteres ASCII visíveis, sem espaços. Um UUID é uma opção, mas não é obrigatório.

Exemplo de corpo:

```json
{
  "amount": 10.5,
  "currency": "BRL"
}
```

`amount` é um número JSON maior que zero, limitado a `999999999999.99` e com no máximo duas casas decimais na representação enviada. Por exemplo, `10.50` é válido e `10.500` é inválido. No Java, o valor usa `BigDecimal`, sem conversão por ponto flutuante binário. `currency` é texto JSON obrigatório e aceita somente `BRL`, em maiúsculas. A API não faz conversões implícitas de tipos; campos desconhecidos e duplicados são rejeitados.

Um pedido válido cria um pagamento e retorna `201 Created`, cabeçalho `Location: /payments/{id}` e corpo como:

```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "amount": 10.50,
  "currency": "BRL",
  "status": "CONFIRMED"
}
```

O identificador é um UUID. `GET /payments/{id}` permite consultar o pagamento. Respostas de erro usam Problem Details, incluindo `status`, `title` e `detail`.

## Idempotência e concorrência

- A validação ocorre antes da consulta da chave. Pedido inválido retorna `400` e não consome a chave, mesmo que ela já tenha sido usada.
- Pedidos válidos equivalentes com a mesma chave recebem o status `201`, o corpo e o `Location` originais. Cabeçalhos variáveis, como `Date`, não fazem parte da garantia.
- O valor é normalizado para duas casas decimais e combinado com a moeda para calcular uma impressão SHA-256. Assim, `10.5` e `10.50` são equivalentes, independentemente da formatação do JSON.
- Reutilizar uma chave com dados válidos diferentes retorna `409 Conflict`.
- Uma restrição única no PostgreSQL arbitra acessos concorrentes. Uma requisição concorrente aguarda a transação anterior: após commit, recebe o resultado registrado ou `409` conforme os dados; após rollback, pode criar o pagamento.
- A espera por bloqueio tem limite configurável, com padrão de 5 segundos. Ao atingir o limite, a API retorna `503 Service Unavailable` com `Retry-After: 1`. O cliente pode repetir a operação com a mesma chave; o prazo não garante que a transação anterior já tenha terminado.
- Chaves e resultados são mantidos sem expiração enquanto os dados do banco existirem. Essa escolha causa crescimento contínuo e será explicada como limitação didática.

## Persistência e execução local

Usar Spring JDBC com `JdbcClient` e SQL explícito. Uma migração Flyway cria as tabelas de pagamentos e de chaves de idempotência, incluindo a restrição única. A tabela de chaves guarda a impressão do pedido e o status HTTP, o corpo e o `Location` originais. Pagamento, chave e resultado são gravados na mesma transação, com isolamento `READ COMMITTED`.

O laboratório usa Java 25 e Gradle Kotlin DSL e é gerado pela Spring Boot CLI. As versões exatas de Spring Boot, Gradle e bibliotecas devem ser verificadas em fontes oficiais no momento da implementação.

O Spring Boot Docker Compose inicia o PostgreSQL local. O ciclo de vida será `start-and-stop`: quando a aplicação iniciar o serviço, ela o parará ao encerrar; um serviço já iniciado externamente não será parado pela aplicação. Um volume preserva os dados, e o README deve explicar como removê-lo para limpeza.

## Testes e limitações

Testes de integração usam Testcontainers com PostgreSQL e exercitam a API e os dados persistidos. Devem cobrir, pelo menos:

- repetição sequencial e concorrente com a mesma chave e dados equivalentes, resultando em um único pagamento e na resposta original;
- reutilização da chave com dados válidos diferentes, inclusive em disputa concorrente;
- validações, inclusive campos desconhecidos ou duplicados, tipos, valor, moeda e chave;
- falha antes do commit, sem pagamento nem chave persistidos, seguida de nova tentativa bem-sucedida;
- limite de espera e resposta `503` com `Retry-After`.

A falha antes do commit será provocada por configuração exclusiva dos testes, sem endpoint público para isso. O README deve apresentar pré-requisitos, execução, exemplos verificáveis, resultados esperados, testes e limpeza.

A atomicidade cobre apenas as gravações no PostgreSQL. Ela não garante execução única de efeitos em serviços externos. Uma solução de produção também precisaria definir autenticação, autorização, escopo da chave por cliente, retenção e limpeza, comportamento após expiração e integração segura com provedores externos.
