package com.lakshmisridevi.teaorder;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;
import org.mockito.ArgumentCaptor;

@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class AuthControllerTest {
  @Autowired MockMvc mvc;
  @Autowired PasswordEncoder encoder;
  @MockBean SalesUserRepository users;
  @MockBean TeamRoleRepository roles;
  @MockBean OrderRepository orders;
  @MockBean org.springframework.jdbc.core.JdbcTemplate jdbc;

  @Test void protectsOrdersWithoutLogin() throws Exception {
    mvc.perform(get("/api/orders").servletPath("/api/orders")).andExpect(status().isUnauthorized());
  }
  @Test void rejectsSignupWithoutCsrf() throws Exception {
    mvc.perform(post("/signup").param("username", "salesperson").param("password", "testpass123"))
      .andExpect(status().isForbidden());
  }
  @Test @org.springframework.security.test.context.support.WithMockUser(username="ramkumar")
  void logoutUsesFreshSessionTokenAndInvalidatesSession() throws Exception {
    org.mockito.Mockito.when(users.findByUsername("ramkumar")).thenReturn(java.util.Optional.of(new SalesUser("ramkumar","hash")));
    var response=mvc.perform(get("/auth/csrf").servletPath("/auth/csrf")).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store")).andReturn();
    var session=(org.springframework.mock.web.MockHttpSession)response.getRequest().getSession(false);
    var token=new com.fasterxml.jackson.databind.ObjectMapper().readTree(response.getResponse().getContentAsString());
    mvc.perform(post("/logout").session(session).header(token.get("headerName").asText(),token.get("token").asText())).andExpect(status().isNoContent());
    assertTrue(session.isInvalid());
  }
  @Test @org.springframework.security.test.context.support.WithMockUser(username="ramkumar")
  void logoutStillRejectsMissingCsrfToken() throws Exception {
    mvc.perform(post("/logout")).andExpect(status().isForbidden());
  }
  @Test void incorrectCredentialsReturnToLoginWithError() throws Exception {
    mvc.perform(post("/login").with(csrf()).param("username", "unknown").param("password", "wrongpassword"))
      .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login?error"));
  }
  @Test void disabledUserCannotSignIn() throws Exception {
    SalesUser u=new SalesUser("office",encoder.encode("password123"));u.accountEnabled=false;
    org.mockito.Mockito.when(users.findByUsername("office")).thenReturn(java.util.Optional.of(u));
    mvc.perform(post("/login").with(csrf()).param("username","office").param("password","password123")).andExpect(redirectedUrl("/login?error"));
  }
  @Test void publicSignupIsDisabled() throws Exception {
    mvc.perform(post("/signup").with(csrf()).param("username", "SalesPerson").param("password", "testpass123"))
      .andExpect(status().isUnauthorized());
    org.mockito.Mockito.verify(users,org.mockito.Mockito.never()).saveAndFlush(any());
  }
  @Test @org.springframework.security.test.context.support.WithMockUser(username="sales-office")
  void restrictedUserIsCheckedBySecurityFilterChain() throws Exception {
    SalesUser u=new SalesUser("sales-office","hash");u.allowedModules="SALES,PURCHASE,ATTENDANCE,STOCK";
    org.mockito.Mockito.when(users.findByUsername("sales-office")).thenReturn(java.util.Optional.of(u));
    mvc.perform(get("/cash.html").servletPath("/cash.html")).andExpect(status().isForbidden());
    mvc.perform(get("/api/team").servletPath("/api/team")).andExpect(status().isForbidden());
    mvc.perform(get("/api/suppliers").servletPath("/api/suppliers")).andExpect(status().isForbidden());
    mvc.perform(get("/api/orders").servletPath("/api/orders")).andExpect(result->assertNotEquals(403,result.getResponse().getStatus()));
    mvc.perform(post("/api/stock/purchases").servletPath("/api/stock/purchases").with(csrf())).andExpect(result->assertNotEquals(403,result.getResponse().getStatus()));
    mvc.perform(post("/api/suppliers/1/payments").servletPath("/api/suppliers/1/payments").with(csrf())).andExpect(status().isForbidden());
  }
  @Test @org.springframework.security.test.context.support.WithMockUser(username="ramkumar")
  void ownerPassesTeamSecurityCheck() throws Exception {
    org.mockito.Mockito.when(users.findByUsername("ramkumar")).thenReturn(java.util.Optional.of(new SalesUser("ramkumar","hash")));
    mvc.perform(get("/api/team").servletPath("/api/team")).andExpect(result->assertNotEquals(403,result.getResponse().getStatus()));
  }
}

