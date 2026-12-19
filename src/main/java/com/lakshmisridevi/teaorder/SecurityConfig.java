package com.lakshmisridevi.teaorder;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

@Configuration
class SecurityConfig {
  @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
  @Bean UserDetailsService userDetailsService(SalesUserRepository users) {
    return name -> users.findByUsername(name.trim().toLowerCase(java.util.Locale.ROOT))
      .map(u -> User.withUsername(u.username).password(u.passwordHash).disabled(Boolean.FALSE.equals(u.accountEnabled)).roles("SALES").build())
      .orElseThrow(() -> new UsernameNotFoundException("User not found"));
  }
  @Bean SecurityFilterChain securityFilterChain(HttpSecurity http, SalesUserRepository users, TeamRoleRepository roles) throws Exception {
    return http.authorizeHttpRequests(auth -> auth
        .requestMatchers("/signup", "/signup.html").denyAll()
        .requestMatchers("/login", "/login.html", "/auth.css", "/auth.js", "/auth/csrf", "/zzz-logo.jpeg", "/error").permitAll()
        .anyRequest().authenticated())
      .formLogin(form -> form.loginPage("/login").failureUrl("/login?error").defaultSuccessUrl("/", true).permitAll())
      .logout(logout -> logout.logoutSuccessUrl("/login?logout"))
      .exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED), new AntPathRequestMatcher("/api/**")))
      .addFilterAfter(new TeamAccessFilter(users,roles), org.springframework.security.web.authentication.AnonymousAuthenticationFilter.class)
      .httpBasic(Customizer.withDefaults()).build();
  }
}


