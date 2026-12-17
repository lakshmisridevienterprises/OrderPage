package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import java.util.Base64;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProductImageTest {
  private static final byte[] PNG=Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jRZkAAAAASUVORK5CYII=");
  @Test void productResponseExposesImagePresence() throws Exception {Product p=new Product();p.hasImage=true;assertTrue(new com.fasterxml.jackson.databind.ObjectMapper().readTree(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(p)).path("hasImage").asBoolean());}
  @Test void savesValidImageAndReturnsIt() throws Exception {
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;Product product=new Product();
    when(em.find(Product.class,1L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(product);
    var capture=org.mockito.ArgumentCaptor.forClass(ProductImage.class);
    api.uploadProductImage(1L,new MockMultipartFile("image","image.png","image/png",PNG));
    verify(em).persist(capture.capture());ProductImage saved=capture.getValue();assertEquals("image/png",saved.contentType);assertArrayEquals(PNG,saved.imageData);
    when(em.find(ProductImage.class,1L)).thenReturn(saved);assertArrayEquals(PNG,api.productImage(1L).getBody());
  }
  @Test void rejectsInvalidAndOversizedImages() {
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;when(em.find(Product.class,1L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(new Product());
    assertThrows(IllegalArgumentException.class,()->api.uploadProductImage(1L,new MockMultipartFile("image","fake.png","image/png",new byte[]{1,2,3})));
    assertThrows(IllegalArgumentException.class,()->api.uploadProductImage(1L,new MockMultipartFile("image","large.png","image/png",new byte[2*1024*1024+1])));
    verify(em,never()).persist(any());
  }
  @Test void removesExistingImage() {
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;ProductImage image=new ProductImage();
    when(em.find(Product.class,1L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(new Product());when(em.find(ProductImage.class,1L)).thenReturn(image);
    api.deleteProductImage(1L);verify(em).remove(image);
  }
}

