package com.lakshmisridevi.teaorder;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TeamRoleControllerTest {
  @Test void createsAndUpdatesRoleTabs(){TeamRoleRepository repo=mock(TeamRoleRepository.class);when(repo.saveAndFlush(any(TeamRole.class))).thenAnswer(i->{TeamRole r=i.getArgument(0);r.id=4L;return r;});TeamRoleController c=new TeamRoleController(repo);TeamRoleView made=c.create(new TeamRoleRequest("  Driver  ",Set.of("SALES","STOCK")));assertEquals("Driver",made.name());assertTrue(made.modules().contains("SALES"));TeamRole existing=new TeamRole();existing.id=4L;existing.name="Driver";existing.allowedModules="SALES,STOCK";when(repo.findById(4L)).thenReturn(Optional.of(existing));TeamRoleView edited=c.update(4L,new TeamRoleRequest("Driver",Set.of("CASH")));assertEquals(java.util.List.of("CASH"),edited.modules());}
  @Test void rejectsEmptyPermissions(){assertThrows(IllegalArgumentException.class,()->TeamRoleController.validModules(Set.of()));}
}

