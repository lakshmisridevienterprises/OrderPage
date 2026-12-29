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
class ProductHistoryPostgresIntegrationTest {
  @Autowired EntityManager em;
  @Autowired ProductHistoryController controller;
  @Test void returnsOnlyTheSelectedProductsPurchasesAndSales(){
    Product product=new Product("History tea","1 kg",new BigDecimal("20"));product.stockQuantity=new BigDecimal("7");em.persist(product);Product other=new Product("Other tea","boxes",BigDecimal.ONE);em.persist(other);
    Town town=new Town("History "+UUID.randomUUID());em.persist(town);Customer customer=new Customer("Customer A","123","Address",town);em.persist(customer);
    TeaOrder order=new TeaOrder();order.customer=customer;order.fulfillmentStatus="DISPATCHED";em.persist(order);
    StockMovement purchase=new StockMovement();purchase.product=product;purchase.movementType="PURCHASE";purchase.partyName="Supplier A";purchase.quantity=BigDecimal.TEN;purchase.unitPrice=new BigDecimal("12.50");purchase.transactionDate=LocalDate.of(2026,12,1);purchase.createdBy="buyer";em.persist(purchase);
    StockMovement sale=new StockMovement();sale.product=product;sale.saleOrder=order;sale.movementType="SALE";sale.partyName="Customer A";sale.quantity=new BigDecimal("3");sale.unitPrice=new BigDecimal("20");sale.transactionDate=LocalDate.of(2026,12,2);sale.createdBy="dispatcher";em.persist(sale);
    StockMovement ignored=new StockMovement();ignored.product=other;ignored.movementType="PURCHASE";ignored.quantity=BigDecimal.ONE;em.persist(ignored);em.flush();em.clear();
    ProductHistory result=controller.history(product.id);assertEquals("History tea",result.name());assertEquals(0,new BigDecimal("7").compareTo(result.stock()));assertEquals("1 kg",result.unit());assertEquals(2,result.movements().size());
    ProductMovement sent=result.movements().get(0),bought=result.movements().get(1);assertEquals("SALE",sent.type());assertEquals("Customer A",sent.party());assertEquals(order.id,sent.orderId());assertEquals(0,new BigDecimal("3").compareTo(sent.quantity()));assertEquals("Supplier A",bought.party());assertEquals(0,new BigDecimal("12.50").compareTo(bought.unitPrice()));
    assertThrows(org.springframework.web.server.ResponseStatusException.class,()->controller.history(-1L));
  }
}
