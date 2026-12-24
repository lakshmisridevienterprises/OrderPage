package com.lakshmisridevi.teaorder;

import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/team/roles")
class TeamRoleController {
  static final Set<String> MODULES=Set.of("SALES","PURCHASE","ATTENDANCE","STOCK","CASH","PRODUCTS","DEBTORS","CREDITORS","DASHBOARD","DISPATCH","LINEMEN","EXPENSES");
  private final TeamRoleRepository roles;
  TeamRoleController(TeamRoleRepository roles){this.roles=roles;}
  @GetMapping List<TeamRoleView> list(){return roles.findAll().stream().sorted(Comparator.comparing(r->r.name.toLowerCase(Locale.ROOT))).map(TeamRoleController::view).toList();}
  @PostMapping @ResponseStatus(HttpStatus.CREATED) TeamRoleView create(@RequestBody TeamRoleRequest request){String name=validName(request.name());TeamRole role=new TeamRole();role.name=name;role.normalizedName=name.toLowerCase(Locale.ROOT);role.allowedModules=validModules(request.modules());try{return view(roles.saveAndFlush(role));}catch(DataIntegrityViolationException e){throw new IllegalArgumentException("This role already exists.");}}
  @PutMapping("/{id}") TeamRoleView update(@PathVariable Long id,@RequestBody TeamRoleRequest request){TeamRole role=roles.findById(id).orElseThrow(()->new IllegalArgumentException("Role not found."));role.allowedModules=validModules(request.modules());return view(roles.saveAndFlush(role));}
  @ExceptionHandler(IllegalArgumentException.class) @ResponseStatus(HttpStatus.BAD_REQUEST) Map<String,String> invalid(IllegalArgumentException e){return Map.of("message",e.getMessage());}
  static String validName(String value){String name=value==null?"":value.trim().replaceAll("\\s+"," ");if(name.isEmpty()||name.length()>50)throw new IllegalArgumentException("Enter a role name of up to 50 characters.");return name;}
  static String validModules(Set<String> value){if(value==null||value.isEmpty()||!MODULES.containsAll(value))throw new IllegalArgumentException("Select at least one valid tab.");return String.join(",",new TreeSet<>(value));}
  static TeamRoleView view(TeamRole role){return new TeamRoleView(role.id,role.name,role.allowedModules.isBlank()?List.of():List.of(role.allowedModules.split(",")));}
}
record TeamRoleRequest(String name,Set<String> modules){}
record TeamRoleView(Long id,String name,List<String> modules){}


