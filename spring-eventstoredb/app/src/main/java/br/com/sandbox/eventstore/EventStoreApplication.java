package br.com.sandbox.eventstore;

import io.kurrent.dbclient.KurrentDBClient;
import io.kurrent.dbclient.KurrentDBConnectionString;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class EventStoreApplication {
    public static void main(String[] args) {
        SpringApplication.run(EventStoreApplication.class, args);
    }

    @Bean(destroyMethod = "")
    KurrentDBClient eventStoreClient(@Value("${app.eventstore.connection-string}") String connectionString) {
        return KurrentDBClient.create(KurrentDBConnectionString.parseOrThrow(connectionString));
    }

    @Bean
    org.springframework.beans.factory.DisposableBean closeEventStore(KurrentDBClient client) {
        return () -> client.shutdown().join();
    }
}
