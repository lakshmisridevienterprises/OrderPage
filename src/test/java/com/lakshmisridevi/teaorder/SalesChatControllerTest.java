package com.lakshmisridevi.teaorder;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SalesChatControllerTest {
  @Test void followUpUsesOnlyTheCurrentSessionPlan(){
    LocalDate day=LocalDate.of(2026,12,21);SalesInsightPlan first=new SalesInsightPlan("sales_total",day,day,null),second=new SalesInsightPlan("sales_total",day,day,"Town");AtomicReference<SalesInsightPlan> seen=new AtomicReference<>();SalesQuestionInterpreter interpreter=(text,previous)->{seen.set(previous);return previous==null?first:second;};SalesInsightsService insights=mock(SalesInsightsService.class);when(insights.answer(first)).thenReturn(new SalesInsightAnswer("First result",first));when(insights.answer(second)).thenReturn(new SalesInsightAnswer("Town result",second));SalesChatController controller=new SalesChatController(insights,interpreter,mock(SalesUserRepository.class),mock(TeamRoleRepository.class));MockHttpSession a=new MockHttpSession(),b=new MockHttpSession();
    assertEquals("First result",controller.chat(new ChatQuestion("today"),a,()->"a").message());assertEquals("Town result",controller.chat(new ChatQuestion("in Town"),a,()->"a").message());assertEquals(first,seen.get());controller.chat(new ChatQuestion("today"),b,()->"b");assertNull(seen.get());controller.clear(a);controller.chat(new ChatQuestion("today"),a,()->"a");assertNull(seen.get());
  }
  @Test void unknownReportsDoNotExecuteQueries(){SalesInsightsService insights=mock(SalesInsightsService.class);SalesQuestionInterpreter interpreter=(q,p)->new SalesInsightPlan("unsupported",LocalDate.now(),LocalDate.now(),null);SalesChatController controller=new SalesChatController(insights,interpreter,mock(SalesUserRepository.class),mock(TeamRoleRepository.class));assertFalse(controller.chat(new ChatQuestion("delete data"),new MockHttpSession(),()->"a").answered());verifyNoInteractions(insights);}
  @Test void stockRequiresCurrentStockPermission(){
    SalesInsightsService insights=mock(SalesInsightsService.class);SalesUserRepository users=mock(SalesUserRepository.class);TeamRoleRepository roles=mock(TeamRoleRepository.class);SalesUser user=new SalesUser("seller","hash");user.teamRoleId=4L;when(users.findByUsername("seller")).thenReturn(java.util.Optional.of(user));TeamRole role=new TeamRole();role.allowedModules="SALES";when(roles.findById(4L)).thenReturn(java.util.Optional.of(role));
    SalesInsightPlan plan=new SalesInsightPlan("stock",LocalDate.now(),LocalDate.now(),null);SalesChatController controller=new SalesChatController(insights,(q,p)->plan,users,roles);
    assertFalse(controller.chat(new ChatQuestion("show stock"),new MockHttpSession(),()->"seller").answered());verifyNoInteractions(insights);
    role.allowedModules="SALES,STOCK";when(insights.answer(plan)).thenReturn(new SalesInsightAnswer("Stock data",plan));assertEquals("Stock data",controller.chat(new ChatQuestion("show stock"),new MockHttpSession(),()->"seller").message());
    role.allowedModules="SALES";assertFalse(controller.chat(new ChatQuestion("show stock"),new MockHttpSession(),()->"seller").answered());verify(insights,times(1)).answer(plan);
  }
  @Test void customerCountRequiresCustomerAccess(){
    SalesInsightsService insights=mock(SalesInsightsService.class);SalesUserRepository users=mock(SalesUserRepository.class);TeamRoleRepository roles=mock(TeamRoleRepository.class);SalesUser user=new SalesUser("analyst","hash");user.allowedModules="DASHBOARD";when(users.findByUsername("analyst")).thenReturn(java.util.Optional.of(user));
    SalesInsightPlan plan=new SalesInsightPlan("customer_count",LocalDate.now(),LocalDate.now(),null);SalesChatController controller=new SalesChatController(insights,(q,p)->plan,users,roles);
    assertFalse(controller.chat(new ChatQuestion("total customers"),new MockHttpSession(),()->"analyst").answered());verifyNoInteractions(insights);
    user.allowedModules="DASHBOARD,SALES";when(insights.answer(plan)).thenReturn(new SalesInsightAnswer("Customer count",plan));assertEquals("Customer count",controller.chat(new ChatQuestion("total customers"),new MockHttpSession(),()->"analyst").message());
    user.accountEnabled=false;assertFalse(controller.chat(new ChatQuestion("total customers"),new MockHttpSession(),()->"analyst").answered());
  }
}
