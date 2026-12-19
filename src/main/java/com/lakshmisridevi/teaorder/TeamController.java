package com.lakshmisridevi.teaorder;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/team")
class TeamController {
  private static final Set<String> MODULES=Set.of("SALES","PURCHASE","ATTENDANCE","STOCK","CASH","PRODUCTS","DEBTORS","CREDITORS","DASHBOARD");
  private final SalesUserRepository users;
  private final PasswordEncoder passwords;
  private final TeamRoleRepository roles;
  TeamController(SalesUserRepository users,PasswordEncoder passwords,TeamRoleRepository roles){this.users=users;this.passwords=passwords;this.roles=roles;}
  @GetMapping List<TeamUserView> list(){return users.findAll().stream().map(this::view).toList();}
  @PostMapping TeamUserView create(@RequestBody TeamUserRequest request){
    String name=request.username()==null?"":request.username().trim().toLowerCase(Locale.ROOT);
    if(!name.matches("[a-z0-9._-]{3,50}")||request.password()==null||request.password().length()<8||request.password().length()>72)throw new IllegalArgumentException("Enter a username and a password of 8 to 72 characters.");
    SalesUser u=new SalesUser(name,passwords.encode(request.password()));assign(u,request.roleId());u.accountEnabled=true;
    try{return view(users.saveAndFlush(u));}catch(DataIntegrityViolationException e){throw new IllegalArgumentException("This username already exists.");}
  }
  @PutMapping("/{id}") TeamUserView update(@PathVariable Long id,@RequestBody TeamUserUpdate request){
    SalesUser u=users.findById(id).orElseThrow(()->new IllegalArgumentException("User not found."));
    if("ramkumar".equals(u.username))throw new IllegalArgumentException("The owner account cannot be changed here.");
    assign(u,request.roleId());u.accountEnabled=request.enabled();return view(users.saveAndFlush(u));
  }
  @PutMapping("/{id}/password") java.util.Map<String,String> changePassword(@PathVariable Long id,@RequestBody TeamPasswordRequest request,java.security.Principal principal){
    if(principal==null||!"ramkumar".equals(principal.getName()))throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN);
    SalesUser u=users.findById(id).orElseThrow(()->new IllegalArgumentException("User not found."));
    if("ramkumar".equals(u.username))throw new IllegalArgumentException("The owner password cannot be changed here.");
    if(request.password()==null||request.password().length()<8||request.password().length()>72)throw new IllegalArgumentException("Password must be 8 to 72 characters.");
    u.passwordHash=passwords.encode(request.password());users.saveAndFlush(u);return java.util.Map.of("message","Password changed.");
  }
  @ExceptionHandler(IllegalArgumentException.class) @ResponseStatus(org.springframework.http.HttpStatus.BAD_REQUEST) java.util.Map<String,String> invalid(IllegalArgumentException e){return java.util.Map.of("message",e.getMessage());}
  private void assign(SalesUser u,Long roleId){if(roleId==null)throw new IllegalArgumentException("Choose a role.");TeamRole role=roles.findById(roleId).orElseThrow(()->new IllegalArgumentException("Role not found."));u.teamRoleId=role.id;u.teamRole=role.name;u.allowedModules=role.allowedModules;}
  private TeamUserView view(SalesUser u){TeamRole role=u.teamRoleId==null?null:roles.findById(u.teamRoleId).orElse(null);String name=role==null?u.teamRole:role.name,allowed=role==null?u.allowedModules:role.allowedModules;return new TeamUserView(u.id,u.username,name,u.teamRoleId,allowed==null||allowed.isBlank()?List.of():List.of(allowed.split(",")),!Boolean.FALSE.equals(u.accountEnabled));}
}
record TeamUserRequest(String username,String password,Long roleId){}
record TeamUserUpdate(Long roleId,boolean enabled){}
record TeamPasswordRequest(String password){}
record TeamUserView(Long id,String username,String role,Long roleId,List<String> modules,boolean enabled){}

