package com.lakshmisridevi.teaorder;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TeamControllerTest {
  @Test void createsUserWithEncodedPasswordAndAssignedModules(){
    SalesUserRepository users=mock(SalesUserRepository.class);when(users.saveAndFlush(any(SalesUser.class))).thenAnswer(i->i.getArgument(0));var encoder=new BCryptPasswordEncoder();TeamController controller=new TeamController(users,encoder);
    var response=controller.create(new TeamUserRequest("SALES-OFFICE","example-password","Sales Office",Set.of("SALES","PURCHASE","ATTENDANCE","STOCK")));
    var capture=org.mockito.ArgumentCaptor.forClass(SalesUser.class);verify(users).saveAndFlush(capture.capture());assertEquals("sales-office",response.username());assertTrue(encoder.matches("example-password",capture.getValue().passwordHash));assertTrue(response.modules().contains("SALES"));assertFalse(response.modules().contains("CASH"));
  }
  @Test void rejectsUnrecognizedModule(){TeamController c=new TeamController(mock(SalesUserRepository.class),new BCryptPasswordEncoder());assertThrows(IllegalArgumentException.class,()->c.create(new TeamUserRequest("user","password123","Custom",Set.of("ADMIN"))));}
}

