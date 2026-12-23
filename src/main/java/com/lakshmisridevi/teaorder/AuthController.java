package com.lakshmisridevi.teaorder;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.util.Locale;

@Controller
class AuthController {
  private final SalesUserRepository users;
  private final PasswordEncoder passwords;
  AuthController(SalesUserRepository users, PasswordEncoder passwords) { this.users = users; this.passwords = passwords; }
  @GetMapping("/login") String login() { return "forward:/login.html"; }
  @GetMapping("/signup") String signup() { return "forward:/signup.html"; }
  @GetMapping("/auth/csrf") @ResponseBody CsrfToken csrf(CsrfToken token, jakarta.servlet.http.HttpServletResponse response) { response.setHeader("Cache-Control", "no-store"); return token; }
  @PostMapping("/signup") String register(@RequestParam String username, @RequestParam String password) {
    String name = username.trim().toLowerCase(Locale.ROOT);
    if (!name.matches("[a-z0-9._-]{3,50}") || password.length() < 8 || password.length() > 72)
      return "redirect:/signup?invalid";
    try { users.saveAndFlush(new SalesUser(name, passwords.encode(password))); }
    catch (DataIntegrityViolationException e) { return "redirect:/signup?exists"; }
    return "redirect:/login?registered";
  }
}

