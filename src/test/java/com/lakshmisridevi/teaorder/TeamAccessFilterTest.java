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
  @AfterEach void clear(){SecurityContextHolder.clearContext();}
  @Test void enforcesAssignedModulesAndDeniesUnknownApis() throws Exception {
    SalesUserRepository users=mock(SalesUserRepository.class);SalesUser user=new SalesUser("sales-office","hash");user.allowedModules="SALES,PURCHASE,ATTENDANCE,STOCK";
    when(users.findByUsername("sales-office")).thenReturn(Optional.of(user));
    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("sales-office","x",java.util.List.of()));
    TeamAccessFilter filter=new TeamAccessFilter(users);
    for(String path:new String[]{"/sales.html","/purchase.html","/stock.html","/api/orders"})assertEquals(200,request(filter,"GET",path),path);
    for(String path:new String[]{"/cash.html","/debtors.html","/api/payments","/api/suppliers","/api/unknown"})assertEquals(403,request(filter,"GET",path),path);
  }
  @Test void disablingAnExistingSessionRevokesAccess() throws Exception {SalesUserRepository users=mock(SalesUserRepository.class);SalesUser user=new SalesUser("office","hash");user.allowedModules="SALES";user.accountEnabled=false;when(users.findByUsername("office")).thenReturn(Optional.of(user));SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("office","x",java.util.List.of()));assertEquals(403,request(new TeamAccessFilter(users),"GET","/sales.html"));}
  private int request(TeamAccessFilter f,String method,String path)throws Exception{MockHttpServletRequest req=new MockHttpServletRequest(method,path);req.setServletPath(path);MockHttpServletResponse res=new MockHttpServletResponse();f.doFilter(req,res,new MockFilterChain());return res.getStatus();}
}

