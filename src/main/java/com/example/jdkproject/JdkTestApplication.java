package com.example.jdkproject;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableFeignClients
@EnableScheduling
@SpringBootApplication
public class JdkTestApplication {
	public static void main(String[] args) {
		SpringApplication.run(JdkTestApplication.class, args);
	}
}
