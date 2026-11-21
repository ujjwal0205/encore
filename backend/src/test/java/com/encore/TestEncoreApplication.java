package com.encore;

import org.springframework.boot.SpringApplication;

public class TestEncoreApplication {

	public static void main(String[] args) {
		SpringApplication.from(EncoreApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
