package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SalesInsightsServiceTest {
  @Test void usesIndiaDayBoundariesAndExactTownForDispatchedSales(){
    SalesInsightsService service=new SalesInsightsService();EntityManager em=mock(EntityManager.class);service.em=em;
    @SuppressWarnings("unchecked") TypedQuery<String> towns=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select t.name"),eq(String.class))).thenReturn(towns);when(towns.getResultList()).thenReturn(List.of("Devarapalli"));
    @SuppressWarnings("unchecked") TypedQuery<BigDecimal> sum=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select coalesce(sum(o.total)"),eq(BigDecimal.class))).thenReturn(sum);when(sum.getSingleResult()).thenReturn(new BigDecimal("1234.50"));
    @SuppressWarnings("unchecked") TypedQuery<Long> count=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select count(o)"),eq(Long.class))).thenReturn(count);when(count.getSingleResult()).thenReturn(2L);
    var result=service.answer(new SalesInsightPlan("sales_total",LocalDate.of(2026,12,21),LocalDate.of(2026,12,21),"devarapalli"));var start=LocalDateTime.of(2026,12,21,0,0);var end=LocalDateTime.of(2026,12,22,0,0);verify(sum).setParameter("start",start);verify(sum).setParameter("end",end);verify(sum).setParameter("town","devarapalli");var eveningDispatch=LocalDateTime.of(2026,12,21,20,29);assertFalse(eveningDispatch.isBefore(start));assertTrue(eveningDispatch.isBefore(end));assertTrue(result.message().contains("2 dispatched orders"));assertTrue(result.message().contains("1,234.50"));assertEquals("Devarapalli",result.plan().town());
  }
  @Test void rejectsUnknownMetricsDatesAndTowns(){SalesInsightsService service=new SalesInsightsService();EntityManager em=mock(EntityManager.class);service.em=em;LocalDate today=LocalDate.of(2026,12,21);assertThrows(IllegalArgumentException.class,()->service.answer(new SalesInsightPlan("delete",today,today,null)));assertThrows(IllegalArgumentException.class,()->service.answer(new SalesInsightPlan("sales_total",today,today.minusDays(1),null)));@SuppressWarnings("unchecked") TypedQuery<String> towns=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select t.name"),eq(String.class))).thenReturn(towns);when(towns.getResultList()).thenReturn(List.of());assertThrows(IllegalArgumentException.class,()->service.answer(new SalesInsightPlan("sales_total",today,today,"Missing")));}
}
