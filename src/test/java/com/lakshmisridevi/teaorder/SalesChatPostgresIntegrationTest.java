package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest @Transactional
@EnabledIfEnvironmentVariable(named="PNL_POSTGRES_INTEGRATION",matches="true")
class SalesChatPostgresIntegrationTest {
  @Autowired EntityManager em;
  @Autowired SalesInsightsService insights;
  @Autowired LocalSalesQuestionInterpreter interpreter;
  @Test void countsActiveCustomersAndReportsStockByRecordedUnit(){
    long before=em.createQuery("select count(c) from Customer c where coalesce(c.archived,false)=false",Long.class).getSingleResult();
    Town town=new Town("Chat test "+UUID.randomUUID());em.persist(town);Customer active=new Customer("Active","1","Address",town),archived=new Customer("Archived","2","Address",town);archived.archived=true;em.persist(active);em.persist(archived);
    String unique="ChatTea"+UUID.randomUUID().toString().substring(0,8);Product kg=new Product(unique,"kg",BigDecimal.TEN);kg.category="ChatCategory";kg.stockQuantity=new BigDecimal("3.500");Product boxes=new Product(unique,"boxes",BigDecimal.TEN);boxes.category="ChatCategory";boxes.stockQuantity=new BigDecimal("2");Product inactive=new Product(unique,"litres",BigDecimal.TEN);inactive.archived=true;em.persist(kg);em.persist(boxes);em.persist(inactive);em.flush();
    String count=insights.answer(interpreter.interpret("Total customers",null)).message();assertTrue(count.contains((before+1)+" active customers"));
    String answer=insights.answer(interpreter.interpret("Stock of "+unique,null)).message();assertTrue(answer.contains(unique+" (kg): 3.5 kg"));assertTrue(answer.contains(unique+" (boxes): 2 boxes"));assertFalse(answer.contains("(litres)"));
    String category=insights.answer(new SalesInsightPlan("stock",LocalDate.now(),LocalDate.now(),null,"chatcategory")).message();assertTrue(category.contains(unique));
    assertTrue(insights.answer(new SalesInsightPlan("stock",LocalDate.now(),LocalDate.now(),null,"not-a-real-product-123")).message().contains("could not find"));
  }
}
