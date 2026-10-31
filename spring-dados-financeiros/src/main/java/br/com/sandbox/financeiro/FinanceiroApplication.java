package br.com.sandbox.financeiro;

import io.kurrent.dbclient.KurrentDBClient;
import io.kurrent.dbclient.KurrentDBConnectionString;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class FinanceiroApplication {
    public static void main(String[] args) { SpringApplication.run(FinanceiroApplication.class, args); }

    @Bean(destroyMethod = "")
    KurrentDBClient kurrentDBClient(@Value("${app.eventstore.connection-string}") String connectionString) {
        return KurrentDBClient.create(KurrentDBConnectionString.parseOrThrow(connectionString));
    }

    @Bean
    DisposableBean closeKurrentDB(KurrentDBClient client) { return () -> client.shutdown().join(); }
}
