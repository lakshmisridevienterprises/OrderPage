package com.lakshmisridevi.teaorder;

import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TeamAccessFilterTest {
  @Test void salesAssistantRequiresSalesOrDashboardAccess() throws Exception {SalesUserRepository users=mock(SalesUserRepository.class);SalesUser u=new SalesUser("team","hash");u.allowedModules="DISPATCH";when(users.findByUsername("team")).thenReturn(Optional.of(u));SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("team","x",java.util.List.of()));TeamAccessFilter filter=new TeamAccessFilter(users,mock(TeamRoleRepository.class));assertEquals(403,request(filter,"GET","/sales-chat.html"));assertEquals(403,request(filter,"POST","/api/sales-chat"));u.allowedModules="SALES";assertEquals(200,request(filter,"GET","/sales-chat.html"));assertEquals(200,request(filter,"POST","/api/sales-chat"));}
  @Test void purchaseCanCreateAndRenameProductsOnly() throws Exception {
    SalesUserRepository users=mock(SalesUserRepository.class);SalesUser user=new SalesUser("buyer","hash");user.allowedModules="PURCHASE";when(users.findByUsername("buyer")).thenReturn(Optional.of(user));SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("buyer","x",java.util.List.of()));TeamAccessFilter f=new TeamAccessFilter(users,mock(TeamRoleRepository.class));
    assertEquals(200,request(f,"POST","/api/products"));assertEquals(200,request(f,"POST","/api/product-categories"));assertEquals(200,request(f,"PATCH","/api/products/4"));assertEquals(403,request(f,"DELETE","/api/products/4"));assertEquals(403,request(f,"PATCH","/api/products/4/category"));assertEquals(403,request(f,"POST","/api/products/4/image"));
  }
  @AfterEach void clear(){SecurityContextHolder.clearContext();}
  @Test void productHistoryRequiresInventoryPermission() throws Exception {
    SalesUserRepository users=mock(SalesUserRepository.class);SalesUser user=new SalesUser("product-user","hash");user.allowedModules="PRODUCTS";when(users.findByUsername("product-user")).thenReturn(Optional.of(user));SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("product-user","x",java.util.List.of()));TeamAccessFilter filter=new TeamAccessFilter(users,mock(TeamRoleRepository.class));
    assertEquals(200,request(filter,"GET","/products.html"));assertEquals(403,request(filter,"GET","/product-history.html"));assertEquals(403,request(filter,"GET","/api/products/1/history"));
    user.allowedModules="PRODUCTS,STOCK";assertEquals(200,request(filter,"GET","/product-history.html"));assertEquals(200,request(filter,"GET","/api/products/1/history"));
  }
  @Test void orderPaymentsRequireExplicitLinemanPermission() throws Exception {SalesUserRepository users=mock(SalesUserRepository.class);SalesUser u=new SalesUser("dispatch","hash");u.allowedModules="DISPATCH";when(users.findByUsername("dispatch")).thenReturn(Optional.of(u));SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("dispatch","x",java.util.List.of()));TeamAccessFilter f=new TeamAccessFilter(users,mock(TeamRoleRepository.class));assertEquals(403,request(f,"POST","/api/linemen/orders/5/payment"));u.allowedModules="DISPATCH,LINEMEN";assertEquals(200,request(f,"POST","/api/linemen/orders/5/payment"));assertEquals(200,request(f,"GET","/api/dispatch/linemen"));}
  @Test void enforcesAssignedModulesAndDeniesUnknownApis() throws Exception {
    SalesUserRepository users=mock(SalesUserRepository.class);SalesUser user=new SalesUser("sales-office","hash");user.allowedModules="SALES,PURCHASE,ATTENDANCE,STOCK";
    when(users.findByUsername("sales-office")).thenReturn(Optional.of(user));
    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("sales-office","x",java.util.List.of()));
    TeamAccessFilter filter=new TeamAccessFilter(users,mock(TeamRoleRepository.class));
    for(String path:new String[]{"/sales.html","/purchase.html","/stock.html","/api/orders"})assertEquals(200,request(filter,"GET",path),path);
    for(String path:new String[]{"/cash.html","/debtors.html","/api/payments","/api/suppliers","/api/unknown"})assertEquals(403,request(filter,"GET",path),path);
  }
  @Test void disablingAnExistingSessionRevokesAccess() throws Exception {SalesUserRepository users=mock(SalesUserRepository.class);SalesUser user=new SalesUser("office","hash");user.allowedModules="SALES";user.accountEnabled=false;when(users.findByUsername("office")).thenReturn(Optional.of(user));SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("office","x",java.util.List.of()));assertEquals(403,request(new TeamAccessFilter(users,mock(TeamRoleRepository.class)),"GET","/sales.html"));}
  @Test void dispatchRoleCanViewAndDispatchButCannotCreateOrEditOrders() throws Exception {SalesUserRepository users=mock(SalesUserRepository.class);SalesUser user=new SalesUser("dispatcher","hash");user.allowedModules="DISPATCH";when(users.findByUsername("dispatcher")).thenReturn(Optional.of(user));SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("dispatcher","x",java.util.List.of()));TeamAccessFilter f=new TeamAccessFilter(users,mock(TeamRoleRepository.class));assertEquals(200,request(f,"GET","/dispatch.html"));assertEquals(200,request(f,"GET","/api/dispatch/orders"));assertEquals(403,request(f,"GET","/api/orders"));assertEquals(200,request(f,"POST","/api/orders/4/dispatch"));assertEquals(403,request(f,"POST","/api/orders"));assertEquals(403,request(f,"PUT","/api/orders/4"));assertEquals(403,request(f,"GET","/sales.html"));assertEquals(403,request(f,"GET","/api/team"));}
  @Test void dispatchRoleCanEditOnlyDispatchItems() throws Exception {SalesUserRepository users=mock(SalesUserRepository.class);SalesUser user=new SalesUser("dispatcher","hash");user.allowedModules="DISPATCH";when(users.findByUsername("dispatcher")).thenReturn(Optional.of(user));SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("dispatcher","x",java.util.List.of()));TeamAccessFilter f=new TeamAccessFilter(users,mock(TeamRoleRepository.class));assertEquals(200,request(f,"GET","/api/dispatch/products"));assertEquals(200,request(f,"PUT","/api/dispatch/orders/4/items"));assertEquals(403,request(f,"POST","/api/dispatch/orders/4/items"));assertEquals(403,request(f,"PUT","/api/orders/4"));}
  @Test void customerReassignmentRequiresSalesAccess() throws Exception {SalesUserRepository users=mock(SalesUserRepository.class);SalesUser user=new SalesUser("staff","hash");user.allowedModules="DISPATCH";when(users.findByUsername("staff")).thenReturn(Optional.of(user));SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("staff","x",java.util.List.of()));TeamAccessFilter f=new TeamAccessFilter(users,mock(TeamRoleRepository.class));assertEquals(403,request(f,"PUT","/api/orders/4/customer"));user.allowedModules="SALES";assertEquals(200,request(f,"PUT","/api/orders/4/customer"));}
  @Test void roleUpdatesImmediatelyAffectAssignedUser() throws Exception {SalesUserRepository users=mock(SalesUserRepository.class);TeamRoleRepository roles=mock(TeamRoleRepository.class);SalesUser user=new SalesUser("office","hash");user.teamRoleId=3L;user.allowedModules="SALES";TeamRole role=new TeamRole();role.allowedModules="SALES";when(users.findByUsername("office")).thenReturn(Optional.of(user));when(roles.findById(3L)).thenReturn(Optional.of(role));SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("office","x",java.util.List.of()));TeamAccessFilter filter=new TeamAccessFilter(users,roles);assertEquals(200,request(filter,"GET","/sales.html"));role.allowedModules="STOCK";assertEquals(403,request(filter,"GET","/sales.html"));assertEquals(200,request(filter,"GET","/stock.html"));}
  private int request(TeamAccessFilter f,String method,String path)throws Exception{MockHttpServletRequest req=new MockHttpServletRequest(method,path);req.setServletPath(path);MockHttpServletResponse res=new MockHttpServletResponse();f.doFilter(req,res,new MockFilterChain());return res.getStatus();}
}



