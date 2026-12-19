package com.lakshmisridevi.teaorder;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TeamControllerTest {
  @Test void createsUserWithEncodedPasswordAndAssignedModules(){
    SalesUserRepository users=mock(SalesUserRepository.class);TeamRoleRepository roles=mock(TeamRoleRepository.class);TeamRole role=new TeamRole();role.id=1L;role.name="Sales Office";role.allowedModules="SALES,PURCHASE,ATTENDANCE,STOCK";when(roles.findById(1L)).thenReturn(java.util.Optional.of(role));when(users.saveAndFlush(any(SalesUser.class))).thenAnswer(i->i.getArgument(0));var encoder=new BCryptPasswordEncoder();TeamController controller=new TeamController(users,encoder,roles);
    var response=controller.create(new TeamUserRequest("SALES-OFFICE","example-password",1L));
    var capture=org.mockito.ArgumentCaptor.forClass(SalesUser.class);verify(users).saveAndFlush(capture.capture());assertEquals("sales-office",response.username());assertTrue(encoder.matches("example-password",capture.getValue().passwordHash));assertTrue(response.modules().contains("SALES"));assertFalse(response.modules().contains("CASH"));
  }
  @Test void rejectsUnrecognizedModule(){TeamRoleController c=new TeamRoleController(mock(TeamRoleRepository.class));assertThrows(IllegalArgumentException.class,()->c.create(new TeamRoleRequest("Custom",Set.of("ADMIN"))));}
}

