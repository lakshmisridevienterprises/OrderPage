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
  @MockBean OrderRepository orders;
  @MockBean org.springframework.jdbc.core.JdbcTemplate jdbc;

  @Test void protectsOrdersWithoutLogin() throws Exception {
    mvc.perform(get("/api/orders")).andExpect(status().isUnauthorized());
  }
  @Test void rejectsSignupWithoutCsrf() throws Exception {
    mvc.perform(post("/signup").param("username", "salesperson").param("password", "testpass123"))
      .andExpect(status().isForbidden());
  }
  @Test void incorrectCredentialsReturnToLoginWithError() throws Exception {
    mvc.perform(post("/login").with(csrf()).param("username", "unknown").param("password", "wrongpassword"))
      .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login?error"));
  }
  @Test void storesHashedPasswordOnSignup() throws Exception {
    mvc.perform(post("/signup").with(csrf()).param("username", "SalesPerson").param("password", "testpass123"))
      .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login?registered"));
    ArgumentCaptor<SalesUser> capture=ArgumentCaptor.forClass(SalesUser.class);
    verify(users).saveAndFlush(capture.capture());
    assertEquals("salesperson",capture.getValue().username);
    assertTrue(encoder.matches("testpass123",capture.getValue().passwordHash));
    assertNotEquals("testpass123",capture.getValue().passwordHash);
  }
  @Test void rejectsShortPasswords() throws Exception {
    mvc.perform(post("/signup").with(csrf()).param("username", "salesperson").param("password", "short"))
      .andExpect(redirectedUrl("/signup?invalid"));
  }
}
