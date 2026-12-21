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
  @Test void supportsTodayAndFollowUpTownWithoutSendingDataElsewhere(){
    LocalSalesQuestionInterpreter parser=new LocalSalesQuestionInterpreter();EntityManager em=mock(EntityManager.class);parser.em=em;@SuppressWarnings("unchecked") TypedQuery<String> towns=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select t.name"),eq(String.class))).thenReturn(towns);when(towns.getResultList()).thenReturn(List.of("Devarapalli","Guntur"));LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
    SalesInsightPlan first=parser.interpret("What are today's sales?",null);assertEquals("sales_total",first.metric());assertEquals(today,first.from());assertNull(first.town());SalesInsightPlan follow=parser.interpret("What about Devarapalli?",first);assertEquals(today,follow.from());assertEquals("Devarapalli",follow.town());assertEquals("sales_total",follow.metric());assertNull(parser.interpret("Today's sales",follow).town());assertEquals("Devarapalli",parser.interpret("What about yesterday?",follow).town());SalesInsightPlan count=parser.interpret("How many orders this month in Guntur?",null);assertEquals("order_count",count.metric());assertEquals(today.withDayOfMonth(1),count.from());assertEquals("Guntur",count.town());
  }
  @Test void rejectsUnknownTownUnsupportedReportsAndAmbiguousDates(){
    LocalSalesQuestionInterpreter parser=new LocalSalesQuestionInterpreter();EntityManager em=mock(EntityManager.class);parser.em=em;@SuppressWarnings("unchecked") TypedQuery<String> towns=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select t.name"),eq(String.class))).thenReturn(towns);when(towns.getResultList()).thenReturn(List.of("Guntur"));
    for(String q:List.of("sales today in Missingville","show stock today","today sales and stock","show sales in December","show total sales","show pending orders today","sales today by ramkumar","which town had the highest sales today"))assertEquals("unsupported",parser.interpret(q,null).metric(),q);
  }
}
