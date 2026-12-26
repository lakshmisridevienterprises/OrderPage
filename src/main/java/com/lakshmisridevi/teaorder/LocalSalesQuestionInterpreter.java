package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Local, deliberately limited question matching; no external AI service or SQL generation. */
@Service
class LocalSalesQuestionInterpreter implements SalesQuestionInterpreter {
  @PersistenceContext EntityManager em;
  private static final ZoneId INDIA=ZoneId.of("Asia/Kolkata");
  private static final Pattern UNSUPPORTED=Pattern.compile("\\b(stock|inventory|purchase|purchases|supplier|suppliers|creditor|creditors|debtor|debtors|customer|customers|profit|margin|cost|payment|payments|cash|upi|balance|balances|product|products|quantity|quantities|pending|undispatched|cancelled|canceled|compare|comparison|versus|breakdown|average|highest|lowest|top|list|above|below|between|each|per|group|break|weekwise|monthwise|townwise)\\b");
  @Override @Transactional(readOnly=true) public SalesInsightPlan interpret(String question,SalesInsightPlan previous){
    String q=question.toLowerCase(Locale.ROOT).replace('’','\'').trim();LocalDate today=LocalDate.now(INDIA),from=today,to=today;String town=null;
    String clean=q.replaceAll("\\s+"," ").replaceAll("[?.!]+$","").trim();
    if(clean.matches("^(?:how many (?:total |active )?customers(?: do we have| are there)?|(?:what(?: is|'s)?|show|show me|tell me|give me|i want to know) (?:the |my |our )?(?:total (?:number of )?|number of |count of )?(?:active )?customers|(?:total (?:number of )?|number of |count of )customers|(?:(?:what is|show) )?(?:the )?(?:total )?customer count)$"))return new SalesInsightPlan("customer_count",today,today,null);
    Matcher product=Pattern.compile("^(?:(?:what(?: is|'s| are)?|show|show me|check|tell me|current|available|the|my|our)\\s+)*(?:stock|inventory)(?:\\s+(?:quantity|level))?\\s+(?:of|for)\\s+(.+)$").matcher(clean);
    Matcher available=Pattern.compile("^how (?:many|much)\\s+(.+?)\\s+(?:is |are )?(?:in stock|available|left)$").matcher(clean);
    if(product.matches()||available.matches()){String term=product.matches()?product.group(1):available.group(1);term=term.replaceFirst("^(?:the |product )","").trim();if(!term.isEmpty()&&term.length()<=200)return new SalesInsightPlan("stock",today,today,null,term);return unsupported(today);}
    if(clean.matches("^(?:(?:show|list|what is|what are|tell me|show me|check|current|available|my|our|the|total|product|all)\\s+)*(?:stock|inventory)(?:\\s+(?:levels|report|available|details|on hand|by product|by products))?$"))return new SalesInsightPlan("stock",today,today,null,null);
    if(previous!=null&&!List.of("sales_total","order_count").contains(previous.metric()))previous=null;
    if(UNSUPPORTED.matcher(q).find()||Pattern.compile("\\b(by|versus|vs|or|which|where|who|details|salesperson|salesman)\\b").matcher(q).find()||q.contains(" and ")||q.contains("day before yesterday")||q.contains("not dispatched")||q.contains("not yet")||q.contains("created orders")||q.contains("placed orders")||q.contains("all time")||q.contains("all-time"))return unsupported(today);
    boolean hasSales=Pattern.compile("\\b(sale|sales|order|orders|bill|bills|dispatch|dispatches|dispatched)\\b").matcher(q).find();boolean count=Pattern.compile("\\b(how many|count|number of|number|how much number)\\b").matcher(q).find();
    String metric=hasSales?(count||(!q.contains("sale")&&q.matches(".*\\b(order|orders|bill|bills|dispatch|dispatches|dispatched)\\b.*")&&!q.contains("value")&&!q.contains("amount"))?"order_count":"sales_total"):previous==null?null:(count?"order_count":previous.metric());
    if(metric==null)return unsupported(today);
    boolean dateSpecified=true;Matcher recent=Pattern.compile("\\blast\\s+(\\d{1,3})\\s+days?\\b").matcher(q);Matcher dates=Pattern.compile("\\b(\\d{4}-\\d{2}-\\d{2}|\\d{1,2}[/-]\\d{1,2}[/-]\\d{4})\\b").matcher(q);List<LocalDate> explicit=new ArrayList<>();try{while(dates.find()){String date=dates.group(1);DateTimeFormatter format=date.matches("\\d{4}-.*")?DateTimeFormatter.ISO_LOCAL_DATE:DateTimeFormatter.ofPattern(date.contains("/")?"d/M/uuuu":"d-M-uuuu").withResolverStyle(ResolverStyle.STRICT);explicit.add(LocalDate.parse(date,format));}}catch(DateTimeParseException ex){return unsupported(today);}if(explicit.size()>2||(explicit.size()==2&&!q.matches(".*\\b(from|between)\\b.*\\b(to|through|until)\\b.*"))||(explicit.size()>0&&Pattern.compile("\\b(today|yesterday|this|last)\\b").matcher(q).find()))return unsupported(today);
    try{
      if(!explicit.isEmpty()){from=explicit.get(0);to=explicit.size()==2?explicit.get(1):from;}
      else if(q.contains("yesterday")){from=today.minusDays(1);to=from;}
      else if(q.contains("today")){from=today;to=today;}
      else if(q.contains("last month")){from=today.minusMonths(1).withDayOfMonth(1);to=from.with(TemporalAdjusters.lastDayOfMonth());}
      else if(q.contains("this month")||q.contains("current month")){from=today.withDayOfMonth(1);}
      else if(q.contains("last week")){from=today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1);to=from.plusDays(6);}
      else if(q.contains("this week")||q.contains("current week")){from=today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));}
      else if(q.contains("last year")){from=today.minusYears(1).withDayOfYear(1);to=from.with(TemporalAdjusters.lastDayOfYear());}
      else if(q.contains("this year")||q.contains("current year")){from=today.withDayOfYear(1);}
      else if(recent.find()){int days=Integer.parseInt(recent.group(1));if(days<1||days>366)return unsupported(today);from=today.minusDays(days-1);}
      else dateSpecified=false;
    }catch(DateTimeParseException e){return unsupported(today);}
    if(!dateSpecified&&Pattern.compile("\\b(january|february|march|april|may|june|july|august|september|october|november|december|tomorrow|date|weekly|monthly|yearly|daily|weeks?|months?|years?|days?|\\d{2,4})\\b").matcher(q).find())return unsupported(today);
    List<String> towns=em.createQuery("select t.name from Town t order by t.name",String.class).getResultList();for(String candidate:towns){if(candidate==null||candidate.isBlank())continue;Pattern match=Pattern.compile("(?<![\\p{L}\\p{N}])"+Pattern.quote(candidate.toLowerCase(Locale.ROOT))+"(?![\\p{L}\\p{N}])");if(match.matcher(q).find()){if(town!=null&&!town.equalsIgnoreCase(candidate))return unsupported(today);town=candidate;}}
    if(town==null&&Pattern.compile("\\b(in|at|from|for)\\s+(?!today\\b|yesterday\\b|this\\b|last\\b|current\\b|all\\b|india\\b|the\\s+(?:current|last|previous)\\b|\\d)[\\p{L}]").matcher(q).find())return unsupported(today);
    if((!hasSales&&town==null&&!dateSpecified)||(previous==null&&!dateSpecified))return unsupported(today);
    if(previous!=null){if(!dateSpecified){from=previous.from();to=previous.to();}if(town==null&&(!hasSales||q.contains("same town")||q.contains("that town")||q.contains("there"))&&!q.contains("all towns")&&!q.contains("every town"))town=previous.town();}
    return new SalesInsightPlan(metric,from,to,town);
  }
  private SalesInsightPlan unsupported(LocalDate today){return new SalesInsightPlan("unsupported",today,today,null);}
}
