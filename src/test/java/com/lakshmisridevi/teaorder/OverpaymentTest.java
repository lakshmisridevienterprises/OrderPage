package com.lakshmisridevi.teaorder;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OverpaymentTest {
  @Test void customerOverpaymentCreatesCreditAfterPayingOutstanding(){
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;Customer c=new Customer();TeaOrder order=new TeaOrder();order.id=1L;order.total=new BigDecimal("100.00");
    when(em.find(Customer.class,5L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(c);when(em.find(TeaOrder.class,1L)).thenReturn(order);
    @SuppressWarnings("unchecked") TypedQuery<TeaOrder> orders=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("from TeaOrder"),eq(TeaOrder.class))).thenReturn(orders);when(orders.getResultList()).thenReturn(List.of(order));
    @SuppressWarnings("unchecked") TypedQuery<BigDecimal> amounts=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select coalesce"),eq(BigDecimal.class))).thenReturn(amounts);when(amounts.getSingleResult()).thenReturn(BigDecimal.ZERO);
    var result=api.customerPayment(5L,new PartialPayment(new BigDecimal("150.00"),PaymentMethod.CASH),()->"sales");assertEquals(0,new BigDecimal(result.get("balance")).signum());assertEquals(new BigDecimal("50.00"),c.creditBalance);assertEquals("RECEIVED",order.paymentStatus);
  }
  @Test void dispatchAppliesExistingCreditWithoutCreatingAnotherPayment(){
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;Customer c=new Customer();c.id=2L;c.creditBalance=new BigDecimal("50.00");TeaOrder o=new TeaOrder();o.id=5L;o.customer=c;o.fulfillmentStatus="OPEN";o.total=new BigDecimal("30.00");when(em.find(TeaOrder.class,5L)).thenReturn(o);when(em.find(Customer.class,2L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(c);
    SalesUser lineman=new SalesUser("lineman","hash");lineman.teamRole="LINEMEN";when(em.find(SalesUser.class,9L)).thenReturn(lineman);Product p=new Product();p.id=3L;p.stockQuantity=new BigDecimal("5");OrderLine line=new OrderLine();line.product=p;line.quantity=BigDecimal.ONE;line.unitPrice=new BigDecimal("30.00");when(em.find(Product.class,3L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(p);
    @SuppressWarnings("unchecked") TypedQuery<OrderLine> lines=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("from OrderLine"),eq(OrderLine.class))).thenReturn(lines);when(lines.getResultList()).thenReturn(List.of(line));
    api.dispatch(5L,new DispatchRequest(9L),()->"dispatcher");assertEquals(new BigDecimal("20.00"),c.creditBalance);assertEquals(new BigDecimal("30.00"),o.creditApplied);assertEquals("RECEIVED",o.paymentStatus);verify(em,never()).persist(isA(CustomerPayment.class));
  }
}
