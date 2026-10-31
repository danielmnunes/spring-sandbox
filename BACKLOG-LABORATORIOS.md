# Backlog de laboratórios Spring

Pesquisa consultada em **31/10/2026**. As propostas representam oportunidades de aprendizado; o estado de implementação é indicado em cada item concluído. Ordem sugerida: utilidade transversal, lacuna no repositório, possibilidade de reproduzir localmente e relação com problemas documentados. A ordem é julgamento, não ranking estatístico de vagas.

## Contexto e limites das evidências

Já existem laboratórios de [event sourcing de pedidos](spring-eventstoredb/README.md), [contas financeiras e projeções](spring-dados-financeiros/README.md) e [Pub/Sub](spring-gcp-pubsub/README.md). O último admite entregas repetidas e não implementa deduplicação; o financeiro não oferece chave de idempotência. Os temas abaixo complementam esses exemplos sem exigir modificá-los.

Na pesquisa [State of Java 2025 da JetBrains](https://lp.jetbrains.com/the-state-of-java-2025/), com mais de 5.000 participantes, 65% usam Spring como framework web. É uma pesquisa de adoção entre respondentes, não contagem de vagas. Nos EUA, o [Bureau of Labor Statistics](https://www.bls.gov/ooh/computer-and-information-technology/software-developers.htm?nt=1) projeta crescimento de 10% no emprego de desenvolvedores, analistas de qualidade e testadores entre 2025 e 2035, e 106.100 aberturas anuais médias para o grupo; isso inclui reposição e não estima vagas Java ou o mercado brasileiro. Como sinal qualitativo brasileiro, uma [vaga da CI&T](https://jobs.lever.co/ciandt/00ff42c9-a95d-46a6-a85a-091c0ba9eed0?source=remote.com) cita Java/Spring, testes, mensageria, idempotência, retry, circuit breaker e consistência eventual; vagas mudam e uma vaga não representa o mercado inteiro.

## 1. API de pagamentos fictícios com idempotência — prioridade alta

**Status: concluído.** Laboratório: [spring-idempotent-payments](spring-idempotent-payments/README.md).

**Evidência:** a [Stripe descreve](https://stripe.com/blog/idempotency) o uso de chaves de idempotência para repetir uma chamada após falha de rede sem duplicar a cobrança. A vaga da CI&T acima também menciona idempotência. **Inferência:** exercitar esse problema cobre uma limitação explícita do laboratório financeiro e um caso comum de falha de API, sem afirmar que o exemplo reproduz a implementação da Stripe.

**Escopo:** API Spring independente com PostgreSQL local, `POST /payments`, valores fictícios e chave fornecida pelo cliente. Grave chave, impressão do pedido, resultado e pagamento na mesma transação; restrição única arbitra concorrência. Repetição com corpo diferente retorna conflito. Documente a política de retenção da chave e os limites de efeitos externos.

**Aceite:** duas chamadas iguais, inclusive concorrentes, produzem um pagamento e o mesmo resultado; mesma chave com dados diferentes retorna 409; falha antes do commit não deixa pagamento parcial; testes cobrem esses cenários e o README permite reproduzi-los localmente. Não integra meios de pagamento reais.

## 2. Autorização de API com OAuth2 e JWT — prioridade alta

**Status: concluído.** Laboratório: [spring-oauth2-jwt](spring-oauth2-jwt/README.md).

**Evidência:** o [Spring Security](https://docs.spring.io/spring-security/reference/servlet/oauth2/) oferece resource server para tokens JWT ou opacos; o [Spring Boot](https://docs.spring.io/spring-boot/reference/security/oauth2.html) documenta configuração de emissor e audiência. **Inferência:** uma API protegida preenche uma lacuna dos exemplos atuais e ensina autenticação e autorização separadamente.

**Escopo:** API de pedidos fictícios e provedor OIDC local em contêiner, com usuários e clientes de demonstração, sem credenciais reais. Validar assinatura, emissor, validade e audiência; exigir escopos distintos para leitura e escrita.

**Aceite:** instruções obtêm token local e demonstram 200 com escopo adequado, 401 sem token ou com token inválido e 403 sem escopo; testes exercitam as regras, inclusive audiência incorreta; README descreve inicialização, limpeza, limitações e cuidados para produção.

## 3. Observabilidade entre dois serviços — prioridade alta

**Status: concluído.** Laboratório: [spring-observabilidade](spring-observabilidade/README.md).

**Evidência:** a [Uber relatou em 2017](https://www.uber.com/gb/en/blog/distributed-tracing/) que o Jaeger já estava integrado a centenas de microsserviços; é um caso histórico, não prova de sua arquitetura atual. O [Spring Boot](https://docs.spring.io/spring-boot/reference/actuator/observability.html) descreve logs, métricas e traces e usa Micrometer Observation para os dois últimos. **Inferência:** correlacionar uma requisição entre serviços ensina a diagnosticar fluxos distribuídos presentes nas tecnologias da vaga citada.

**Escopo:** duas pequenas APIs Spring locais, uma chamando a outra, com Actuator, métricas e rastreamento exportado para coletor e interface local. Um endpoint simula latência ou falha controlada. Sem dados pessoais nos atributos.

**Aceite:** uma requisição produz trace com spans relacionados dos dois serviços; métrica de requisições é consultável; erro simulado aparece no trace; README mostra comandos, localização dos dados, amostragem e limpeza. Testes verificam a propagação e o comportamento da falha; a visualização é verificada com os contêineres ativos.

## 4. Resiliência em chamada HTTP — prioridade média

**Status: concluído.** Laboratório: [spring-http-resilience](spring-http-resilience/README.md).

**Evidência:** a [Stripe](https://stripe.com/blog/idempotency) discute falhas ambíguas, repetição com backoff e jitter; a vaga da CI&T cita retry e circuit breaker. **Inferência:** um serviço dependente simulado permite observar quando cada mecanismo ajuda e quando uma repetição pode multiplicar efeitos.

**Escopo:** cliente Spring consulta serviço local que responde com falhas e atraso configuráveis. Limitar timeout e tentativas, aplicar backoff e circuit breaker; expor estado em métricas. Operações de escrita só podem ser repetidas com contrato idempotente explícito.

**Aceite:** testes demonstram recuperação de falha transitória, limite de tentativas e abertura e recuperação do circuito; atraso excede timeout; o README mostra como reproduzir os cenários e explica que fallback não substitui consistência de negócio.

## 5. Conciliação em lote com Spring Batch — prioridade média

**Evidência:** a documentação do [Spring Batch](https://docs.spring.io/spring-batch/reference/step/chunk-oriented-processing/restart.html) descreve retomada de etapas após falha. **Inferência:** conciliar arquivos fictícios oferece exercício complementar às contas e projeções, sem supor integração bancária real.

**Escopo:** job local lê CSV pequeno, valida registros, grava resultados em PostgreSQL e gera relatório de divergências. Processamento em blocos e metadados persistentes permitem falhar e retomar a mesma execução lógica.

**Aceite:** arquivo de exemplo produz totais e divergências previsíveis; falha deliberada após um bloco e posterior reinício concluem sem duplicar registros; testes verificam processamento e retomada; README explica parâmetros, política para linhas inválidas e limpeza dos dados.

## 6. Publicação confiável com transactional outbox — prioridade alta

**Evidência:** a [AWS explica](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/transactional-outbox.html) o problema da gravação dupla: salvar dados e publicar uma mensagem em sistemas distintos pode deixar inconsistência quando uma operação falha. **Inferência:** um outbox relacional complementa o laboratório Pub/Sub ao explorar a origem dos eventos e a recuperação de falhas, sem depender de recursos de nuvem.

**Escopo:** API Spring de pedidos fictícios grava pedido e evento em uma tabela outbox na mesma transação PostgreSQL. Um publicador por consulta encaminha eventos a um broker local; consumidor registra o identificador do evento e seu efeito local na mesma transação. Documente a possibilidade de publicação repetida, as hipóteses de ordenação e o limite para efeitos externos.

**Aceite:** falha antes do commit não deixa pedido nem evento; com broker indisponível, evento permanece pendente e é publicado após a recuperação; falha simulada após publicação e antes da marcação provoca repetição sem duplicar o efeito local do consumidor. Testes e README mostram os cenários e a limpeza dos contêineres.

## 7. Cache de catálogo com invalidação — prioridade média

**Evidência:** a [Meta descreve](https://engineering.fb.com/2022/06/08/core-infra/cache-made-consistent/) como falhas e corridas na invalidação podem produzir diferenças entre cache e fonte de dados. É um relato de sistemas distribuídos de grande escala. **Inferência:** um catálogo pequeno permite observar o compromisso entre desempenho e dados desatualizados sem reproduzir a infraestrutura da Meta.

**Escopo:** API Spring de produtos fictícios com PostgreSQL como fonte de dados e Redis local para cache de consultas. Implementar invalidação após atualização confirmada e TTL como limite adicional; documentar a janela de inconsistência e o que ocorre se a invalidação falhar ou uma leitura concorrer com a escrita.

**Aceite:** leituras repetidas demonstram cache hit; atualização confirmada invalida a entrada e leitura posterior retorna o novo valor; atualização revertida preserva o valor correto; teste de falha mostra a recuperação por TTL. Testes cobrem os cenários e o README explica como observar cache e limpar dados, sem prometer consistência forte.

## 8. Recebimento seguro de webhooks — prioridade média

**Evidência:** o [GitHub documenta a validação de assinaturas](https://docs.github.com/en/webhooks/using-webhooks/validating-webhook-deliveries) e permite [reentrega de webhooks](https://docs.github.com/en/webhooks/testing-and-troubleshooting-webhooks/redelivering-webhooks), sem reentrega automática das falhas. **Inferência:** um emissor local e um receptor Spring ensinam os cuidados de autenticação da origem e tratamento de repetição em uma integração HTTP comum.

**Escopo:** simulador local assina o corpo bruto com HMAC-SHA256 e envia identificador estável por evento; receptor verifica assinatura antes de processar e registra identificador e efeito local atomicamente em PostgreSQL. Segredo de demonstração vem de variável de ambiente. Explicar que a proteção contra replay depende do contrato do emissor e da retenção dos identificadores.

**Aceite:** assinatura válida processa evento; corpo alterado ou assinatura incorreta é rejeitado sem efeito; reentrega com mesmo identificador não duplica o efeito, inclusive em requisições concorrentes. Testes cobrem os casos e o README mostra geração da assinatura, execução e limpeza, sem webhook externo.

## 9. Evolução compatível de esquema de banco — prioridade média

**Evidência:** a [Shopify relata](https://shopify.engineering/add-not-null-colums-to-database) cuidados para adicionar colunas obrigatórias com compatibilidade durante migrações em MySQL; seu mecanismo de tabela espelho é específico daquela infraestrutura. **Inferência:** ensaiar uma mudança em etapas com PostgreSQL local ajuda a compreender compatibilidade entre versões de uma API e seus dados.

**Escopo:** duas versões mínimas de uma API Spring compartilham PostgreSQL. Migrações versionadas adicionam uma coluna opcional, preenchem dados existentes e, após atualização dos clientes e verificação dos dados, tornam-na obrigatória. Documentar pré-condições para cada etapa, incluindo remoção da versão antiga antes da restrição.

**Aceite:** roteiro começa com dados da versão antiga; ambas as versões funcionam durante a fase compatível; preenchimento é verificável e repetível; aplicação da restrição só ocorre após dados e escritores atenderem ao novo contrato. Testes e README demonstram cada fase, limites do experimento e limpeza, sem afirmar ausência de indisponibilidade em produção.

## 10. Limitação de chamadas por cliente — prioridade média

**Evidência:** a [Stripe descreveu em 2017](https://stripe.com/blog/rate-limiters) o uso de token bucket com Redis para limitar chamadas, incluindo rajadas curtas. O relato é histórico e não comprova a configuração atual do serviço. **Inferência:** o mecanismo permite estudar proteção de uma API e respostas previsíveis sob carga, complementando o laboratório de resiliência do lado cliente.

**Escopo:** API Spring local identifica clientes fictícios por chave de demonstração e usa token bucket compartilhado em Redis, com consumo atômico, capacidade e reposição configuráveis. Retorna 429 e orientação de espera quando o limite é excedido; documenta política escolhida para indisponibilidade do Redis e suas consequências.

**Aceite:** até a capacidade inicial de chamadas é aceita, a seguinte recebe 429, e uma chamada volta a ser aceita após reposição; clientes têm limites independentes e acessos concorrentes não ultrapassam a capacidade. Testes controlam o tempo quando possível; README demonstra execução, parâmetros, falha do Redis e limpeza.

## Convenções para implementação futura

Cada item deve ser projeto independente, pequeno e executável localmente, com Java, Gradle Kotlin DSL e versões compatíveis verificadas na documentação oficial no momento da implementação. Incluir pré-requisitos, comandos, resultado esperado, testes, limitações, custos e limpeza quando aplicáveis. Executar o build e os testes de cada laboratório; não declarar integração ponta a ponta funcional sem executá-la.
