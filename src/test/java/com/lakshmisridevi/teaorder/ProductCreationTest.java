package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProductCreationTest {
  @Test void savesProductWithUnitPriceAndZeroStock() {
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;
    @SuppressWarnings("unchecked") TypedQuery<Product> query=mock(TypedQuery.class,RETURNS_SELF);
    when(em.createQuery(startsWith("from Product p where"),eq(Product.class))).thenReturn(query);when(query.getResultList()).thenReturn(List.of());
    Product p=api.createProduct(new CreateProduct(" Strong Tea "," 500 g ",new BigDecimal("85.00")," Tea Powder "));
    assertEquals("Strong Tea",p.name);assertEquals("Tea Powder",p.category);assertEquals("500 g",p.packSize);assertEquals(new BigDecimal("85.00"),p.price);assertEquals(0,BigDecimal.ZERO.compareTo(p.getStockQuantity()));verify(em).persist(p);
  }
  @Test void rejectsDuplicateNameAndUnit() {
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;
    @SuppressWarnings("unchecked") TypedQuery<Product> query=mock(TypedQuery.class,RETURNS_SELF);
    when(em.createQuery(startsWith("from Product p where"),eq(Product.class))).thenReturn(query);when(query.getResultList()).thenReturn(List.of(new Product()));
    assertThrows(IllegalArgumentException.class,()->api.createProduct(new CreateProduct("Tea","1 kg",BigDecimal.TEN)));verify(em,never()).persist(any());
  }
}
