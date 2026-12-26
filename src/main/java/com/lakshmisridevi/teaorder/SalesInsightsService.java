package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Executes only predefined, read-only queries; no model-generated SQL is used. */
@Service
class SalesInsightsService {
  @PersistenceContext EntityManager em;

  @Transactional(readOnly=true)
  SalesInsightAnswer answer(SalesInsightPlan plan){
    if(plan==null||plan.from()==null||plan.to()==null||plan.metric()==null)throw new IllegalArgumentException("Please specify a sales question and a date.");
    if("customer_count".equals(plan.metric())){Long count=em.createQuery("select count(c) from Customer c where coalesce(c.archived,false)=false",Long.class).getSingleResult();return new SalesInsightAnswer("You have "+count+" active customers across all towns. Archived customers are not included.",plan);}
    if("stock".equals(plan.metric()))return stock(plan);
    if(!List.of("sales_total","order_count").contains(plan.metric()))throw new IllegalArgumentException("I can currently answer sales total and order count questions.");
    if(plan.from().isAfter(plan.to())||plan.from().plusDays(366).isBefore(plan.to()))throw new IllegalArgumentException("Choose a valid date range of at most 367 days.");
    String town=plan.town()==null?"":plan.town().trim();if(town.length()>200)throw new IllegalArgumentException("Town name is too long.");
    String canonical=null;if(!town.isEmpty()){List<String> matches=em.createQuery("select t.name from Town t where lower(t.name)=:name",String.class).setParameter("name",town.toLowerCase(Locale.ROOT)).setMaxResults(2).getResultList();if(matches.size()!=1)throw new IllegalArgumentException("I could not find a unique town named '"+town+"'. Please use its exact name.");canonical=matches.get(0);}
    // Order timestamps are stored as India-local LocalDateTime values, not UTC instants.
    var start=plan.from().atStartOfDay();var end=plan.to().plusDays(1).atStartOfDay();
    String filter=" where (o.fulfillmentStatus='DISPATCHED' or o.fulfillmentStatus is null) and coalesce(o.dispatchedAt,o.createdAt)>=:start and coalesce(o.dispatchedAt,o.createdAt)<:end"+(canonical==null?"":" and lower(o.customer.town.name)=:town");
    var sum=em.createQuery("select coalesce(sum(o.total),0) from TeaOrder o"+filter,BigDecimal.class).setParameter("start",start).setParameter("end",end);
    var count=em.createQuery("select count(o) from TeaOrder o"+filter,Long.class).setParameter("start",start).setParameter("end",end);
    if(canonical!=null){sum.setParameter("town",canonical.toLowerCase(Locale.ROOT));count.setParameter("town",canonical.toLowerCase(Locale.ROOT));}
    BigDecimal amount=sum.getSingleResult();Long orders=count.getSingleResult();String range=plan.from().equals(plan.to())?plan.from().toString():plan.from()+" to "+plan.to();String location=canonical==null?"all towns":canonical;
    NumberFormat money=NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN"));money.setMinimumFractionDigits(2);money.setMaximumFractionDigits(2);
    String value="order_count".equals(plan.metric())?orders+" dispatched orders":"₹"+money.format(amount)+" across "+orders+" dispatched orders";
    return new SalesInsightAnswer("For "+location+" on "+range+" (India time): "+value+". These figures include dispatched orders only.",new SalesInsightPlan(plan.metric(),plan.from(),plan.to(),canonical));
  }
  private SalesInsightAnswer stock(SalesInsightPlan plan){
    String term=plan.productQuery()==null?"":plan.productQuery().trim().toLowerCase(Locale.ROOT);
    var query=em.createQuery("select p from Product p where coalesce(p.archived,false)=false"+(term.isEmpty()?"":" and (locate(:term,lower(p.name))>0 or locate(:term,lower(coalesce(p.category,'')))>0)")+" order by lower(p.name),p.id",Product.class);
    if(!term.isEmpty())query.setParameter("term",term);List<Product> products=query.setMaxResults(201).getResultList();
    if(products.isEmpty())return new SalesInsightAnswer(term.isEmpty()?"There are no active products in stock.":"I could not find an active product or category matching '"+plan.productQuery()+"'. Try a shorter name.",plan);
    StringBuilder answer=new StringBuilder("Current stock by product and recorded unit:\n");
    for(Product p:products.subList(0,Math.min(200,products.size()))){String unit=p.packSize==null||p.packSize.isBlank()?"unit not specified":p.packSize;answer.append("• ").append(p.name).append(" (").append(unit).append("): ").append(p.getStockQuantity().stripTrailingZeros().toPlainString()).append(" ").append(unit).append("\n");}
    if(products.size()>200)answer.append("Showing the first 200 products. Ask for a specific product or category.\n");
    answer.append("Quantities use each product's recorded unit; units are not converted or added together. Open orders do not reserve stock.");return new SalesInsightAnswer(answer.toString(),plan);
  }
}
record SalesInsightPlan(String metric,LocalDate from,LocalDate to,String town,String productQuery){SalesInsightPlan(String metric,LocalDate from,LocalDate to,String town){this(metric,from,to,town,null);}}
record SalesInsightAnswer(String message,SalesInsightPlan plan){}
