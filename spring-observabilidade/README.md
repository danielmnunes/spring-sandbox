# Observabilidade entre dois serviços Spring

Duas APIs locais demonstram correlação de logs, métricas HTTP e traces distribuídos:

```text
curl -> gateway :8081 -> catálogo :8082
             \________ OTLP/HTTP ________> Jaeger :4318 -> interface :16686
```

O gateway usa o `RestClient.Builder` configurado pelo Spring para propagar `traceparent` W3C. O Actuator registra métricas em cada processo; Micrometer Tracing e OpenTelemetry exportam spans ao Jaeger, que reúne coletor e interface em um contêiner. Os exemplos usam apenas valores fictícios. Evite enviar dados pessoais em URLs, atributos ou logs.

## Pré-requisitos e versões

JDK 25, Docker com Compose e `curl`. O wrapper baixa Gradle 9.8.2. O exemplo usa Spring Boot 4.1.2 e Jaeger 2.11.0; o Boot gerencia as versões Micrometer e OpenTelemetry. As versões foram escolhidas conforme os requisitos e exemplos oficiais: [Spring Boot e Gradle](https://docs.spring.io/spring-boot/system-requirements.html), [tracing e propagação](https://docs.spring.io/spring-boot/reference/actuator/tracing.html), [Jaeger all-in-one](https://www.jaegertracing.io/docs/2.11/getting-started/). Não há serviços de nuvem nem custo de uso deles; a imagem precisa ser baixada.

## Executar

Todos os comandos partem desta pasta. Inicie o coletor e a interface:

```bash
docker compose up -d
```

Em dois terminais separados, mantenha os serviços em execução:

```bash
./gradlew :catalogo:bootRun
```

```bash
./gradlew :gateway:bootRun
```

Aguarde ambos iniciarem. As portas padrão podem ser ajustadas com `CATALOGO_PORT`, `GATEWAY_PORT`, `CATALOGO_URL` (URL que o gateway usa para chamar o catálogo) e `OTEL_TRACES_ENDPOINT` (URL completa OTLP de traces, padrão `http://localhost:4318/v1/traces`). Se alterar a porta do catálogo, ajuste também `CATALOGO_URL` no gateway.

## Observar uma requisição

```bash
curl -i 'http://localhost:8081/consulta'
curl -i 'http://localhost:8081/consulta?atrasoMs=1000'
curl -i 'http://localhost:8081/consulta?falha=true'
curl -s 'http://localhost:8081/actuator/metrics/http.server.requests?tag=uri:/consulta'
curl -s 'http://localhost:8082/actuator/metrics/http.server.requests?tag=uri:/catalogo'
```

O primeiro retorna 200 e `Produto fictício disponível`; o segundo demora cerca de um segundo; o terceiro retorna 502 no gateway após o catálogo responder 500. `atrasoMs` aceita 0 a 5000. As consultas de métricas retornam JSON com `COUNT` e duração total, com tags como `status`. Consulte após efetuar chamadas: métricas são locais a cada processo e reiniciam com ele.

Abra [Jaeger](http://localhost:16686), escolha `gateway-observabilidade` em **Service** e clique em **Find Traces**. Abra um trace de `/consulta`: ele contém o span HTTP de entrada do gateway, o span da chamada ao catálogo e o span de entrada do `catalogo-observabilidade`, ligados pelo mesmo trace. O trace da falha mostra o status HTTP 500 do catálogo e 502 do gateway e marca erro; busque também pelo serviço do catálogo. A exportação ocorre em lote, então aguarde alguns segundos e atualize. Logs dos dois processos incluem o mesmo trace ID e span IDs diferentes, quando há contexto ativo.

Para selecionar um trace específico, forneça um ID fictício válido e pesquise-o na interface (ou consulte a API):

```bash
curl -i -H 'traceparent: 00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01' 'http://localhost:8081/consulta?falha=true'
curl -s 'http://localhost:16686/api/traces/4bf92f3577b34da6a3ce929d0e0e4736'
```

Use um ID novo para cada execução que queira distinguir; IDs iguais agregam spans no mesmo trace. Como o cabeçalho exemplifica um pai externo que não foi exportado, o Jaeger pode avisar que esse span pai está ausente. O laboratório define amostragem em 100% (`management.tracing.sampling.probability=1.0`); em produção escolha amostragem, retenção e limites conforme volume e diagnóstico, pois os dados têm custo. O Jaeger usa memória e perde os traces ao parar. Não exponha Actuator, Jaeger ou OTLP sem autenticação e controle de rede em produção; revise também sanitização de atributos, persistência e TLS.

## Testes e limpeza

```bash
./gradlew clean build
```

Os testes verificam propagação de `traceparent` em HTTP e respostas normais e de falha do catálogo e a tradução da falha para 502 no gateway. A inspeção do trace completo e sua visualização exigem os processos e o contêiner ativos como descrito acima.

Interrompa os dois processos com Ctrl+C e execute:

```bash
docker compose down
```

Isso remove o contêiner e sua rede; os traces em memória são descartados. O Gradle mantém seu cache local.
