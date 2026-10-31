# Resiliência em chamadas HTTP

Uma aplicação Spring oferece `GET /resource` e consulta por HTTP o simulador local `GET /simulator/resource`. O simulador pode falhar nas próximas N chamadas e/ou atrasar cada resposta. Ele está no mesmo processo para facilitar a execução, mas a comunicação atravessa a pilha HTTP. Nenhum serviço externo, contêiner, credencial ou recurso pago é necessário.

## Pré-requisitos e execução

JDK 25 e `curl`. O wrapper obtém Gradle 9.8.2. Usamos Spring Boot 4.1.2 e Gradle Kotlin DSL; o [Spring Boot suporta Java 25 e Gradle 9](https://docs.spring.io/spring-boot/system-requirements.html), e o [Gradle suporta execução em Java 25 desde 9.1](https://docs.gradle.org/current/userguide/compatibility.html). Na pasta deste laboratório:

```bash
./gradlew bootRun
```

Aguarde a inicialização. Em outro terminal, use os comandos abaixo. Reiniciar a aplicação apaga o estado do circuito e do simulador. O controle do simulador não reinicia o circuito.

## Experimentos

A configuração do simulador substitui o cenário anterior e zera o contador de chamadas. `failures` é a quantidade de respostas 503 antes do sucesso; `delayMs` atrasa tanto falhas quanto sucessos.

**Falha transitória:** as duas primeiras tentativas falham e a terceira retorna 200 com `resposta da dependência`.

```bash
curl -s -X POST localhost:8080/simulator/scenario -H 'Content-Type: application/json' -d '{"failures":2,"delayMs":0}'
curl -i localhost:8080/resource
curl -s localhost:8080/simulator/stats
```

O contador `calls` deve ser 3. Para esgotar tentativas e abrir o circuito, configure falhas suficientes e faça três chamadas consecutivas:

```bash
curl -s -X POST localhost:8080/simulator/scenario -H 'Content-Type: application/json' -d '{"failures":30,"delayMs":0}'
curl -i localhost:8080/resource
curl -i localhost:8080/resource
curl -i localhost:8080/resource
curl -s localhost:8080/simulator/stats
curl -s 'localhost:8080/actuator/metrics/lab.circuit.state?tag=state:OPEN'
```

As duas primeiras retornam 503 após três tentativas cada; a terceira é rejeitada pelo circuito, sem acessar o simulador. `calls` é 6 e a métrica OPEN vale 1. Após cinco segundos, a próxima chamada entra em HALF_OPEN e testa a dependência. Para recuperação, configure sucesso antes dessa chamada:

```bash
curl -s -X POST localhost:8080/simulator/scenario -H 'Content-Type: application/json' -d '{"failures":0,"delayMs":0}'
sleep 5
curl -i localhost:8080/resource
curl -s 'localhost:8080/actuator/metrics/lab.circuit.state?tag=state:CLOSED'
```

A resposta é 200 e CLOSED vale 1. Se o teste falhar, o circuito volta a OPEN. Para timeout, com circuito fechado:

```bash
curl -s -X POST localhost:8080/simulator/scenario -H 'Content-Type: application/json' -d '{"failures":0,"delayMs":1000}'
curl -i localhost:8080/resource
curl -s localhost:8080/simulator/stats
```

Cada resposta demora mais que os 300 ms permitidos: após três tentativas a API retorna 503. O servidor pode continuar trabalhando mesmo após o timeout do cliente. Veja também `/actuator/metrics/lab.http.attempts` e `/actuator/metrics/lab.circuit.rejected`. Os gauges `lab.circuit.state`, filtráveis por `state:CLOSED`, `state:OPEN` e `state:HALF_OPEN`, valem 1 para o estado atual e 0 para os demais. OPEN muda para HALF_OPEN quando uma chamada chega após o prazo, não por temporizador.

## Configuração e comportamento

Variáveis opcionais ao iniciar: `PORT` (8080), `DOWNSTREAM_URL` (`http://localhost:8080/simulator/resource`), `TIMEOUT_MS` (300), `ATTEMPTS` (3, incluindo a primeira; 1 a 10), `BACKOFF_MS` (100) e `OPEN_MS` (5000). Se mudar `PORT`, ajuste também `DOWNSTREAM_URL`. Timeout e duração aberta devem ser positivos; backoff vai de 0 a 10000 ms. O timeout se aplica a cada tentativa, incluindo a leitura integral do corpo, não ao tempo total. Ao vencer, o cliente cancela a requisição pendente; o cancelamento não garante que o servidor pare de processá-la. Esperas usam backoff exponencial com jitter uniforme entre zero e o teto, limitado a 10 segundos. Repetem-se falhas de conexão, timeout e respostas 5xx; respostas 4xx não são repetidas. A API expõe falhas como 503.

O circuito didático abre após duas chamadas lógicas consecutivas malsucedidas, cada uma já com suas tentativas; sucesso zera a contagem. Após o prazo aberto admite uma única chamada de teste por vez, também com suas tentativas. O estado e as métricas são locais ao processo e não persistem. É uma implementação pequena para estudo, sem janela deslizante nem proteção de concorrência por bulkhead; em produção avalie uma biblioteca consolidada, limites globais de tempo, volume, observabilidade e isolamento.

A repetição protege apenas o GET de leitura. Não há escrita de negócio neste laboratório: repetir POST ou outro efeito exige um contrato idempotente explícito no servidor, com chave e persistência adequadas; um timeout não prova que o efeito deixou de ocorrer. Não há fallback de negócio: retornar um valor alternativo não substitui consistência ou reconciliação.

## Testes e limpeza

```bash
./gradlew clean build
```

Os testes usam a porta local 18765, que deve estar livre, e verificam recuperação transitória, tentativas, abertura, recuperação, timeout antes dos cabeçalhos e durante o corpo, métricas e exclusão de probes concorrentes. Um servidor de teste envia cabeçalhos e o primeiro byte antes de atrasar o restante, verificando tentativas e recuperação do probe HALF_OPEN. Interrompa o processo com Ctrl+C. Para remover os artefatos locais execute `./gradlew clean`; não há dados persistentes ou contêineres a limpar.
