package com.lakshmisridevi.teaorder;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootApplication
public class TeaOrderApplication {
  public static void main(String[] args) { SpringApplication.run(TeaOrderApplication.class, args); }

  @Bean CommandLineRunner seed(OrderRepository orders) { return args -> orders.seedIfEmpty(); }
  @Bean CommandLineRunner demoUser(SalesUserRepository users, PasswordEncoder encoder,
      @Value("${app.demo-user.enabled:false}") boolean enabled) {
    return args -> { if (enabled && users.findByUsername("salesdemo").isEmpty())
      users.save(new SalesUser("salesdemo", encoder.encode("TeaDemo@2026"))); };
  }
}


