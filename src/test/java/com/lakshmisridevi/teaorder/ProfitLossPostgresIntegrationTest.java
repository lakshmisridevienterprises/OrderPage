package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest @Transactional
@EnabledIfEnvironmentVariable(named="PNL_POSTGRES_INTEGRATION",matches="true")
class ProfitLossPostgresIntegrationTest {
  @Autowired EntityManager em;
  @Autowired ExpenseController expenses;
  @Autowired ProfitLossService profit;
  @Test void persistsPaidExpenseAndCalculatesWeightedStockCost(){
    LocalDate date=LocalDate.now(ZoneId.of("Asia/Kolkata"));Town town=new Town("Test town");em.persist(town);Customer customer=new Customer("Test customer","123","Test address",town);em.persist(customer);
    Product p=new Product("Test product","1 kg",new BigDecimal("30.00"));p.stockQuantity=new BigDecimal("16.000");em.persist(p);
    TeaOrder order=new TeaOrder();order.customer=customer;order.total=new BigDecimal("120.00");order.createdAt=date.atTime(10,0);order.dispatchedAt=date.atTime(11,0);order.fulfillmentStatus="DISPATCHED";em.persist(order);
    TeaOrder unknown=new TeaOrder();unknown.customer=customer;unknown.total=new BigDecimal("999.00");unknown.createdAt=date.atTime(9,0);unknown.fulfillmentStatus=null;em.persist(unknown);
    OrderLine line=new OrderLine();line.order=order;line.product=p;line.quantity=new BigDecimal("4.000");line.unitPrice=new BigDecimal("30.00");line.lineTotal=new BigDecimal("120.00");em.persist(line);
    movement(p,"PURCHASE","10","10",null,date);movement(p,"PURCHASE","10","20",null,date);movement(p,"SALE","4","30",order,date);em.flush();
    ExpenseRequest input=new ExpenseRequest(UUID.randomUUID(),"Fuel","Test expense",new BigDecimal("20.00"),date,ExpenseMethod.CASH);
    ExpenseView saved=expenses.create(input,()->"integration-test");assertNotNull(saved.id());assertEquals(saved.id(),expenses.create(input,()->"integration-test").id());
    ProfitLossView result=profit.report(date,date);assertTrue(result.complete());assertEquals(1,result.unconfirmedOrders());assertEquals(0,new BigDecimal("120.00").compareTo(result.sales()));assertEquals(0,new BigDecimal("60.00").compareTo(result.costOfGoods()));assertEquals(0,new BigDecimal("20.00").compareTo(result.paidExpenses()));assertEquals(0,new BigDecimal("40.00").compareTo(result.netProfit()));
  }
  private void movement(Product p,String type,String qty,String price,TeaOrder order,LocalDate date){StockMovement m=new StockMovement();m.product=p;m.movementType=type;m.quantity=new BigDecimal(qty);m.unitPrice=new BigDecimal(price);m.saleOrder=order;m.transactionDate=date;em.persist(m);}
}
