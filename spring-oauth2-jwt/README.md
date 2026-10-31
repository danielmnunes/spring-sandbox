# API de pedidos com OAuth2 e JWT

Uma API de pedidos fictícios atua como **resource server**. O Keycloak local autentica o usuário e emite um access token JWT; a API confere assinatura (chaves públicas descobertas no emissor), `iss`, validade (`exp` e `nbf`) e `aud`. Em seguida, exige `orders.read` para `GET /orders` e `orders.write` para `POST /orders`. Token ausente ou inválido resulta em 401; token válido sem escopo suficiente resulta em 403. A lista fica somente em memória e é descartada ao parar a API.

## Pré-requisitos

JDK 25, Docker com Compose, `curl` e Python 3. As portas locais 8080 e 8180 devem estar livres. O Wrapper baixa o Gradle 9.8.2. O exemplo usa Spring Boot 4.1.2 e Keycloak 26.4.7 fixados: [requisitos do Boot](https://docs.spring.io/spring-boot/system-requirements.html), [compatibilidade do Gradle com Java](https://docs.gradle.org/current/userguide/compatibility.html) e [release do Keycloak](https://www.keycloak.org/2025/12/keycloak-2647-released). São serviços locais, sem recursos de nuvem ou custos de serviço.

## Iniciar

Na pasta deste README:

```bash
docker compose up -d
# Aguarde até responder; a primeira inicialização pode demorar.
until curl -fsS http://localhost:8180/realms/orders/.well-known/openid-configuration > /dev/null; do sleep 2; done
./gradlew bootRun
```

O Compose inicia o Keycloak em modo de desenvolvimento e importa `keycloak/orders-realm.json`. Em outro terminal, obtenha os dois tokens para o usuário fictício `demo` (senha `demo`):

```bash
TOKEN_URL=http://localhost:8180/realms/orders/protocol/openid-connect/token
READ_TOKEN=$(curl -fsS -X POST "$TOKEN_URL" -d 'grant_type=password&client_id=orders-reader&username=demo&password=demo' | python3 -c 'import json,sys; print(json.load(sys.stdin)["access_token"])')
WRITE_TOKEN=$(curl -fsS -X POST "$TOKEN_URL" -d 'grant_type=password&client_id=orders-writer&username=demo&password=demo' | python3 -c 'import json,sys; print(json.load(sys.stdin)["access_token"])')
```

Confira o comportamento:

```bash
# 200 e o pedido criado
curl -i -X POST http://localhost:8080/orders -H "Authorization: Bearer $WRITE_TOKEN" -H 'Content-Type: application/json' -d '{"item":"livro"}'
# 200 e lista incluindo o livro
curl -i http://localhost:8080/orders -H "Authorization: Bearer $READ_TOKEN"
# 403: token de leitura não tem escopo de escrita
curl -i -X POST http://localhost:8080/orders -H "Authorization: Bearer $READ_TOKEN" -H 'Content-Type: application/json' -d '{"item":"livro"}'
# 401: token ausente e token inválido
curl -i http://localhost:8080/orders
curl -i http://localhost:8080/orders -H 'Authorization: Bearer invalido'
```

Os tokens expiram; repita a obtenção se receber 401 após alguns minutos. Para observar a rejeição por audiência, reinicie a API com `OIDC_AUDIENCE=outra-api ./gradlew bootRun` e use o mesmo token: o resultado esperado é 401. `OIDC_ISSUER_URI`, `OIDC_AUDIENCE` e `API_PORT` podem substituir os padrões em `application.properties`; o emissor deve coincidir exatamente com `iss` no token.

## Testar e limpar

```bash
./gradlew clean build
# Interrompa a API com Ctrl+C; em seguida:
docker compose down -v
unset READ_TOKEN WRITE_TOKEN TOKEN_URL
```

Os testes sobem a API e um endpoint local de chaves públicas, assinam JWTs com chaves temporárias e verificam os dois escopos, ausência de token, token malformado, assinatura, emissor, expiração e audiência incorretos. Eles não substituem o teste com o Keycloak acima. O Compose não usa volume persistente: remover o contêiner descarta o realm e os dados; a próxima inicialização importa o arquivo novamente.

## Limitações e produção

Os clientes públicos usam password grant somente para tornar o experimento reproduzível no terminal. Qualquer pessoa com a senha de demonstração pode pedir qualquer um dos dois clientes; os escopos aqui ilustram autorização na API, não uma política real de concessão ao usuário. Em produção, use Authorization Code com PKCE para usuários, políticas de concessão adequadas, TLS, clientes e credenciais protegidos, segredos fora do repositório, persistência e configuração apropriada do provedor. Não use `start-dev`, HTTP ou as credenciais fictícias em produção. Tokens JWT aceitos localmente não são automaticamente revogados antes de expirar; considere vida curta e estratégia de revogação adequada. A API é deliberadamente simples e não implementa autorização por pedido nem validação de domínio.

A configuração de emissor e audiência segue a [documentação do Spring Boot](https://docs.spring.io/spring-boot/reference/security/oauth2.html); o mecanismo de importação segue a [documentação do Keycloak](https://www.keycloak.org/server/containers).
