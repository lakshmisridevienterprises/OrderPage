package com.lakshmisridevi.teaorder;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DeletionProtectionTest {
 @Test void customerWithBalanceCannotBeRemoved(){EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;Customer customer=new Customer();TeaOrder order=new TeaOrder();order.id=1L;order.total=BigDecimal.TEN;order.paymentStatus="PENDING";
 when(em.find(Customer.class,1L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(customer);@SuppressWarnings("unchecked") TypedQuery<TeaOrder> orders=mock(TypedQuery.class,RETURNS_SELF);@SuppressWarnings("unchecked") TypedQuery<BigDecimal> sum=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("from TeaOrder"),eq(TeaOrder.class))).thenReturn(orders);when(orders.getResultList()).thenReturn(List.of(order));when(em.createQuery(startsWith("select coalesce"),eq(BigDecimal.class))).thenReturn(sum);when(sum.getSingleResult()).thenReturn(BigDecimal.ZERO);assertThrows(IllegalArgumentException.class,()->api.deleteCustomer(1L));assertNotEquals(Boolean.TRUE,customer.archived);}
 @Test void productWithStockCannotBeRemoved(){EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;Product p=new Product();p.stockQuantity=new BigDecimal("2");when(em.find(Product.class,2L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(p);assertThrows(IllegalArgumentException.class,()->api.deleteProduct(2L));assertNotEquals(Boolean.TRUE,p.archived);}
}
