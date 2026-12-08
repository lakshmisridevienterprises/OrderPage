package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderAttributionTest {
  @Test void newOrderRecordsAuthenticatedSalespersonAndPendingPayment() {
    EntityManager em=mock(EntityManager.class); ApiController api=new ApiController();api.em=em;
    Customer customer=new Customer();Product product=new Product();product.price=new BigDecimal("100.00");
    when(em.find(Customer.class,1L)).thenReturn(customer);when(em.find(Product.class,2L)).thenReturn(product);
    api.create(new CreateOrder(1L,"",List.of(new LineRequest(2L,2,new BigDecimal("75.00")))),()->"salesperson");
    ArgumentCaptor<Object> saved=ArgumentCaptor.forClass(Object.class);verify(em,times(2)).persist(saved.capture());
    TeaOrder order=(TeaOrder)saved.getAllValues().get(0);assertEquals("salesperson",order.createdBy);assertEquals("PENDING",order.paymentStatus);assertEquals(new BigDecimal("150.00"),order.total);
  }
  @Test void receivedPaymentUsesAuthenticatedUserAndRejectsRepeat() {
    EntityManager em=mock(EntityManager.class); Query q=mock(Query.class,RETURNS_SELF);ApiController api=new ApiController();api.em=em;
    when(em.createQuery(startsWith("update TeaOrder"))).thenReturn(q);when(q.executeUpdate()).thenReturn(1,0);
    api.receive(7L,new ReceivePayment(PaymentMethod.UPI),()->"receiver");verify(q).setParameter("user","receiver");verify(q).setParameter("method","UPI");
    assertThrows(IllegalArgumentException.class,()->api.receive(7L,new ReceivePayment(PaymentMethod.CASH),()->"receiver"));
  }
  @Test void paymentTypeIsRequired() {
    try (var factory=jakarta.validation.Validation.buildDefaultValidatorFactory()) {
      assertFalse(factory.getValidator().validate(new ReceivePayment(null)).isEmpty());
      assertTrue(factory.getValidator().validate(new ReceivePayment(PaymentMethod.CASH)).isEmpty());
      assertTrue(factory.getValidator().validate(new ReceivePayment(PaymentMethod.UPI)).isEmpty());
    }
  }
}

