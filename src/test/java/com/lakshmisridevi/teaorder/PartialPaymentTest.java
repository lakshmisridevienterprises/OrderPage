package com.lakshmisridevi.teaorder;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PartialPaymentTest {
  @Test void allocatesOldestFirstAndRejectsOverpayment(){
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;Customer c=new Customer();TeaOrder first=new TeaOrder(),second=new TeaOrder();first.id=1L;first.total=new BigDecimal("100.00");second.id=2L;second.total=new BigDecimal("80.00");
    when(em.find(Customer.class,5L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(c);
    @SuppressWarnings("unchecked") TypedQuery<TeaOrder> orders=mock(TypedQuery.class,RETURNS_SELF);
    @SuppressWarnings("unchecked") TypedQuery<BigDecimal> amounts=mock(TypedQuery.class,RETURNS_SELF);
    when(em.createQuery(startsWith("from TeaOrder"),eq(TeaOrder.class))).thenReturn(orders);when(orders.getResultList()).thenReturn(List.of(first,second));when(em.createQuery(startsWith("select coalesce"),eq(BigDecimal.class))).thenReturn(amounts);when(amounts.getSingleResult()).thenReturn(BigDecimal.ZERO);
    assertThrows(IllegalArgumentException.class,()->api.customerPayment(5L,new PartialPayment(new BigDecimal("181.00"),PaymentMethod.CASH),()->"seller"));verify(em,never()).persist(any());
    var result=api.customerPayment(5L,new PartialPayment(new BigDecimal("120.00"),PaymentMethod.UPI),()->"seller");assertEquals("60.00",result.get("balance"));assertEquals("RECEIVED",first.paymentStatus);assertEquals("PARTIAL",second.paymentStatus);verify(em,times(3)).persist(any());
  }
}
