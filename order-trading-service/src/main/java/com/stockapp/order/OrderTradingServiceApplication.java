package com.stockapp.order;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class OrderTradingServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(OrderTradingServiceApplication.class, args);
    }
}
