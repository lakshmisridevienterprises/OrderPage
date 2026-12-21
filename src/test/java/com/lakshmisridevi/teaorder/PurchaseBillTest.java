package com.lakshmisridevi.teaorder;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PurchaseBillTest {
  @Test void savesMultipleLinesWithOneImageAndUpdatesStock() throws Exception {
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;Product a=new Product(),b=new Product();a.id=1L;a.stockQuantity=new BigDecimal("2");b.id=2L;b.stockQuantity=new BigDecimal("4");Supplier supplier=new Supplier();supplier.id=3L;supplier.name="Supplier";when(em.find(Product.class,1L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(a);when(em.find(Product.class,2L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(b);when(em.find(Supplier.class,3L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(supplier);
    @SuppressWarnings("unchecked") TypedQuery<PurchaseBill> existing=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("from PurchaseBill"),eq(PurchaseBill.class))).thenReturn(existing);when(existing.getResultList()).thenReturn(List.of());@SuppressWarnings("unchecked") TypedQuery<Supplier> suppliers=mock(TypedQuery.class,RETURNS_SELF);when(em.createQuery(startsWith("from Supplier"),eq(Supplier.class))).thenReturn(suppliers);when(suppliers.getResultList()).thenReturn(List.of(supplier));
    doAnswer(i->{if(i.getArgument(0) instanceof PurchaseBill bill)bill.id=7L;return null;}).when(em).persist(any());byte[] jpeg={(byte)255,(byte)216,(byte)255,0};var image=new MockMultipartFile("image","bill.jpg","image/jpeg",jpeg);var request=new PurchaseBillRequest(UUID.randomUUID(),"Supplier",LocalDate.of(2026,12,20),PurchasePaymentStatus.UNPAID,List.of(new PurchaseBillLine(1L,new BigDecimal("1.5"),new BigDecimal("10")),new PurchaseBillLine(2L,new BigDecimal("2"),new BigDecimal("20"))));
    var response=api.purchaseBill(request,image,()->"buyer");assertEquals("7",response.get("billId"));assertEquals(0,a.stockQuantity.compareTo(new BigDecimal("3.5")));assertEquals(0,b.stockQuantity.compareTo(new BigDecimal("6")));ArgumentCaptor<StockMovement> movements=ArgumentCaptor.forClass(StockMovement.class);verify(em,times(2)).persist(movements.capture());assertEquals(new BigDecimal("15.00"),movements.getAllValues().get(0).purchaseAmount);assertEquals(new BigDecimal("40.00"),movements.getAllValues().get(1).purchaseAmount);assertSame(movements.getAllValues().get(0).purchaseBill,movements.getAllValues().get(1).purchaseBill);assertEquals("UNPAID",movements.getValue().purchasePaymentStatus);ArgumentCaptor<PurchaseBillImage> stored=ArgumentCaptor.forClass(PurchaseBillImage.class);verify(em).persist(stored.capture());assertArrayEquals(jpeg,stored.getValue().imageData);assertEquals(7L,stored.getValue().id);
  }
  @Test void rejectsNonImagesWithoutChangingStock(){EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;var request=new PurchaseBillRequest(UUID.randomUUID(),"Supplier",LocalDate.now(),PurchasePaymentStatus.UNPAID,List.of(new PurchaseBillLine(1L,BigDecimal.ONE,BigDecimal.ONE)));var file=new MockMultipartFile("image","bad.txt","text/plain",new byte[]{1,2,3});assertThrows(IllegalArgumentException.class,()->api.purchaseBill(request,file,()->"buyer"));verify(em,never()).persist(any());}
  @Test void validatesAtLeastOneProduct(){try(var f=jakarta.validation.Validation.buildDefaultValidatorFactory()){var v=f.getValidator();var request=new PurchaseBillRequest(UUID.randomUUID(),"Supplier",LocalDate.now(),PurchasePaymentStatus.UNPAID,List.of());assertFalse(v.validate(request).isEmpty());}}
}
