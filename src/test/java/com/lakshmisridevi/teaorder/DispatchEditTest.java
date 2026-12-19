package com.lakshmisridevi.teaorder;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DispatchEditTest {
  @Test void rejectsInvalidQuantitiesAndEmptyOrder(){try(var f=jakarta.validation.Validation.buildDefaultValidatorFactory()){var v=f.getValidator();assertFalse(v.validate(new DispatchEditRequest(List.of(1L),List.of())).isEmpty());assertFalse(v.validate(new DispatchEditRequest(List.of(1L),List.of(new DispatchEditLine(1L,1L,BigDecimal.ZERO)))).isEmpty());}}
  @Test void preservesExistingPriceUsesDefaultForNewItemAndDoesNotChangeStock(){EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;TeaOrder order=new TeaOrder();order.id=8L;order.fulfillmentStatus="OPEN";Product a=new Product();a.id=1L;a.price=new BigDecimal("100");a.stockQuantity=new BigDecimal("4");Product b=new Product();b.id=2L;b.price=new BigDecimal("50");b.stockQuantity=new BigDecimal("5");OrderLine old=new OrderLine();old.id=10L;old.product=a;old.unitPrice=new BigDecimal("75");
    when(em.find(TeaOrder.class,8L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(order);when(em.find(Product.class,1L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(a);when(em.find(Product.class,2L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(b);@SuppressWarnings("unchecked") TypedQuery<OrderLine> q=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("from OrderLine"),eq(OrderLine.class))).thenReturn(q);when(q.getResultList()).thenReturn(List.of(old));Query delete=mock(Query.class,RETURNS_SELF);when(em.createQuery(startsWith("delete from OrderLine"))).thenReturn(delete);
    api.editDispatchItems(8L,new DispatchEditRequest(List.of(10L),List.of(new DispatchEditLine(10L,1L,new BigDecimal("2")),new DispatchEditLine(null,2L,new BigDecimal("1")))));ArgumentCaptor<Object> saved=ArgumentCaptor.forClass(Object.class);verify(em,times(2)).persist(saved.capture());assertEquals(new BigDecimal("75"),((OrderLine)saved.getAllValues().get(0)).unitPrice);assertEquals(new BigDecimal("50"),((OrderLine)saved.getAllValues().get(1)).unitPrice);assertEquals(new BigDecimal("200.00"),order.total);assertEquals(new BigDecimal("4"),a.stockQuantity);assertEquals(new BigDecimal("5"),b.stockQuantity);
  }
  @Test void rejectsStaleOrDispatchedOrder(){EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;TeaOrder order=new TeaOrder();order.fulfillmentStatus="OPEN";OrderLine old=new OrderLine();old.id=10L;when(em.find(TeaOrder.class,8L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(order);@SuppressWarnings("unchecked") TypedQuery<OrderLine> q=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("from OrderLine"),eq(OrderLine.class))).thenReturn(q);when(q.getResultList()).thenReturn(List.of(old));DispatchEditRequest request=new DispatchEditRequest(List.of(9L),List.of(new DispatchEditLine(null,1L,BigDecimal.ONE)));assertThrows(IllegalArgumentException.class,()->api.editDispatchItems(8L,request));order.fulfillmentStatus="DISPATCHED";assertThrows(IllegalArgumentException.class,()->api.editDispatchItems(8L,request));verify(em,never()).persist(any());}
}

