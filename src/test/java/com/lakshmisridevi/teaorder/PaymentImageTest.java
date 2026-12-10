package com.lakshmisridevi.teaorder;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentImageTest {
  @Test void imageIsSavedWithThePaymentAndInvalidUploadsAreRejected() throws Exception {
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;
    byte[] png={(byte)137,80,78,71,13,10,26,10,1};
    MockMultipartFile image=new MockMultipartFile("image","receipt.png","image/png",png);
    assertThrows(IllegalArgumentException.class,()->api.customerPaymentWithImage(1L,new PartialPayment(BigDecimal.ONE,PaymentMethod.CASH),image,()->"seller"));
    assertThrows(IllegalArgumentException.class,()->ApiController.paymentImageType("not an image".getBytes()));
    verify(em,never()).persist(any());
    Customer customer=new Customer();TeaOrder order=new TeaOrder();order.id=4L;order.total=new BigDecimal("100.00");
    when(em.find(Customer.class,1L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(customer);
    @SuppressWarnings("unchecked") TypedQuery<TeaOrder> orders=mock(TypedQuery.class,RETURNS_SELF);
    @SuppressWarnings("unchecked") TypedQuery<BigDecimal> amounts=mock(TypedQuery.class,RETURNS_SELF);
    when(em.createQuery(startsWith("from TeaOrder"),eq(TeaOrder.class))).thenReturn(orders);when(orders.getResultList()).thenReturn(List.of(order));
    when(em.createQuery(startsWith("select coalesce"),eq(BigDecimal.class))).thenReturn(amounts);when(amounts.getSingleResult()).thenReturn(BigDecimal.ZERO);
    doAnswer(call->{Object value=call.getArgument(0);if(value instanceof CustomerPayment payment)payment.id=42L;return null;}).when(em).persist(any());
    var result=api.customerPaymentWithImage(1L,new PartialPayment(new BigDecimal("20.00"),PaymentMethod.UPI),image,()->"seller");
    assertEquals("42",result.get("receiptId"));assertEquals("80.00",result.get("balance"));
    var captured=org.mockito.ArgumentCaptor.forClass(PaymentImage.class);verify(em).persist(captured.capture());assertEquals(42L,captured.getValue().id);assertArrayEquals(png,captured.getValue().imageData);assertEquals("image/png",captured.getValue().contentType);
  }
}
