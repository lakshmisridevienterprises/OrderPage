package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomerUpdateTest {
  @Test void updatesAllDetailsAndPreservesCustomerIdentity() {
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;
    Customer customer=new Customer("Old", "123", "Old address", new Town("Old town"));customer.id=5L;
    Town town=new Town("New town");town.id=9L;
    when(em.find(Customer.class,5L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(customer);when(em.find(Town.class,9L)).thenReturn(town);
    CustomerResponse result=api.updateCustomer(5L,new UpdateCustomer(" New name "," 456 "," 789 "," Shop "," Ref "," New address ",9L));
    assertEquals(5L,result.id());assertEquals("New name",result.name());assertEquals("456",result.phone());assertEquals("789",result.secondPhone());assertEquals("Shop",result.shopName());assertEquals("Ref",result.referenceName());assertEquals("New address",result.address());assertEquals(9L,result.townId());assertSame(town,customer.town);
  }
  @Test void rejectsUnknownTownWithoutChangingCustomer() {
    EntityManager em=mock(EntityManager.class);ApiController api=new ApiController();api.em=em;Customer customer=new Customer("Original","123","Street",new Town("Town"));
    when(em.find(Customer.class,5L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(customer);
    assertThrows(IllegalArgumentException.class,()->api.updateCustomer(5L,new UpdateCustomer("Changed","456",null,null,null,"Address",99L)));
    assertEquals("Original",customer.name);
  }
}

