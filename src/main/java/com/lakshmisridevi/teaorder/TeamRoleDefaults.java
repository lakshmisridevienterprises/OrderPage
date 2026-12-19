package com.lakshmisridevi.teaorder;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

@Component class TeamRoleDefaults implements ApplicationRunner {
  private final TeamRoleRepository roles;
  TeamRoleDefaults(TeamRoleRepository roles){this.roles=roles;}
  @Override public void run(ApplicationArguments args){create("Sales Office","ATTENDANCE,PURCHASE,SALES,STOCK");create("Accounts Office","ATTENDANCE,CASH,PRODUCTS,PURCHASE,SALES,STOCK");create("Dispatch","DISPATCH");}
  private void create(String name,String modules){String key=name.toLowerCase(java.util.Locale.ROOT);if(roles.findByNormalizedName(key).isPresent())return;TeamRole r=new TeamRole();r.name=name;r.normalizedName=key;r.allowedModules=modules;try{roles.saveAndFlush(r);}catch(DataIntegrityViolationException e){if(roles.findByNormalizedName(key).isEmpty())throw e;}}
}


