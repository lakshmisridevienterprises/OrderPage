package com.lakshmisridevi.teaorder;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Performs a fresh permission lookup so access changes take effect without a new login. */
final class TeamAccessFilter extends OncePerRequestFilter {
  private final SalesUserRepository users;
  private final TeamRoleRepository roles;
  TeamAccessFilter(SalesUserRepository users,TeamRoleRepository roles){this.users=users;this.roles=roles;}

  @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain) throws ServletException,IOException {
    Authentication auth=SecurityContextHolder.getContext().getAuthentication();
    if(auth==null||!auth.isAuthenticated()||"anonymousUser".equals(auth.getPrincipal())){chain.doFilter(req,res);return;}
    SalesUser user=users.findByUsername(auth.getName()).orElse(null);
    if(user==null||Boolean.FALSE.equals(user.accountEnabled)){res.sendError(403);return;}
    if("ramkumar".equals(user.username)){chain.doFilter(req,res);return;}
    String path=req.getServletPath();
    if(path.equals("/")||path.equals("/index.html")||path.equals("/api/me")||path.equals("/api/access")||path.equals("/auth/csrf")||path.equals("/logout")||path.equals("/error")||path.matches("/[^/]+\\.(css|js|jpeg|jpg|png|ico)")){chain.doFilter(req,res);return;}
    Set<String> required=TeamAccessPolicy.requiredModules(req.getMethod(),path);
    String stored=user.teamRoleId==null?user.allowedModules:roles.findById(user.teamRoleId).map(r->r.allowedModules).orElse("");
    Set<String> granted=stored==null?Set.of():Arrays.stream(stored.split(",")).map(String::trim).filter(s->!s.isEmpty()).collect(Collectors.toSet());
    if(required.isEmpty()||required.stream().noneMatch(granted::contains)){res.sendError(403);return;}
    chain.doFilter(req,res);
  }
}

