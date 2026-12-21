package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Executes only predefined, read-only queries; no model-generated SQL is used. */
@Service
class SalesInsightsService {
  private static final ZoneId INDIA=ZoneId.of("Asia/Kolkata");
  @PersistenceContext EntityManager em;

  @Transactional(readOnly=true)
  SalesInsightAnswer answer(SalesInsightPlan plan){
    if(plan==null||plan.from()==null||plan.to()==null||plan.metric()==null)throw new IllegalArgumentException("Please specify a sales question and a date.");
    if(!List.of("sales_total","order_count").contains(plan.metric()))throw new IllegalArgumentException("I can currently answer sales total and order count questions.");
    if(plan.from().isAfter(plan.to())||plan.from().plusDays(366).isBefore(plan.to()))throw new IllegalArgumentException("Choose a valid date range of at most 367 days.");
    String town=plan.town()==null?"":plan.town().trim();if(town.length()>200)throw new IllegalArgumentException("Town name is too long.");
    String canonical=null;if(!town.isEmpty()){List<String> matches=em.createQuery("select t.name from Town t where lower(t.name)=:name",String.class).setParameter("name",town.toLowerCase(Locale.ROOT)).setMaxResults(2).getResultList();if(matches.size()!=1)throw new IllegalArgumentException("I could not find a unique town named '"+town+"'. Please use its exact name.");canonical=matches.get(0);}
    var start=plan.from().atStartOfDay(INDIA).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();var end=plan.to().plusDays(1).atStartOfDay(INDIA).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    String filter=" where (o.fulfillmentStatus='DISPATCHED' or o.fulfillmentStatus is null) and coalesce(o.dispatchedAt,o.createdAt)>=:start and coalesce(o.dispatchedAt,o.createdAt)<:end"+(canonical==null?"":" and lower(o.customer.town.name)=:town");
    var sum=em.createQuery("select coalesce(sum(o.total),0) from TeaOrder o"+filter,BigDecimal.class).setParameter("start",start).setParameter("end",end);
    var count=em.createQuery("select count(o) from TeaOrder o"+filter,Long.class).setParameter("start",start).setParameter("end",end);
    if(canonical!=null){sum.setParameter("town",canonical.toLowerCase(Locale.ROOT));count.setParameter("town",canonical.toLowerCase(Locale.ROOT));}
    BigDecimal amount=sum.getSingleResult();Long orders=count.getSingleResult();String range=plan.from().equals(plan.to())?plan.from().toString():plan.from()+" to "+plan.to();String location=canonical==null?"all towns":canonical;
    NumberFormat money=NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN"));money.setMinimumFractionDigits(2);money.setMaximumFractionDigits(2);
    String value="order_count".equals(plan.metric())?orders+" dispatched orders":"₹"+money.format(amount)+" across "+orders+" dispatched orders";
    return new SalesInsightAnswer("For "+location+" on "+range+" (India time): "+value+". These figures include dispatched orders only.",new SalesInsightPlan(plan.metric(),plan.from(),plan.to(),canonical));
  }
}
record SalesInsightPlan(String metric,LocalDate from,LocalDate to,String town){}
record SalesInsightAnswer(String message,SalesInsightPlan plan){}
