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
  @Test void countsOnlyActiveCustomers(){
    SalesInsightsService service=new SalesInsightsService();EntityManager em=mock(EntityManager.class);service.em=em;
    @SuppressWarnings("unchecked") TypedQuery<Long> count=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(contains("coalesce(c.archived,false)=false"),eq(Long.class))).thenReturn(count);when(count.getSingleResult()).thenReturn(15L);
    var answer=service.answer(new SalesInsightPlan("customer_count",LocalDate.now(),LocalDate.now(),null));assertTrue(answer.message().contains("15 active customers"));assertTrue(answer.message().contains("Archived customers are not included"));
  }
  @Test void reportsEachProductsOwnRecordedUnitAndHandlesNoMatch(){
    SalesInsightsService service=new SalesInsightsService();EntityManager em=mock(EntityManager.class);service.em=em;
    @SuppressWarnings("unchecked") TypedQuery<Product> query=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select p from Product"),eq(Product.class))).thenReturn(query);
    Product tea=new Product("Tea","kg",BigDecimal.TEN);tea.stockQuantity=new BigDecimal("3.500");Product ghee=new Product("Ghee","litre",BigDecimal.TEN);ghee.stockQuantity=new BigDecimal("2.000");when(query.getResultList()).thenReturn(List.of(tea,ghee),List.of());
    var all=service.answer(new SalesInsightPlan("stock",LocalDate.now(),LocalDate.now(),null));assertTrue(all.message().contains("Tea (kg): 3.5 kg"));assertTrue(all.message().contains("Ghee (litre): 2 litre"));assertTrue(all.message().contains("not converted or added together"));
    var missing=service.answer(new SalesInsightPlan("stock",LocalDate.now(),LocalDate.now(),null,"missing"));verify(query).setParameter("term","missing");assertTrue(missing.message().contains("could not find"));
  }
  @Test void usesIndiaDayBoundariesAndExactTownForDispatchedSales(){
    SalesInsightsService service=new SalesInsightsService();EntityManager em=mock(EntityManager.class);service.em=em;
    @SuppressWarnings("unchecked") TypedQuery<String> towns=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select t.name"),eq(String.class))).thenReturn(towns);when(towns.getResultList()).thenReturn(List.of("Devarapalli"));
    @SuppressWarnings("unchecked") TypedQuery<BigDecimal> sum=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select coalesce(sum(o.total)"),eq(BigDecimal.class))).thenReturn(sum);when(sum.getSingleResult()).thenReturn(new BigDecimal("1234.50"));
    @SuppressWarnings("unchecked") TypedQuery<Long> count=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select count(o)"),eq(Long.class))).thenReturn(count);when(count.getSingleResult()).thenReturn(2L);
    var result=service.answer(new SalesInsightPlan("sales_total",LocalDate.of(2026,12,21),LocalDate.of(2026,12,21),"devarapalli"));var start=LocalDateTime.of(2026,12,21,0,0);var end=LocalDateTime.of(2026,12,22,0,0);verify(sum).setParameter("start",start);verify(sum).setParameter("end",end);verify(sum).setParameter("town","devarapalli");var eveningDispatch=LocalDateTime.of(2026,12,21,20,29);assertFalse(eveningDispatch.isBefore(start));assertTrue(eveningDispatch.isBefore(end));assertTrue(result.message().contains("2 dispatched orders"));assertTrue(result.message().contains("1,234.50"));assertEquals("Devarapalli",result.plan().town());
  }
  @Test void rejectsUnknownMetricsDatesAndTowns(){SalesInsightsService service=new SalesInsightsService();EntityManager em=mock(EntityManager.class);service.em=em;LocalDate today=LocalDate.of(2026,12,21);assertThrows(IllegalArgumentException.class,()->service.answer(new SalesInsightPlan("delete",today,today,null)));assertThrows(IllegalArgumentException.class,()->service.answer(new SalesInsightPlan("sales_total",today,today.minusDays(1),null)));@SuppressWarnings("unchecked") TypedQuery<String> towns=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("select t.name"),eq(String.class))).thenReturn(towns);when(towns.getResultList()).thenReturn(List.of());assertThrows(IllegalArgumentException.class,()->service.answer(new SalesInsightPlan("sales_total",today,today,"Missing")));}
}
