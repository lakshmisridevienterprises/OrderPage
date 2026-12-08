package com.lakshmisridevi.teaorder;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class TeaOrderApplication {
  public static void main(String[] args) { SpringApplication.run(TeaOrderApplication.class, args); }

  @Bean CommandLineRunner seed(OrderRepository orders) { return args -> orders.seedIfEmpty(); }
}


