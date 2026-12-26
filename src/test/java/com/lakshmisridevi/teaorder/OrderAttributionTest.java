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
  @SuppressWarnings("unchecked") private void prepareCreate(EntityManager em){Query lock=mock(Query.class,RETURNS_SELF);when(em.createNativeQuery(startsWith("select 1 from pg_advisory"))).thenReturn(lock);jakarta.persistence.TypedQuery<TeaOrder> existing=mock(jakarta.persistence.TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("from TeaOrder o where o.requestKey"),eq(TeaOrder.class))).thenReturn(existing);when(existing.getResultList()).thenReturn(List.of());jakarta.persistence.TypedQuery<OrderLine> lines=mock(jakarta.persistence.TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select l from OrderLine l join fetch l.order"),eq(OrderLine.class))).thenReturn(lines);when(lines.getResultList()).thenReturn(List.of());}
  @Test void dispatchRejectsDisabledOrNonLineman(){EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;TeaOrder order=new TeaOrder();order.fulfillmentStatus="OPEN";order.customer=new Customer();order.customer.id=1L;when(em.find(TeaOrder.class,5L)).thenReturn(order);when(em.find(Customer.class,1L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(order.customer);SalesUser user=new SalesUser("user","hash");user.teamRole="Sales Office";when(em.find(SalesUser.class,9L)).thenReturn(user);assertThrows(IllegalArgumentException.class,()->api.dispatch(5L,new DispatchRequest(9L),()->"dispatcher"));user.teamRole="LINEMEN";user.accountEnabled=false;assertThrows(IllegalArgumentException.class,()->api.dispatch(5L,new DispatchRequest(9L),()->"dispatcher"));verify(em,never()).persist(any());}
  @Test void fractionalOrderKeepsStockAndRoundsMoney() {
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;Customer customer=new Customer();Product product=new Product();product.price=new BigDecimal("101.00");product.stockQuantity=new BigDecimal("2.000");
    when(em.find(Customer.class,1L,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)).thenReturn(customer);when(em.find(Product.class,2L,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)).thenReturn(product);
    prepareCreate(em);OrderResponse result=api.create(new CreateOrder(1L,"",List.of(new LineRequest(2L,new BigDecimal("0.5"),null)),java.util.UUID.randomUUID()),()->"seller");
    assertEquals(0,new BigDecimal("2.000").compareTo(product.stockQuantity));assertEquals(new BigDecimal("50.50"),result.total());
  }
  @Test void newOrderRecordsAuthenticatedSalespersonAndPendingPayment() {
    EntityManager em=mock(EntityManager.class); ApiController api=new ApiController();api.em=em;
    Customer customer=new Customer();Product product=new Product();product.price=new BigDecimal("100.00");product.stockQuantity=new BigDecimal("10");
    when(em.find(Customer.class,1L,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)).thenReturn(customer);when(em.find(Product.class,2L,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)).thenReturn(product);
    prepareCreate(em);api.create(new CreateOrder(1L,"",List.of(new LineRequest(2L,new BigDecimal("2"),new BigDecimal("75.00"))),java.util.UUID.randomUUID()),()->"salesperson");
    ArgumentCaptor<Object> saved=ArgumentCaptor.forClass(Object.class);verify(em,times(2)).persist(saved.capture());
    TeaOrder order=(TeaOrder)saved.getAllValues().get(0);assertEquals("salesperson",order.createdBy);assertEquals("NOT_DISPATCHED",order.paymentStatus);assertEquals("OPEN",order.fulfillmentStatus);assertEquals(new BigDecimal("150.00"),order.total);
  }
  @Test void insufficientStockAllowsOrderWithoutReducingStock() {
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;Customer customer=new Customer();Product product=new Product();product.name="Tea";product.stockQuantity=new BigDecimal("3");
    when(em.find(Customer.class,1L,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)).thenReturn(customer);when(em.find(Product.class,2L,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)).thenReturn(product);
    prepareCreate(em);api.create(new CreateOrder(1L,"",List.of(new LineRequest(2L,new BigDecimal("2"),BigDecimal.ONE),new LineRequest(2L,new BigDecimal("2"),BigDecimal.ONE)),java.util.UUID.randomUUID()),()->"seller");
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
    when(em.find(TeaOrder.class,5L)).thenReturn(order);when(em.find(Customer.class,1L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(order.customer);when(em.find(Product.class,2L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(product);Query delete=mock(Query.class,RETURNS_SELF);when(em.createQuery(startsWith("delete from OrderLine"))).thenReturn(delete);
    var input=new CreateOrder(1L,"updated",List.of(new LineRequest(2L,new BigDecimal("1.5"),BigDecimal.TEN)));OrderResponse result=api.editOrder(5L,input,()->"editor");assertEquals(new BigDecimal("15.00"),result.total());assertEquals(new BigDecimal("3"),product.stockQuantity);assertEquals("updated",order.notes);verify(delete).executeUpdate();
    order.fulfillmentStatus="DISPATCHED";assertThrows(IllegalArgumentException.class,()->api.editOrder(5L,input,()->"editor"));
  }
  @Test void changesCustomerOnOpenOrderAndRejectsArchivedCustomer(){
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;TeaOrder order=new TeaOrder();order.id=5L;order.fulfillmentStatus="OPEN";order.createdBy="original-seller";Customer original=new Customer();original.id=1L;order.customer=original;Customer replacement=new Customer();replacement.id=3L;Product product=new Product();product.price=BigDecimal.TEN;
    when(em.find(TeaOrder.class,5L)).thenReturn(order);when(em.find(Customer.class,1L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(original);when(em.find(Customer.class,3L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(replacement);when(em.find(Product.class,2L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(product);Query delete=mock(Query.class,RETURNS_SELF);when(em.createQuery(startsWith("delete from OrderLine"))).thenReturn(delete);
    var input=new CreateOrder(3L,"",List.of(new LineRequest(2L,BigDecimal.ONE,BigDecimal.TEN)));api.editOrder(5L,input,()->"editor");assertSame(replacement,order.customer);assertEquals("original-seller",order.createdBy);ArgumentCaptor<OrderCustomerChange> change=ArgumentCaptor.forClass(OrderCustomerChange.class);verify(em).persist(change.capture());assertEquals("editor",change.getValue().changedBy);assertSame(original,change.getValue().previousCustomer);
    order.customer=original;replacement.archived=true;assertThrows(IllegalArgumentException.class,()->api.editOrder(5L,input,()->"editor"));assertSame(original,order.customer);
  }
  @Test void dispatchStopsIfCustomerChangedWhileWaitingForLock(){
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;TeaOrder order=new TeaOrder();order.fulfillmentStatus="OPEN";Customer oldCustomer=new Customer();oldCustomer.id=1L;Customer newCustomer=new Customer();newCustomer.id=2L;order.customer=oldCustomer;when(em.find(TeaOrder.class,5L)).thenReturn(order);when(em.find(Customer.class,1L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(oldCustomer);doAnswer(inv->{order.customer=newCustomer;return null;}).when(em).refresh(order,LockModeType.PESSIMISTIC_WRITE);
    assertThrows(IllegalArgumentException.class,()->api.dispatch(5L,new DispatchRequest(9L),()->"dispatcher"));verify(em,never()).persist(any());
  }
  @Test void dispatchedCustomerChangePreservesStockAndIsAudited(){
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;TeaOrder order=new TeaOrder();order.id=5L;order.fulfillmentStatus="DISPATCHED";order.paymentStatus="PENDING";Customer original=new Customer();original.id=1L;order.customer=original;Customer replacement=new Customer();replacement.id=3L;replacement.name="New customer";
    when(em.find(TeaOrder.class,5L)).thenReturn(order);when(em.find(Customer.class,1L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(original);when(em.find(Customer.class,3L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(replacement);
    @SuppressWarnings("unchecked") jakarta.persistence.TypedQuery<Long> count=mock(jakarta.persistence.TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select count(a) from PaymentAllocation"),eq(Long.class))).thenReturn(count);when(count.getSingleResult()).thenReturn(0L);Query movements=mock(Query.class,RETURNS_SELF);when(em.createQuery(startsWith("update StockMovement"))).thenReturn(movements);
    api.changeDispatchedCustomer(5L,new ChangeOrderCustomer(3L),()->"editor");assertSame(replacement,order.customer);verify(movements).setParameter("name","New customer");verify(movements).executeUpdate();ArgumentCaptor<OrderCustomerChange> change=ArgumentCaptor.forClass(OrderCustomerChange.class);verify(em).persist(change.capture());assertEquals("editor",change.getValue().changedBy);assertSame(original,change.getValue().previousCustomer);
  }
  @Test void dispatchedCustomerChangeRejectsPaymentsCreditAndUnknownStatus(){
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;TeaOrder order=new TeaOrder();order.id=5L;order.fulfillmentStatus="DISPATCHED";Customer original=new Customer();original.id=1L;order.customer=original;Customer replacement=new Customer();replacement.id=3L;when(em.find(TeaOrder.class,5L)).thenReturn(order);when(em.find(Customer.class,1L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(original);when(em.find(Customer.class,3L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(replacement);
    for(String status:new String[]{"PARTIAL","RECEIVED",null}){order.paymentStatus=status;assertThrows(IllegalArgumentException.class,()->api.changeDispatchedCustomer(5L,new ChangeOrderCustomer(3L),()->"editor"));}order.paymentStatus="PENDING";order.creditApplied=BigDecimal.ONE;assertThrows(IllegalArgumentException.class,()->api.changeDispatchedCustomer(5L,new ChangeOrderCustomer(3L),()->"editor"));order.creditApplied=BigDecimal.ZERO;
    @SuppressWarnings("unchecked") jakarta.persistence.TypedQuery<Long> count=mock(jakarta.persistence.TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select count(a) from PaymentAllocation"),eq(Long.class))).thenReturn(count);when(count.getSingleResult()).thenReturn(1L);assertThrows(IllegalArgumentException.class,()->api.changeDispatchedCustomer(5L,new ChangeOrderCustomer(3L),()->"editor"));assertSame(original,order.customer);verify(em,never()).persist(any());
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
