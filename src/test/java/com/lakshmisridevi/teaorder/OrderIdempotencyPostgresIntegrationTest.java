package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@EnabledIfEnvironmentVariable(named="PNL_POSTGRES_INTEGRATION",matches="true")
class OrderIdempotencyPostgresIntegrationTest {
  @Autowired EntityManager em;
  @Autowired ApiController api;
  @Autowired TransactionTemplate tx;

  @Test void concurrentSubmissionsAndRetryCreateOnlyOneOrder() throws Exception {
    Long[] ids=tx.execute(s->{Town town=new Town("Idempotency "+UUID.randomUUID());em.persist(town);Customer customer=new Customer("Test customer","123","Address",town);em.persist(customer);Product product=new Product("Test tea","1 kg",BigDecimal.TEN);product.stockQuantity=BigDecimal.TEN;em.persist(product);em.flush();return new Long[]{customer.id,product.id};});
    UUID key=UUID.randomUUID();CreateOrder request=new CreateOrder(ids[0],"test",List.of(new LineRequest(ids[1],BigDecimal.ONE,BigDecimal.TEN)),key);
    ExecutorService pool=Executors.newFixedThreadPool(2);CountDownLatch start=new CountDownLatch(1);
    try {
      Callable<OrderResponse> submit=()->{start.await();return api.create(request,()->"seller");};
      Future<OrderResponse> first=pool.submit(submit),second=pool.submit(submit);start.countDown();
      OrderResponse a=first.get(30,TimeUnit.SECONDS),b=second.get(30,TimeUnit.SECONDS);
      assertEquals(a.id(),b.id());assertEquals(a.id(),api.create(request,()->"seller").id());
      assertThrows(org.springframework.web.server.ResponseStatusException.class,()->api.create(new CreateOrder(ids[0],"changed",request.lines(),key),()->"seller"));
      assertThrows(org.springframework.web.server.ResponseStatusException.class,()->api.create(request,()->"other"));
      assertThrows(IllegalArgumentException.class,()->api.create(new CreateOrder(ids[0],"test",request.lines()),()->"seller"));
      tx.executeWithoutResult(s->{assertEquals(1L,em.createQuery("select count(o) from TeaOrder o where o.requestKey=:key",Long.class).setParameter("key",key.toString()).getSingleResult());assertEquals(1L,em.createQuery("select count(l) from OrderLine l where l.order.id=:id",Long.class).setParameter("id",a.id()).getSingleResult());assertEquals(0,BigDecimal.TEN.compareTo(em.find(Product.class,ids[1]).stockQuantity));});
    } finally {pool.shutdownNow();}
  }
}
