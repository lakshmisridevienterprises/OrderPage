package com.lakshmisridevi.teaorder;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController class AccessController {
  private final SalesUserRepository users;
  private final TeamRoleRepository roles;
  AccessController(SalesUserRepository users,TeamRoleRepository roles){this.users=users;this.roles=roles;}
  @GetMapping("/api/access") Map<String,Object> access(Principal principal){SalesUser u=users.findByUsername(principal.getName()).orElseThrow();String permissions=u.teamRoleId==null?u.allowedModules:roles.findById(u.teamRoleId).map(r->r.allowedModules).orElse("");return Map.of("admin","ramkumar".equals(u.username),"modules",permissions==null||permissions.isBlank()?List.of():List.of(permissions.split(",")));}
}

