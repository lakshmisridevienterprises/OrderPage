package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LocalSalesQuestionInterpreterTest {
  @Test void recognizesCustomersAndCurrentStockWithoutGuessingDates(){
    LocalSalesQuestionInterpreter parser=new LocalSalesQuestionInterpreter();
    for(String q:List.of("How many customers do we have?","Total number of customers","What is the total customer count"))assertEquals("customer_count",parser.interpret(q,null).metric(),q);
    assertEquals("stock",parser.interpret("Show stock",null).metric());assertNull(parser.interpret("Show stock",null).productQuery());
    assertEquals("zzz 50 gms",parser.interpret("Stock of ZZZ 50 GMS?",null).productQuery());
    assertEquals("godavari",parser.interpret("How much Godavari is in stock?",null).productQuery());
    assertEquals("unsupported",parser.interpret("How many customers in Guntur?",null).metric());
    assertEquals("unsupported",parser.interpret("Show sales and stock",null).metric());
    assertEquals("unsupported",parser.interpret("Show stock today",null).metric());
    assertEquals("unsupported",parser.interpret("What about yesterday?",new SalesInsightPlan("stock",LocalDate.now(),LocalDate.now(),null)).metric());
  }
  @Test void supportsTodayAndFollowUpTownWithoutSendingDataElsewhere(){
    LocalSalesQuestionInterpreter parser=new LocalSalesQuestionInterpreter();EntityManager em=mock(EntityManager.class);parser.em=em;@SuppressWarnings("unchecked") TypedQuery<String> towns=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select t.name"),eq(String.class))).thenReturn(towns);when(towns.getResultList()).thenReturn(List.of("Devarapalli","Guntur"));LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
    SalesInsightPlan first=parser.interpret("What are today's sales?",null);assertEquals("sales_total",first.metric());assertEquals(today,first.from());assertNull(first.town());SalesInsightPlan follow=parser.interpret("What about Devarapalli?",first);assertEquals(today,follow.from());assertEquals("Devarapalli",follow.town());assertEquals("sales_total",follow.metric());assertNull(parser.interpret("Today's sales",follow).town());assertEquals("Devarapalli",parser.interpret("What about yesterday?",follow).town());SalesInsightPlan count=parser.interpret("How many orders this month in Guntur?",null);assertEquals("order_count",count.metric());assertEquals(today.withDayOfMonth(1),count.from());assertEquals("Guntur",count.town());
  }
  @Test void rejectsUnknownTownUnsupportedReportsAndAmbiguousDates(){
    LocalSalesQuestionInterpreter parser=new LocalSalesQuestionInterpreter();EntityManager em=mock(EntityManager.class);parser.em=em;@SuppressWarnings("unchecked") TypedQuery<String> towns=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select t.name"),eq(String.class))).thenReturn(towns);when(towns.getResultList()).thenReturn(List.of("Guntur"));
    for(String q:List.of("sales today in Missingville","show stock today","today sales and stock","show sales in December","show total sales","show pending orders today","sales today by ramkumar","which town had the highest sales today"))assertEquals("unsupported",parser.interpret(q,null).metric(),q);
  }
  @Test void parsesCustomDatesAndDispatchCounts(){
    LocalSalesQuestionInterpreter parser=new LocalSalesQuestionInterpreter();EntityManager em=mock(EntityManager.class);parser.em=em;@SuppressWarnings("unchecked") TypedQuery<String> towns=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select t.name"),eq(String.class))).thenReturn(towns);when(towns.getResultList()).thenReturn(List.of("Guntur"));
    var sales=parser.interpret("sales on 15/12/2026 in Guntur",null);assertEquals("sales_total",sales.metric());assertEquals(LocalDate.of(2026,12,15),sales.from());assertEquals(sales.from(),sales.to());assertEquals("Guntur",sales.town());
    var dispatch=parser.interpret("dispatches from 2026-12-01 to 2026-12-15",null);assertEquals("order_count",dispatch.metric());assertEquals(LocalDate.of(2026,12,1),dispatch.from());assertEquals(LocalDate.of(2026,12,15),dispatch.to());
    assertEquals("unsupported",parser.interpret("sales on 31/02/2026",null).metric());assertEquals("unsupported",parser.interpret("sales on 2026-12-01 and 2026-12-15",null).metric());
  }
}
