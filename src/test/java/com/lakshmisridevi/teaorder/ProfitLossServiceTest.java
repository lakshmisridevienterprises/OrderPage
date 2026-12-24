package com.lakshmisridevi.teaorder;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ProfitLossServiceTest {
  private static BigDecimal n(String s){return new BigDecimal(s);}
  private ProfitLossView calculate(boolean missingHistory,boolean mismatch){
    ProfitLossService service=new ProfitLossService();EntityManager em=mock(EntityManager.class);service.em=em;
    Product p=new Product("Tea","1 kg",n("30"));p.id=1L;p.stockQuantity=n(mismatch?"17":"16");
    TeaOrder order=new TeaOrder();order.id=4L;order.total=n("120");
    OrderLine line=new OrderLine();line.order=order;line.product=p;line.quantity=n("4");
    StockMovement a=movement(p,"PURCHASE","10","10",null),b=movement(p,"PURCHASE","10","20",null),sale=movement(p,"SALE","4","30",order);
    @SuppressWarnings("unchecked") TypedQuery<TeaOrder> orders=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("from TeaOrder"),eq(TeaOrder.class))).thenReturn(orders);when(orders.getResultList()).thenReturn(List.of(order));
    @SuppressWarnings("unchecked") TypedQuery<Long> unknown=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select count(o) from TeaOrder"),eq(Long.class))).thenReturn(unknown);when(unknown.getSingleResult()).thenReturn(1L);
    @SuppressWarnings("unchecked") TypedQuery<OrderLine> lines=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select l from OrderLine"),eq(OrderLine.class))).thenReturn(lines);when(lines.getResultList()).thenReturn(List.of(line));
    @SuppressWarnings("unchecked") TypedQuery<StockMovement> moves=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select m from StockMovement"),eq(StockMovement.class))).thenReturn(moves);when(moves.getResultList()).thenReturn(missingHistory?List.of(sale):List.of(a,b,sale));
    @SuppressWarnings("unchecked") TypedQuery<BigDecimal> expenses=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select coalesce(sum(e.amount)"),eq(BigDecimal.class))).thenReturn(expenses);when(expenses.getSingleResult()).thenReturn(n("20"));
    return service.report(LocalDate.of(2026,12,1),LocalDate.of(2026,12,31));
  }
  private static StockMovement movement(Product p,String type,String qty,String price,TeaOrder order){StockMovement m=new StockMovement();m.product=p;m.movementType=type;m.quantity=n(qty);m.unitPrice=n(price);m.saleOrder=order;return m;}
  @Test void usesMovingAverageForDispatchedStockAndPaidExpenses(){ProfitLossView r=calculate(false,false);assertTrue(r.complete());assertEquals(1,r.unconfirmedOrders());assertEquals(n("120.00"),r.sales());assertEquals(n("60.00"),r.costOfGoods());assertEquals(n("60.00"),r.grossProfit());assertEquals(n("20.00"),r.paidExpenses());assertEquals(n("40.00"),r.netProfit());}
  @Test void missingPurchaseHistoryDoesNotProduceMisleadingProfit(){ProfitLossView r=calculate(true,false);assertFalse(r.complete());assertEquals(1,r.ordersWithUnknownCost());assertNull(r.costOfGoods());assertNull(r.netProfit());}
  @Test void mismatchedStockBalancePreventsUnreliableProfit(){ProfitLossView r=calculate(false,true);assertFalse(r.complete());assertNull(r.grossProfit());}
  @Test void invalidDateRangesAreRejected(){assertThrows(IllegalArgumentException.class,()->ExpenseController.validateDates(LocalDate.of(2026,2,1),LocalDate.of(2026,1,1)));}
}
