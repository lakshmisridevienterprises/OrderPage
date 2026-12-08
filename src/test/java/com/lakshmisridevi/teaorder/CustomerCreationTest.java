package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomerCreationTest {
  @Test void reusesMatchingTownAndSavesCustomer() {
    EntityManager em=mock(EntityManager.class);@SuppressWarnings("unchecked") TypedQuery<Town> q=mock(TypedQuery.class,RETURNS_SELF);
    when(em.createQuery(startsWith("from Town"),eq(Town.class))).thenReturn(q);
    Town existing=new Town("Chennai");existing.id=4L;when(q.getResultList()).thenReturn(List.of(existing));
    ApiController api=new ApiController();api.em=em;
    CustomerResponse result=api.createCustomer(new CreateCustomer("  New Store  ","1234567890","  Market Road  "," chennai "," 9876543210 "," Market Shop "," Referral "));
    ArgumentCaptor<Object> saved=ArgumentCaptor.forClass(Object.class);verify(em).persist(saved.capture());Customer customer=(Customer)saved.getValue();
    assertSame(existing,customer.town);assertEquals("New Store",customer.name);assertEquals("Market Road",customer.address);assertEquals(4L,result.townId());assertEquals("9876543210",customer.secondPhone);assertEquals("Market Shop",customer.shopName);assertEquals("Referral",customer.referenceName);assertEquals("Market Shop",result.shopName());
  }
  @Test void createsTownAndCustomerTogether() {
    EntityManager em=mock(EntityManager.class);@SuppressWarnings("unchecked") TypedQuery<Town> q=mock(TypedQuery.class,RETURNS_SELF);
    when(em.createQuery(startsWith("from Town"),eq(Town.class))).thenReturn(q);when(q.getResultList()).thenReturn(List.of());
    ApiController api=new ApiController();api.em=em;api.createCustomer(new CreateCustomer("Shop","1234567890","Street","  New  Town ",null,null,null));
    ArgumentCaptor<Object> saved=ArgumentCaptor.forClass(Object.class);verify(em,times(2)).persist(saved.capture());Town town=(Town)saved.getAllValues().get(0);Customer customer=(Customer)saved.getAllValues().get(1);
    assertEquals("New Town",town.name);assertSame(town,customer.town);
  }
  @Test void rejectsMissingCustomerFields() {
    try(var factory=jakarta.validation.Validation.buildDefaultValidatorFactory()){
      assertFalse(factory.getValidator().validate(new CreateCustomer(" ","","Street","Town",null,null,null)).isEmpty());
    }
  }
}

