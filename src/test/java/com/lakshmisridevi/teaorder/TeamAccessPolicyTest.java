package com.lakshmisridevi.teaorder;

import org.junit.jupiter.api.Test;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class TeamAccessPolicyTest {
  private final Set<String> salesOffice=Set.of("SALES","DEBTORS","PRODUCTS","STOCK","CASH");
  private boolean allowed(String method,String path){return TeamAccessPolicy.requiredModules(method,path).stream().anyMatch(salesOffice::contains);}
  @Test void permitsAssignedPagesAndSharedReadApis(){
    for(String p:new String[]{"/sales.html","/debtors.html","/products.html","/stock.html","/cash.html","/api/orders","/api/payments","/api/products","/api/stock/movements"})assertTrue(allowed("GET",p),p);
  }
  @Test void blocksUnassignedPagesAndPurchaseWrites(){
    for(String p:new String[]{"/purchase.html","/creditors.html","/dashboard.html","/api/suppliers","/api/stock/purchases"})assertFalse(allowed("POST",p),p);
  }
  @Test void purchaseBillImagesRequireInventoryOrCreditorAccess(){
    assertEquals(Set.of("PURCHASE","STOCK","CREDITORS"),TeamAccessPolicy.requiredModules("GET","/api/stock/purchases/bills/1/image"));
    assertEquals(Set.of("PURCHASE"),TeamAccessPolicy.requiredModules("POST","/api/stock/purchases/bills"));
  }
}

