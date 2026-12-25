package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest @Transactional
@EnabledIfEnvironmentVariable(named="PNL_POSTGRES_INTEGRATION",matches="true")
class OrderCustomerPostgresIntegrationTest {
  @Autowired EntityManager em;
  @Autowired ApiController api;
  @Test void changesCustomersWithAuditAndLeavesStockIntact(){
    Town a=new Town("Town A"),b=new Town("Town B");em.persist(a);em.persist(b);Customer old=new Customer("Old Customer","123","Address",a),next=new Customer("New Customer","456","Address",b);em.persist(old);em.persist(next);Product p=new Product("Tea","1 kg",new BigDecimal("10"));p.stockQuantity=new BigDecimal("8");em.persist(p);
    TeaOrder open=new TeaOrder();open.customer=old;open.fulfillmentStatus="OPEN";open.paymentStatus="NOT_DISPATCHED";open.createdBy="seller";em.persist(open);OrderLine line=new OrderLine();line.order=open;line.product=p;line.quantity=BigDecimal.ONE;line.unitPrice=BigDecimal.TEN;line.lineTotal=BigDecimal.TEN;em.persist(line);
    TeaOrder sent=new TeaOrder();sent.customer=old;sent.fulfillmentStatus="DISPATCHED";sent.paymentStatus="PENDING";sent.total=BigDecimal.TEN;em.persist(sent);StockMovement movement=new StockMovement();movement.product=p;movement.saleOrder=sent;movement.movementType="SALE";movement.partyName=old.name;movement.quantity=BigDecimal.ONE;movement.unitPrice=BigDecimal.TEN;movement.transactionDate=LocalDate.now();em.persist(movement);em.flush();
    api.editOrder(open.id,new CreateOrder(next.id,"changed",List.of(new LineRequest(p.id,BigDecimal.ONE,BigDecimal.TEN))),()->"editor");
    api.changeDispatchedCustomer(sent.id,new ChangeOrderCustomer(next.id),()->"editor");em.flush();em.clear();
    assertEquals(next.id,em.find(TeaOrder.class,open.id).customer.id);assertEquals("seller",em.find(TeaOrder.class,open.id).createdBy);assertEquals(next.id,em.find(TeaOrder.class,sent.id).customer.id);assertEquals(0,new BigDecimal("8").compareTo(em.find(Product.class,p.id).getStockQuantity()));assertEquals("New Customer",em.find(StockMovement.class,movement.id).partyName);
    assertEquals(2L,em.createQuery("select count(c) from OrderCustomerChange c where c.changedBy=:name",Long.class).setParameter("name","editor").getSingleResult());
    TeaOrder paid=em.find(TeaOrder.class,sent.id);paid.paymentStatus="PARTIAL";em.flush();assertThrows(IllegalArgumentException.class,()->api.changeDispatchedCustomer(sent.id,new ChangeOrderCustomer(old.id),()->"editor"));
  }
}
