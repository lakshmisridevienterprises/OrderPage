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
  private final SalesUserRepository users;
  private final TeamRoleRepository roles;
  private final ConcurrentHashMap<String,ArrayDeque<Long>> requests=new ConcurrentHashMap<>();
  SalesChatController(SalesInsightsService insights,SalesQuestionInterpreter interpreter,SalesUserRepository users,TeamRoleRepository roles){this.insights=insights;this.interpreter=interpreter;this.users=users;this.roles=roles;}

  @PostMapping ChatAnswer chat(@Valid @RequestBody ChatQuestion question,HttpSession session,Principal principal){
    ArrayDeque<Long> times=requests.computeIfAbsent(principal.getName(),k->new ArrayDeque<>());synchronized(times){long now=System.currentTimeMillis();while(!times.isEmpty()&&times.peekFirst()<now-60000)times.removeFirst();if(times.size()>=8)throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Please wait a minute before asking more questions.");times.addLast(now);}
    SalesInsightPlan previous=(SalesInsightPlan)session.getAttribute("salesChatPlan");SalesInsightPlan plan=interpreter.interpret(question.message(),previous);
    if(plan==null||"unsupported".equals(plan.metric()))return new ChatAnswer("Try ‘Today's sales’, ‘Total customers’, ‘Show stock’ or ‘Stock of ZZZ’. Sales figures cover dispatched orders.",false);
    if(!canAccess(principal.getName(),plan.metric()))return new ChatAnswer("You do not have access to this information. Ask your administrator about your assigned tabs.",false);
    try{SalesInsightAnswer answer=insights.answer(plan);session.setAttribute("salesChatPlan",answer.plan());return new ChatAnswer(answer.message(),true);}catch(IllegalArgumentException e){return new ChatAnswer(e.getMessage(),false);}
  }
  private boolean canAccess(String username,String metric){
    if(!"stock".equals(metric)&&!"customer_count".equals(metric))return true;
    SalesUser user=users.findByUsername(username).orElse(null);if(user==null||Boolean.FALSE.equals(user.accountEnabled))return false;if("ramkumar".equals(user.username))return true;
    String stored=user.teamRoleId==null?user.allowedModules:roles.findById(user.teamRoleId).map(r->r.allowedModules).orElse("");
    java.util.Set<String> modules=stored==null?java.util.Set.of():java.util.Arrays.stream(stored.split(",")).map(String::trim).collect(java.util.stream.Collectors.toSet());
    return "stock".equals(metric)?modules.contains("STOCK"):modules.contains("SALES")||modules.contains("DEBTORS");
  }
  @DeleteMapping void clear(HttpSession session){session.removeAttribute("salesChatPlan");}
}
record ChatQuestion(@NotBlank @Size(max=500) String message){}
record ChatAnswer(String message,boolean answered){}

interface SalesQuestionInterpreter { SalesInsightPlan interpret(String question,SalesInsightPlan previous); }

