package com.lakshmisridevi.teaorder;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LinemanOrderPaymentTest {
  @Test void recordsPartialPaymentAgainstOnlySelectedOrder() throws Exception {
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;Customer customer=new Customer();customer.id=2L;TeaOrder order=new TeaOrder();order.id=5L;order.customer=customer;order.total=new BigDecimal("100.00");order.fulfillmentStatus="DISPATCHED";order.paymentStatus="PARTIAL";
    when(em.find(TeaOrder.class,5L)).thenReturn(order);when(em.find(Customer.class,2L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(customer);
    @SuppressWarnings("unchecked") TypedQuery<CustomerPayment> lookup=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("from CustomerPayment p where p.requestKey"),eq(CustomerPayment.class))).thenReturn(lookup);when(lookup.getResultList()).thenReturn(List.of());
    @SuppressWarnings("unchecked") TypedQuery<BigDecimal> sum=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select coalesce(sum(a.amount)"),eq(BigDecimal.class))).thenReturn(sum);when(sum.getSingleResult()).thenReturn(new BigDecimal("20.00"));
    doAnswer(i->{Object obj=i.getArgument(0);if(obj instanceof CustomerPayment p)p.id=50L;return null;}).when(em).persist(any());UUID key=UUID.randomUUID();var result=api.orderPayment(5L,new LinemanPaymentRequest(new BigDecimal("30.00"),PaymentMethod.CASH,key),null,()->"lineman");
    ArgumentCaptor<Object> saved=ArgumentCaptor.forClass(Object.class);verify(em,times(2)).persist(saved.capture());CustomerPayment payment=(CustomerPayment)saved.getAllValues().get(0);PaymentAllocation allocation=(PaymentAllocation)saved.getAllValues().get(1);assertSame(order,allocation.saleOrder);assertEquals("lineman",payment.receivedBy);assertEquals(key.toString(),payment.requestKey);assertEquals(new BigDecimal("30.00"),allocation.amount);assertEquals("PARTIAL",order.paymentStatus);assertEquals("50.00",result.get("balance"));assertEquals("50",result.get("receiptId"));
  }
  @Test void blocksPaymentsForUndispatchedOrAlreadyPaidOrders(){ApiController api=new ApiController();TeaOrder order=new TeaOrder();order.fulfillmentStatus="OPEN";order.paymentStatus="PENDING";assertThrows(IllegalArgumentException.class,()->{EntityManager em=mock(EntityManager.class);api.em=em;when(em.find(TeaOrder.class,1L)).thenReturn(order);api.orderPaymentBalance(1L);});}
  @Test void retryWithSameRequestIdDoesNotCreateAnotherPayment() throws Exception {EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;Customer customer=new Customer();customer.id=2L;TeaOrder order=new TeaOrder();order.id=5L;order.customer=customer;order.total=new BigDecimal("30.00");order.fulfillmentStatus="DISPATCHED";order.paymentStatus="RECEIVED";CustomerPayment paid=new CustomerPayment();paid.id=50L;paid.customer=customer;paid.amount=new BigDecimal("30.00");paid.method="CASH";UUID key=UUID.randomUUID();when(em.find(TeaOrder.class,5L)).thenReturn(order);when(em.find(Customer.class,2L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(customer);@SuppressWarnings("unchecked") TypedQuery<CustomerPayment> lookup=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("from CustomerPayment p where p.requestKey"),eq(CustomerPayment.class))).thenReturn(lookup);when(lookup.getResultList()).thenReturn(List.of(paid));@SuppressWarnings("unchecked") TypedQuery<Long> count=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select count(a) from PaymentAllocation"),eq(Long.class))).thenReturn(count);when(count.getSingleResult()).thenReturn(1L);var result=api.orderPayment(5L,new LinemanPaymentRequest(new BigDecimal("30.00"),PaymentMethod.CASH,key),null,()->"lineman");assertEquals("50",result.get("receiptId"));assertEquals("0",result.get("balance"));verify(em,never()).persist(any());}
  @Test void linemanCannotReadAnotherUsersReceipt(){EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;CustomerPayment paid=new CustomerPayment();paid.requestKey=UUID.randomUUID().toString();paid.receivedBy="other";@SuppressWarnings("unchecked") TypedQuery<CustomerPayment> q=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select p from CustomerPayment p join fetch"),eq(CustomerPayment.class))).thenReturn(q);when(q.getResultList()).thenReturn(List.of(paid));assertThrows(IllegalArgumentException.class,()->api.linemanReceipt(5L,()->"lineman"));}
}
