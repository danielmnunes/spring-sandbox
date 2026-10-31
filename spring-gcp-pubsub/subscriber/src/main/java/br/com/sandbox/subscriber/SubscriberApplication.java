package br.com.sandbox.subscriber;

import com.google.cloud.spring.pubsub.core.PubSubTemplate;
import com.google.cloud.spring.pubsub.support.BasicAcknowledgeablePubsubMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class SubscriberApplication {
    private static final Logger log = LoggerFactory.getLogger(SubscriberApplication.class);

    @Bean
    CommandLineRunner subscribe(PubSubTemplate pubSub, @Value("${app.pubsub.subscription}") String subscription) {
        return args -> pubSub.subscribe(subscription, SubscriberApplication::handleMessage);
    }

    private static void handleMessage(BasicAcknowledgeablePubsubMessage message) {
        try {
            log.info("Mensagem recebida: {}", message.getPubsubMessage().getData().toStringUtf8());
            message.ack();
        } catch (RuntimeException e) {
            log.error("Erro ao processar mensagem", e);
            message.nack();
        }
    }

    public static void main(String[] args) {
        SpringApplication.run(SubscriberApplication.class, args);
    }
}
