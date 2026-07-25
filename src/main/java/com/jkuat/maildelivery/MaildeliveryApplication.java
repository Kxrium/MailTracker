package com.jkuat.maildelivery;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MaildeliveryApplication {

	public static void main(String[] args) {
		SpringApplication.run(MaildeliveryApplication.class, args);
	}

}
