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
  TeamController(SalesUserRepository users,PasswordEncoder passwords){this.users=users;this.passwords=passwords;}
  @GetMapping List<TeamUserView> list(){return users.findAll().stream().map(TeamController::view).toList();}
  @PostMapping TeamUserView create(@RequestBody TeamUserRequest request){
    String name=request.username()==null?"":request.username().trim().toLowerCase(Locale.ROOT);
    if(!name.matches("[a-z0-9._-]{3,50}")||request.password()==null||request.password().length()<8||request.password().length()>72)throw new IllegalArgumentException("Enter a username and a password of 8 to 72 characters.");
    SalesUser u=new SalesUser(name,passwords.encode(request.password()));u.teamRole=role(request.role());u.allowedModules=modules(request.modules());u.accountEnabled=true;
    try{return view(users.saveAndFlush(u));}catch(DataIntegrityViolationException e){throw new IllegalArgumentException("This username already exists.");}
  }
  @PutMapping("/{id}") TeamUserView update(@PathVariable Long id,@RequestBody TeamUserUpdate request){
    SalesUser u=users.findById(id).orElseThrow(()->new IllegalArgumentException("User not found."));
    if("ramkumar".equals(u.username))throw new IllegalArgumentException("The owner account cannot be changed here.");
    u.teamRole=role(request.role());u.allowedModules=modules(request.modules());u.accountEnabled=request.enabled();return view(users.saveAndFlush(u));
  }
  @ExceptionHandler(IllegalArgumentException.class) @ResponseStatus(org.springframework.http.HttpStatus.BAD_REQUEST) java.util.Map<String,String> invalid(IllegalArgumentException e){return java.util.Map.of("message",e.getMessage());}
  private static String role(String value){String role=value==null?"":value.trim();if(role.isEmpty()||role.length()>50)throw new IllegalArgumentException("Enter a role name.");return role;}
  private static String modules(Set<String> value){if(value==null||!MODULES.containsAll(value))throw new IllegalArgumentException("Select valid tabs.");return String.join(",",new TreeSet<>(value));}
  private static TeamUserView view(SalesUser u){return new TeamUserView(u.id,u.username,u.teamRole,u.allowedModules==null?List.of():List.of(u.allowedModules.split(",")),!Boolean.FALSE.equals(u.accountEnabled));}
}
record TeamUserRequest(String username,String password,String role,Set<String> modules){}
record TeamUserUpdate(String role,Set<String> modules,boolean enabled){}
record TeamUserView(Long id,String username,String role,List<String> modules,boolean enabled){}

