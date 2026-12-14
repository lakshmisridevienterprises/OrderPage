package com.lakshmisridevi.teaorder;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class TeaOrderApplication {
  public static void main(String[] args) { SpringApplication.run(TeaOrderApplication.class, args); }

  @Bean CommandLineRunner seed(OrderRepository orders) { return args -> orders.seedIfEmpty(); }
  @Bean CommandLineRunner seedCategories(org.springframework.jdbc.core.JdbcTemplate jdbc) { return args -> {
    jdbc.update("insert into product_category (name, normalized_name) values ('Tea Powder','tea powder'),('Ghee','ghee') on conflict (normalized_name) do nothing");
    jdbc.update("insert into product_category (name, normalized_name) select min(trim(regexp_replace(category, '\\s+', ' ', 'g'))), lower(trim(regexp_replace(category, '\\s+', ' ', 'g'))) from product where category is not null and trim(category) <> '' group by lower(trim(regexp_replace(category, '\\s+', ' ', 'g'))) on conflict (normalized_name) do nothing");
    jdbc.update("update product p set category=c.name from product_category c where p.category is not null and lower(trim(regexp_replace(p.category, '\\s+', ' ', 'g')))=c.normalized_name and p.category<>c.name");
  }; }
}

