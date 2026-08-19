package com.fastbi.api.fastbiapi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FastBIApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(FastBIApiApplication.class, args);
    }
}