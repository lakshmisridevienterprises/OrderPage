package com.lakshmisridevi.teaorder;

import jakarta.persistence.*;
import jakarta.transaction.Transactional;
import java.math.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
class ProfitLossService {
  @PersistenceContext EntityManager em;
  private static final BigDecimal ZERO=BigDecimal.ZERO;
  private static final MathContext MC=new MathContext(24,RoundingMode.HALF_UP);

  @Transactional
  ProfitLossView report(LocalDate from,LocalDate to){
    ExpenseController.validateDates(from,to);
    List<TeaOrder> orders=em.createQuery("from TeaOrder o where o.fulfillmentStatus='DISPATCHED' and coalesce(o.dispatchedAt,o.createdAt)>=:from and coalesce(o.dispatchedAt,o.createdAt)<:end order by o.id",TeaOrder.class).setParameter("from",from.atStartOfDay()).setParameter("end",to.plusDays(1).atStartOfDay()).getResultList();
    Long unknownOrders=em.createQuery("select count(o) from TeaOrder o where o.fulfillmentStatus is null and coalesce(o.dispatchedAt,o.createdAt)>=:from and coalesce(o.dispatchedAt,o.createdAt)<:end",Long.class).setParameter("from",from.atStartOfDay()).setParameter("end",to.plusDays(1).atStartOfDay()).getSingleResult();
    Map<Long,TeaOrder> selected=new HashMap<>();BigDecimal revenue=ZERO;for(TeaOrder o:orders){selected.put(o.id,o);if(o.total!=null)revenue=revenue.add(o.total);}
    Map<Key,BigDecimal> expected=new HashMap<>();if(!selected.isEmpty())for(OrderLine l:em.createQuery("select l from OrderLine l join fetch l.product where l.order.id in :ids",OrderLine.class).setParameter("ids",selected.keySet()).getResultList()){Key k=new Key(l.order.id,l.product.id);expected.merge(k,l.quantity,BigDecimal::add);}
    List<StockMovement> movements=em.createQuery("select m from StockMovement m join fetch m.product left join fetch m.saleOrder order by m.id",StockMovement.class).getResultList();
    Map<Long,Pool> pools=new HashMap<>();Map<Key,BigDecimal> actual=new HashMap<>(),costs=new HashMap<>();Set<Long> unreliableProducts=new HashSet<>();
    for(StockMovement m:movements){if(m.product==null||m.product.id==null||m.quantity==null||m.quantity.signum()<=0)continue;Long id=m.product.id;Pool pool=pools.computeIfAbsent(id,k->new Pool());pool.product=m.product;
      if("PURCHASE".equals(m.movementType)){if(m.unitPrice==null||m.unitPrice.signum()<0){unreliableProducts.add(id);pool.qty=pool.qty.add(m.quantity);continue;}pool.value=pool.value.add(m.quantity.multiply(m.unitPrice,MC));pool.qty=pool.qty.add(m.quantity);}
      else if("SALE".equals(m.movementType)){boolean enough=pool.qty.compareTo(m.quantity)>=0&&pool.qty.signum()>0;BigDecimal cost=ZERO;if(enough){cost=pool.value.multiply(m.quantity,MC).divide(pool.qty,MC);pool.value=pool.value.subtract(cost);pool.qty=pool.qty.subtract(m.quantity);if(pool.qty.signum()==0)pool.value=ZERO;}else{unreliableProducts.add(id);pool.qty=pool.qty.subtract(m.quantity);pool.value=ZERO;}
        if(m.saleOrder!=null&&selected.containsKey(m.saleOrder.id)){Key k=new Key(m.saleOrder.id,id);actual.merge(k,m.quantity,BigDecimal::add);if(enough)costs.merge(k,cost,BigDecimal::add);}
      }
    }
    for(var entry:pools.entrySet())if(entry.getValue().product.getStockQuantity().compareTo(entry.getValue().qty)!=0)unreliableProducts.add(entry.getKey());
    Set<Long> incomplete=new HashSet<>();BigDecimal cost=ZERO;for(var entry:expected.entrySet()){Key k=entry.getKey();if(unreliableProducts.contains(k.product())||!actual.containsKey(k)||actual.get(k).compareTo(entry.getValue())!=0||!costs.containsKey(k))incomplete.add(k.order());else cost=cost.add(costs.get(k));}
    for(Key k:actual.keySet())if(!expected.containsKey(k))incomplete.add(k.order());
    for(TeaOrder o:orders)if(expected.keySet().stream().noneMatch(k->k.order().equals(o.id)))incomplete.add(o.id);
    BigDecimal expenses=em.createQuery("select coalesce(sum(e.amount),0) from Expense e where e.paidDate>=:from and e.paidDate<=:to",BigDecimal.class).setParameter("from",from).setParameter("to",to).getSingleResult();
    revenue=revenue.setScale(2,RoundingMode.HALF_UP);expenses=expenses.setScale(2,RoundingMode.HALF_UP);cost=cost.setScale(2,RoundingMode.HALF_UP);
    boolean complete=incomplete.isEmpty();BigDecimal gross=complete?revenue.subtract(cost):null,net=complete?gross.subtract(expenses):null;
    return new ProfitLossView(from,to,revenue,complete?cost:null,gross,expenses,net,orders.size(),incomplete.size(),unknownOrders,complete);
  }
  private record Key(Long order,Long product){}
  private static class Pool {BigDecimal qty=ZERO,value=ZERO;Product product;}
}
record ProfitLossView(LocalDate from,LocalDate to,BigDecimal sales,BigDecimal costOfGoods,BigDecimal grossProfit,BigDecimal paidExpenses,BigDecimal netProfit,int orderCount,int ordersWithUnknownCost,long unconfirmedOrders,boolean complete){}
