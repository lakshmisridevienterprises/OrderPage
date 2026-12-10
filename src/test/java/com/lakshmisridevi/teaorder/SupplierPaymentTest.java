package com.lakshmisridevi.teaorder;
import jakarta.persistence.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class SupplierPaymentTest {
 @Test void supplierPaymentReducesBalanceAndRejectsOverpayment(){EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;Supplier supplier=new Supplier();when(em.find(Supplier.class,1L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(supplier);
 @SuppressWarnings("unchecked") TypedQuery<BigDecimal> billed=mock(TypedQuery.class,RETURNS_SELF);@SuppressWarnings("unchecked") TypedQuery<BigDecimal> paid=mock(TypedQuery.class,RETURNS_SELF);
 when(em.createQuery(startsWith("select coalesce(sum(m.purchaseAmount)"),eq(BigDecimal.class))).thenReturn(billed);when(em.createQuery(startsWith("select coalesce(sum(p.amount)"),eq(BigDecimal.class))).thenReturn(paid);when(billed.getSingleResult()).thenReturn(new BigDecimal("1000.00"));when(paid.getSingleResult()).thenReturn(new BigDecimal("200.00"));
 assertThrows(IllegalArgumentException.class,()->api.supplierPayment(1L,new PartialPayment(new BigDecimal("801.00"),PaymentMethod.CASH),()->"owner"));verify(em,never()).persist(any());var response=api.supplierPayment(1L,new PartialPayment(new BigDecimal("300.00"),PaymentMethod.UPI),()->"owner");assertEquals("500.00",response.get("balance"));verify(em).persist(isA(SupplierPayment.class));}
}
