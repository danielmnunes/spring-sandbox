---
name: integracao-mensageria
description: Implementa ou investiga exemplos Spring de mensageria, incluindo Google Cloud Pub/Sub.
---

# Integração de mensageria

1. Identifique produtor, consumidor, formato e recursos necessários; explicite como executar localmente e em serviço real quando houver ambos.
2. Considere confirmação após processamento, falhas, redelivery e duplicação; implemente somente o comportamento solicitado e documente as limitações. Não prometa exatamente uma vez sem evidência e configuração adequadas.
3. Para `spring-gcp-pubsub`, siga o README: Spring Boot Docker Compose é opcional, usa `start-only` e o tópico e assinatura precisam existir antes do subscriber. Preserve configuração por variáveis e não exponha credenciais.
4. Verifique o build e, quando a infraestrutura estiver disponível, publique uma mensagem e confirme o recebimento. Relate qualquer parte não testada.
