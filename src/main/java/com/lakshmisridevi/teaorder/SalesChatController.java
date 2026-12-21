package com.lakshmisridevi.teaorder;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import java.util.ArrayDeque;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/sales-chat")
class SalesChatController {
  private final SalesInsightsService insights;
  private final SalesQuestionInterpreter interpreter;
  private final ConcurrentHashMap<String,ArrayDeque<Long>> requests=new ConcurrentHashMap<>();
  SalesChatController(SalesInsightsService insights,SalesQuestionInterpreter interpreter){this.insights=insights;this.interpreter=interpreter;}

  @PostMapping ChatAnswer chat(@Valid @RequestBody ChatQuestion question,HttpSession session,Principal principal){
    ArrayDeque<Long> times=requests.computeIfAbsent(principal.getName(),k->new ArrayDeque<>());synchronized(times){long now=System.currentTimeMillis();while(!times.isEmpty()&&times.peekFirst()<now-60000)times.removeFirst();if(times.size()>=8)throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Please wait a minute before asking more questions.");times.addLast(now);}
    SalesInsightPlan previous=(SalesInsightPlan)session.getAttribute("salesChatPlan");SalesInsightPlan plan=interpreter.interpret(question.message(),previous);
    if(plan==null||"unsupported".equals(plan.metric()))return new ChatAnswer("I can currently answer questions about dispatched sales totals and order counts by date and town. Try ‘What were today's sales?’",false);
    try{SalesInsightAnswer answer=insights.answer(plan);session.setAttribute("salesChatPlan",answer.plan());return new ChatAnswer(answer.message(),true);}catch(IllegalArgumentException e){return new ChatAnswer(e.getMessage(),false);}
  }
  @DeleteMapping void clear(HttpSession session){session.removeAttribute("salesChatPlan");}
}
record ChatQuestion(@NotBlank @Size(max=500) String message){}
record ChatAnswer(String message,boolean answered){}

interface SalesQuestionInterpreter { SalesInsightPlan interpret(String question,SalesInsightPlan previous); }

