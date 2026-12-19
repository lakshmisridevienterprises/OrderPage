package com.lakshmisridevi.teaorder;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController class AccessController {
  private final SalesUserRepository users;
  AccessController(SalesUserRepository users){this.users=users;}
  @GetMapping("/api/access") Map<String,Object> access(Principal principal){SalesUser u=users.findByUsername(principal.getName()).orElseThrow();return Map.of("admin","ramkumar".equals(u.username),"modules",u.allowedModules==null||u.allowedModules.isBlank()?List.of():List.of(u.allowedModules.split(",")));}
}

