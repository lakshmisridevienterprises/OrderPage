package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@RestController @RequestMapping("/api")
class ApiController {
  @PersistenceContext EntityManager em;
  @GetMapping("/towns") List<Town> towns(){return em.createQuery("from Town t order by t.name",Town.class).getResultList();}
  @GetMapping("/customers") List<Customer> customers(@RequestParam Long townId){return em.createQuery("from Customer c where c.town.id=:id order by c.name",Customer.class).setParameter("id",townId).getResultList();}
  @GetMapping("/products") List<Product> products(){return em.createQuery("from Product p order by p.name",Product.class).getResultList();}
  @GetMapping("/orders") List<OrderSummary> orders(){
    List<TeaOrder> orders=em.createQuery("select o from TeaOrder o join fetch o.customer c join fetch c.town order by o.createdAt desc",TeaOrder.class).getResultList();
    return orders.stream().map(o -> new OrderSummary(o.id,o.customer.id,o.customer.town.id,o.customer.name,o.customer.town.name,o.customer.phone,o.notes,o.total,o.createdAt,
      em.createQuery("from OrderLine l join fetch l.product where l.order.id=:orderId",OrderLine.class).setParameter("orderId",o.id).getResultList().stream()
        .map(l -> new OrderItemSummary(l.product.name,l.product.packSize,l.quantity,l.unitPrice,l.lineTotal)).toList())).toList();
  }
  @PostMapping("/orders") @ResponseStatus(HttpStatus.CREATED) @Transactional OrderResponse create(@Valid @RequestBody CreateOrder request){
    Customer customer=em.find(Customer.class,request.customerId()); if(customer==null) throw new IllegalArgumentException("Customer was not found");
    TeaOrder order=new TeaOrder(); order.customer=customer; order.notes=request.notes(); order.createdAt=LocalDateTime.now(); order.total=BigDecimal.ZERO; em.persist(order);
    for(LineRequest input:request.lines()) { Product p=em.find(Product.class,input.productId()); if(p==null) throw new IllegalArgumentException("Product was not found"); BigDecimal price=input.unitPrice()==null?p.price:input.unitPrice(); OrderLine l=new OrderLine(); l.order=order;l.product=p;l.quantity=input.quantity();l.unitPrice=price;l.lineTotal=price.multiply(BigDecimal.valueOf(input.quantity())); order.total=order.total.add(l.lineTotal);em.persist(l); }
    em.flush(); return new OrderResponse(order.id,order.total,"Order #"+order.id+" created successfully");
  }
  @ResponseStatus(HttpStatus.BAD_REQUEST) @ExceptionHandler({IllegalArgumentException.class}) java.util.Map<String,String> invalid(Exception e){return java.util.Map.of("message",e.getMessage());}
}
record CreateOrder(@NotNull Long customerId, String notes, @NotEmpty List<@Valid LineRequest> lines){}
record LineRequest(@NotNull Long productId,@Min(1) int quantity,@DecimalMin(value="0.00",inclusive=true) BigDecimal unitPrice){}
record OrderResponse(Long id,BigDecimal total,String message){}
record OrderSummary(Long id,Long customerId,Long townId,String customerName,String townName,String phone,String notes,BigDecimal total,LocalDateTime createdAt,List<OrderItemSummary> lines){}
record OrderItemSummary(String productName,String packSize,int quantity,BigDecimal unitPrice,BigDecimal lineTotal){}

