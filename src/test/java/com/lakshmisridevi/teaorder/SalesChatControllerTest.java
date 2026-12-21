package com.lakshmisridevi.teaorder;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SalesChatControllerTest {
  @Test void followUpUsesOnlyTheCurrentSessionPlan(){
    LocalDate day=LocalDate.of(2026,12,21);SalesInsightPlan first=new SalesInsightPlan("sales_total",day,day,null),second=new SalesInsightPlan("sales_total",day,day,"Town");AtomicReference<SalesInsightPlan> seen=new AtomicReference<>();SalesQuestionInterpreter interpreter=(text,previous)->{seen.set(previous);return previous==null?first:second;};SalesInsightsService insights=mock(SalesInsightsService.class);when(insights.answer(first)).thenReturn(new SalesInsightAnswer("First result",first));when(insights.answer(second)).thenReturn(new SalesInsightAnswer("Town result",second));SalesChatController controller=new SalesChatController(insights,interpreter);MockHttpSession a=new MockHttpSession(),b=new MockHttpSession();
    assertEquals("First result",controller.chat(new ChatQuestion("today"),a,()->"a").message());assertEquals("Town result",controller.chat(new ChatQuestion("in Town"),a,()->"a").message());assertEquals(first,seen.get());controller.chat(new ChatQuestion("today"),b,()->"b");assertNull(seen.get());controller.clear(a);controller.chat(new ChatQuestion("today"),a,()->"a");assertNull(seen.get());
  }
  @Test void unknownReportsDoNotExecuteQueries(){SalesInsightsService insights=mock(SalesInsightsService.class);SalesQuestionInterpreter interpreter=(q,p)->new SalesInsightPlan("unsupported",LocalDate.now(),LocalDate.now(),null);SalesChatController controller=new SalesChatController(insights,interpreter);assertFalse(controller.chat(new ChatQuestion("delete data"),new MockHttpSession(),()->"a").answered());verifyNoInteractions(insights);}
}
