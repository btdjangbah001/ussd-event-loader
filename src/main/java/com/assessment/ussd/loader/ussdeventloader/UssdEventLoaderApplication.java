package com.assessment.ussd.loader.ussdeventloader;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class UssdEventLoaderApplication {

    public static void main(String[] args) {
        SpringApplication.run(UssdEventLoaderApplication.class, args);
    }

}
