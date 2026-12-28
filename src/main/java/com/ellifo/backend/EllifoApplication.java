package com.ellifo.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class EllifoApplication {
    public static void main(String[] args) {
        SpringApplication.run(EllifoApplication.class, args);
    }
}
