package com.lakshmisridevi.teaorder;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.security.Principal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ExpenseControllerTest {
  @Test void recordsPaidExpenseAndAttribution(){
    ExpenseController c=new ExpenseController();c.em=mock(EntityManager.class);Query lock=mock(Query.class,RETURNS_SELF);when(c.em.createNativeQuery(anyString())).thenReturn(lock);
    @SuppressWarnings("unchecked") TypedQuery<Expense> query=mock(TypedQuery.class,RETURNS_SELF);when(c.em.createQuery(anyString(),eq(Expense.class))).thenReturn(query);when(query.getResultList()).thenReturn(List.of());
    LocalDate date=LocalDate.now(ZoneId.of("Asia/Kolkata"));ExpenseRequest input=new ExpenseRequest(UUID.randomUUID()," Fuel "," Delivery fuel ",new BigDecimal("125.00"),date,ExpenseMethod.UPI);
    ExpenseView saved=c.create(input,()->"buyer");assertEquals("Fuel",saved.category());assertEquals("Delivery fuel",saved.description());assertEquals("buyer",saved.recordedBy());assertEquals("UPI",saved.paymentMethod());assertEquals(date,saved.paidDate());verify(c.em).persist(any(Expense.class));verify(c.em).flush();
  }
  @Test void retryUsesExistingExpenseAndRejectsChangedDetails(){
    ExpenseController c=new ExpenseController();c.em=mock(EntityManager.class);Query lock=mock(Query.class,RETURNS_SELF);when(c.em.createNativeQuery(anyString())).thenReturn(lock);
    @SuppressWarnings("unchecked") TypedQuery<Expense> query=mock(TypedQuery.class,RETURNS_SELF);when(c.em.createQuery(anyString(),eq(Expense.class))).thenReturn(query);
    UUID id=UUID.randomUUID();LocalDate date=LocalDate.now(ZoneId.of("Asia/Kolkata"));Expense e=new Expense();e.id=4L;e.requestKey=id.toString();e.category="Fuel";e.description="Delivery";e.amount=new BigDecimal("120.00");e.paidDate=date;e.paymentMethod="CASH";e.recordedBy="buyer";e.recordedAt=LocalDateTime.now();when(query.getResultList()).thenReturn(List.of(e));
    Principal user=()->"buyer";ExpenseRequest same=new ExpenseRequest(id,"Fuel","Delivery",new BigDecimal("120.00"),date,ExpenseMethod.CASH);assertEquals(4L,c.create(same,user).id());verify(c.em,never()).persist(any());
    ExpenseRequest changed=new ExpenseRequest(id,"Fuel","Delivery",new BigDecimal("121.00"),date,ExpenseMethod.CASH);assertThrows(IllegalArgumentException.class,()->c.create(changed,user));
  }
  @Test void rejectsFuturePaymentDate(){ExpenseController c=new ExpenseController();ExpenseRequest input=new ExpenseRequest(UUID.randomUUID(),"Fuel","Delivery",BigDecimal.ONE,LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(1),ExpenseMethod.UPI);assertThrows(IllegalArgumentException.class,()->c.create(input,()->"buyer"));}
}
