package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderAttributionTest {
  @Test void dispatchRejectsDisabledOrNonLineman(){EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;TeaOrder order=new TeaOrder();order.fulfillmentStatus="OPEN";order.customer=new Customer();order.customer.id=1L;when(em.find(TeaOrder.class,5L)).thenReturn(order);when(em.find(Customer.class,1L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(order.customer);SalesUser user=new SalesUser("user","hash");user.teamRole="Sales Office";when(em.find(SalesUser.class,9L)).thenReturn(user);assertThrows(IllegalArgumentException.class,()->api.dispatch(5L,new DispatchRequest(9L),()->"dispatcher"));user.teamRole="LINEMEN";user.accountEnabled=false;assertThrows(IllegalArgumentException.class,()->api.dispatch(5L,new DispatchRequest(9L),()->"dispatcher"));verify(em,never()).persist(any());}
  @Test void fractionalOrderKeepsStockAndRoundsMoney() {
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;Customer customer=new Customer();Product product=new Product();product.price=new BigDecimal("101.00");product.stockQuantity=new BigDecimal("2.000");
    when(em.find(Customer.class,1L,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)).thenReturn(customer);when(em.find(Product.class,2L,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)).thenReturn(product);
    OrderResponse result=api.create(new CreateOrder(1L,"",List.of(new LineRequest(2L,new BigDecimal("0.5"),null))),()->"seller");
    assertEquals(0,new BigDecimal("2.000").compareTo(product.stockQuantity));assertEquals(new BigDecimal("50.50"),result.total());
  }
  @Test void newOrderRecordsAuthenticatedSalespersonAndPendingPayment() {
    EntityManager em=mock(EntityManager.class); ApiController api=new ApiController();api.em=em;
    Customer customer=new Customer();Product product=new Product();product.price=new BigDecimal("100.00");product.stockQuantity=new BigDecimal("10");
    when(em.find(Customer.class,1L,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)).thenReturn(customer);when(em.find(Product.class,2L,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)).thenReturn(product);
    api.create(new CreateOrder(1L,"",List.of(new LineRequest(2L,new BigDecimal("2"),new BigDecimal("75.00")))),()->"salesperson");
    ArgumentCaptor<Object> saved=ArgumentCaptor.forClass(Object.class);verify(em,times(2)).persist(saved.capture());
    TeaOrder order=(TeaOrder)saved.getAllValues().get(0);assertEquals("salesperson",order.createdBy);assertEquals("NOT_DISPATCHED",order.paymentStatus);assertEquals("OPEN",order.fulfillmentStatus);assertEquals(new BigDecimal("150.00"),order.total);
  }
  @Test void insufficientStockAllowsOrderWithoutReducingStock() {
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;Customer customer=new Customer();Product product=new Product();product.name="Tea";product.stockQuantity=new BigDecimal("3");
    when(em.find(Customer.class,1L,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)).thenReturn(customer);when(em.find(Product.class,2L,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)).thenReturn(product);
    api.create(new CreateOrder(1L,"",List.of(new LineRequest(2L,new BigDecimal("2"),BigDecimal.ONE),new LineRequest(2L,new BigDecimal("2"),BigDecimal.ONE))),()->"seller");
    assertEquals(new BigDecimal("3"),product.stockQuantity);verify(em,times(3)).persist(any());
  }
  @Test void dispatchChecksCombinedStockAndCannotRunTwice(){
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;TeaOrder order=new TeaOrder();order.fulfillmentStatus="OPEN";order.customer=new Customer();order.customer.id=1L;order.customer.name="Customer";order.total=new BigDecimal("4.00");Product product=new Product();product.id=2L;product.name="Tea";product.stockQuantity=new BigDecimal("3");OrderLine a=new OrderLine();a.product=product;a.quantity=new BigDecimal("2");a.unitPrice=BigDecimal.ONE;OrderLine b=new OrderLine();b.product=product;b.quantity=new BigDecimal("2");b.unitPrice=BigDecimal.ONE;
    when(em.find(TeaOrder.class,5L)).thenReturn(order);when(em.find(Customer.class,1L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(order.customer);when(em.find(Product.class,2L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(product);@SuppressWarnings("unchecked") jakarta.persistence.TypedQuery<OrderLine> lines=mock(jakarta.persistence.TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("from OrderLine"),eq(OrderLine.class))).thenReturn(lines);when(lines.getResultList()).thenReturn(List.of(a,b));
    SalesUser lineman=new SalesUser("lineman","hash");lineman.teamRole="LINEMEN";when(em.find(SalesUser.class,9L)).thenReturn(lineman);DispatchRequest request=new DispatchRequest(9L);
    assertThrows(IllegalArgumentException.class,()->api.dispatch(5L,request,()->"dispatcher"));assertEquals(new BigDecimal("3"),product.stockQuantity);verify(em,never()).persist(any());
    product.stockQuantity=new BigDecimal("10");api.dispatch(5L,request,()->"dispatcher");assertEquals(new BigDecimal("6"),product.stockQuantity);assertEquals("DISPATCHED",order.fulfillmentStatus);assertEquals("PENDING",order.paymentStatus);assertEquals("dispatcher",order.dispatchedBy);assertEquals("lineman",order.dispatchedLineman);verify(em,times(2)).persist(isA(StockMovement.class));assertThrows(IllegalArgumentException.class,()->api.dispatch(5L,request,()->"dispatcher"));
  }
  @Test void onlyAnUndispatchedOrderCanBeEdited(){
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;TeaOrder order=new TeaOrder();order.id=5L;order.fulfillmentStatus="OPEN";order.customer=new Customer();order.customer.id=1L;Product product=new Product();product.price=BigDecimal.TEN;product.stockQuantity=new BigDecimal("3");
    when(em.find(TeaOrder.class,5L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(order);when(em.find(Product.class,2L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(product);Query delete=mock(Query.class,RETURNS_SELF);when(em.createQuery(startsWith("delete from OrderLine"))).thenReturn(delete);
    var input=new CreateOrder(1L,"updated",List.of(new LineRequest(2L,new BigDecimal("1.5"),BigDecimal.TEN)));OrderResponse result=api.editOrder(5L,input);assertEquals(new BigDecimal("15.00"),result.total());assertEquals(new BigDecimal("3"),product.stockQuantity);assertEquals("updated",order.notes);verify(delete).executeUpdate();
    order.fulfillmentStatus="DISPATCHED";assertThrows(IllegalArgumentException.class,()->api.editOrder(5L,input));
  }
  @Test void purchaseIncreasesStockAndRecordsSupplier() {
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;Product product=new Product();
    when(em.find(Product.class,2L,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)).thenReturn(product);
    @SuppressWarnings("unchecked") jakarta.persistence.TypedQuery<Supplier> query=mock(jakarta.persistence.TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("from Supplier"),eq(Supplier.class))).thenReturn(query);when(query.getResultList()).thenReturn(List.of());
    api.purchase(new PurchaseRequest(2L,new BigDecimal("5"),new BigDecimal("80.00"),"Supplier",java.time.LocalDate.of(2026,12,9),PurchasePaymentStatus.UNPAID),()->"buyer");
    assertEquals(0,new BigDecimal("5").compareTo(product.stockQuantity));ArgumentCaptor<Object> saved=ArgumentCaptor.forClass(Object.class);verify(em,times(2)).persist(saved.capture());StockMovement movement=(StockMovement)saved.getAllValues().get(1);assertEquals("Supplier",movement.partyName);assertEquals("buyer",movement.createdBy);assertEquals(new BigDecimal("400.00"),movement.purchaseAmount);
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
