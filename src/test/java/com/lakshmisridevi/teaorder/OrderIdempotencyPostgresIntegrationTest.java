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
  @Test void distinctBrowsersMustConfirmMatchingOpenOrderAndStaleConfirmationIsRejected() throws Exception {
    Long[] ids=tx.execute(s->{Town town=new Town("Browser test "+UUID.randomUUID());em.persist(town);Customer customer=new Customer("Browser customer","123","Address",town);em.persist(customer);Product product=new Product("Browser tea","1 kg",BigDecimal.TEN);product.stockQuantity=BigDecimal.TEN;em.persist(product);em.flush();return new Long[]{customer.id,product.id};});
    List<LineRequest> lines=List.of(new LineRequest(ids[1],BigDecimal.ONE,BigDecimal.TEN));
    CreateOrder left=new CreateOrder(ids[0],"first browser",lines,UUID.randomUUID()),right=new CreateOrder(ids[0],"second browser",lines,UUID.randomUUID());
    ExecutorService pool=Executors.newFixedThreadPool(2);CountDownLatch start=new CountDownLatch(1);
    try {
      Future<Object> a=pool.submit(()->{start.await();try{return api.create(left,()->"seller1");}catch(MatchingOpenOrderException e){return e;}});
      Future<Object> b=pool.submit(()->{start.await();try{return api.create(right,()->"seller2");}catch(MatchingOpenOrderException e){return e;}});
      start.countDown();Object first=a.get(45,TimeUnit.SECONDS),second=b.get(45,TimeUnit.SECONDS);
      assertTrue((first instanceof OrderResponse && second instanceof MatchingOpenOrderException)||(second instanceof OrderResponse && first instanceof MatchingOpenOrderException));
      OrderResponse existing=(OrderResponse)(first instanceof OrderResponse?first:second);MatchingOpenOrderException warning=(MatchingOpenOrderException)(first instanceof MatchingOpenOrderException?first:second);
      assertEquals(List.of(existing.id()),warning.matches.stream().map(DuplicateOrderMatch::id).toList());
      CreateOrder rejected=first instanceof MatchingOpenOrderException?left:right;String user=first instanceof MatchingOpenOrderException?"seller1":"seller2";
      CreateOrder confirmed=new CreateOrder(ids[0],rejected.notes(),lines,rejected.requestId(),List.of(existing.id()));
      OrderResponse other=api.create(confirmed,()->user);assertNotEquals(existing.id(),other.id());assertEquals(other.id(),api.create(confirmed,()->user).id());
      CreateOrder stale=new CreateOrder(ids[0],"third",lines,UUID.randomUUID(),List.of(existing.id()));
      MatchingOpenOrderException changed=assertThrows(MatchingOpenOrderException.class,()->api.create(stale,()->"seller3"));assertEquals(2,changed.matches.size());
      tx.executeWithoutResult(s->{em.find(TeaOrder.class,existing.id()).fulfillmentStatus="DISPATCHED";em.find(TeaOrder.class,other.id()).fulfillmentStatus="DISPATCHED";});
      assertNotNull(api.create(new CreateOrder(ids[0],"after dispatch",lines,UUID.randomUUID()),()->"seller3").id());
    } finally {pool.shutdownNow();}
  }
}
