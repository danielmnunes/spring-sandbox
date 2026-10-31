package br.com.sandbox.payments;

import org.springframework.boot.SpringApplication;

public class TestSpringIdempotentPaymentsApplication {

	public static void main(String[] args) {
		SpringApplication.from(SpringIdempotentPaymentsApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
