package com.b204.datame;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class DatameApplication {

	public static void main(String[] args) {
		SpringApplication.run(DatameApplication.class, args);
	}

}
