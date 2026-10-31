package br.com.sandbox.publisher;

import com.google.cloud.spring.pubsub.core.PubSubTemplate;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
@RestController
public class PublisherApplication {
    private final PubSubTemplate pubSub;
    private final String topic;

    public PublisherApplication(PubSubTemplate pubSub, @Value("${app.pubsub.topic}") String topic) {
        this.pubSub = pubSub;
        this.topic = topic;
    }

    @PostMapping("/messages")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, String> publish(@RequestBody String message) throws ExecutionException, InterruptedException {
        if (message.isBlank()) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "A mensagem não pode estar vazia");
        }
        String messageId = pubSub.publish(topic, message).get();
        return Map.of("messageId", messageId);
    }

    public static void main(String[] args) {
        SpringApplication.run(PublisherApplication.class, args);
    }
}
