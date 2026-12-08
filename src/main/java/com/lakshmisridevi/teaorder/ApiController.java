package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.security.Principal;

@RestController @RequestMapping("/api")
class ApiController {
  @PersistenceContext EntityManager em;
  @GetMapping("/me") java.util.Map<String,String> me(Principal principal){return java.util.Map.of("username",principal.getName());}
  @GetMapping("/towns") List<Town> towns(){return em.createQuery("from Town t order by t.name",Town.class).getResultList();}
  @GetMapping("/customers") List<Customer> customers(@RequestParam Long townId){return em.createQuery("from Customer c where c.town.id=:id order by c.name",Customer.class).setParameter("id",townId).getResultList();}
  @PostMapping("/customers") @ResponseStatus(HttpStatus.CREATED) @Transactional CustomerResponse createCustomer(@Valid @RequestBody CreateCustomer request){
    String townName=request.town().trim().replaceAll("\\s+"," ");
    if(townName.isBlank()) throw new IllegalArgumentException("Town is required");
    List<Town> matches=em.createQuery("from Town t where lower(trim(t.name))=lower(:name) order by t.id",Town.class).setParameter("name",townName).setMaxResults(1).getResultList();
    Town town;if(matches.isEmpty()){town=new Town(townName);em.persist(town);}else town=matches.get(0);
    Customer customer=new Customer(request.name().trim(),request.phone().trim(),request.address().trim(),town);
    customer.secondPhone=trimOptional(request.secondPhone());customer.shopName=trimOptional(request.shopName());customer.referenceName=trimOptional(request.referenceName());em.persist(customer);em.flush();
    return new CustomerResponse(customer.id,customer.name,customer.phone,customer.secondPhone,customer.shopName,customer.referenceName,customer.address,town.id,town.name);
  }
  private static String trimOptional(String value){return value==null||value.isBlank()?null:value.trim();}
  @GetMapping("/products") List<Product> products(){return em.createQuery("from Product p order by p.name",Product.class).getResultList();}
  @GetMapping("/orders") List<OrderSummary> orders(){
    List<TeaOrder> orders=em.createQuery("select o from TeaOrder o join fetch o.customer c join fetch c.town order by o.createdAt desc",TeaOrder.class).getResultList();
    return orders.stream().map(o -> new OrderSummary(o.id,o.customer.id,o.customer.town.id,o.customer.name,o.customer.town.name,o.customer.phone,o.notes,o.total,o.createdAt,o.createdBy,o.paymentStatus,o.paymentMethod,o.receivedBy,o.receivedAt,
      em.createQuery("from OrderLine l join fetch l.product where l.order.id=:orderId",OrderLine.class).setParameter("orderId",o.id).getResultList().stream()
        .map(l -> new OrderItemSummary(l.product.name,l.product.packSize,l.quantity,l.unitPrice,l.lineTotal)).toList())).toList();
  }
  @PostMapping("/orders") @ResponseStatus(HttpStatus.CREATED) @Transactional OrderResponse create(@Valid @RequestBody CreateOrder request, Principal principal){
    Customer customer=em.find(Customer.class,request.customerId()); if(customer==null) throw new IllegalArgumentException("Customer was not found");
    TeaOrder order=new TeaOrder(); order.customer=customer; order.notes=request.notes(); order.createdAt=LocalDateTime.now(); order.createdBy=principal.getName(); order.paymentStatus="PENDING"; order.total=BigDecimal.ZERO; em.persist(order);
    for(LineRequest input:request.lines()) { Product p=em.find(Product.class,input.productId()); if(p==null) throw new IllegalArgumentException("Product was not found"); BigDecimal price=input.unitPrice()==null?p.price:input.unitPrice(); OrderLine l=new OrderLine(); l.order=order;l.product=p;l.quantity=input.quantity();l.unitPrice=price;l.lineTotal=price.multiply(BigDecimal.valueOf(input.quantity())); order.total=order.total.add(l.lineTotal);em.persist(l); }
    em.flush(); return new OrderResponse(order.id,order.total,"Order #"+order.id+" created successfully");
  }
  @PostMapping("/orders/{id}/receive") @Transactional java.util.Map<String,String> receive(@PathVariable Long id, @Valid @RequestBody ReceivePayment request, Principal principal){
    int changed=em.createQuery("update TeaOrder o set o.paymentStatus='RECEIVED', o.paymentMethod=:method, o.receivedBy=:user, o.receivedAt=:time where o.id=:id and o.receivedAt is null and (o.paymentStatus is null or o.paymentStatus <> 'RECEIVED')")
      .setParameter("method",request.paymentMethod().name()).setParameter("user",principal.getName()).setParameter("time",LocalDateTime.now()).setParameter("id",id).executeUpdate();
    if(changed==0) throw new IllegalArgumentException("Order was not found or has already been marked received");
    return java.util.Map.of("message","Payment marked as received");
  }
  @ResponseStatus(HttpStatus.BAD_REQUEST) @ExceptionHandler({IllegalArgumentException.class}) java.util.Map<String,String> invalid(Exception e){return java.util.Map.of("message",e.getMessage());}
}
record CreateOrder(@NotNull Long customerId, String notes, @NotEmpty List<@Valid LineRequest> lines){}
record CreateCustomer(@NotBlank @Size(max=200) String name,@NotBlank @Size(max=50) String phone,@NotBlank @Size(max=250) String address,@NotBlank @Size(max=120) String town,@Size(max=50) String secondPhone,@Size(max=200) String shopName,@Size(max=200) String referenceName){}
record CustomerResponse(Long id,String name,String phone,String secondPhone,String shopName,String referenceName,String address,Long townId,String townName){}
record LineRequest(@NotNull Long productId,@Min(1) int quantity,@DecimalMin(value="0.00",inclusive=true) BigDecimal unitPrice){}
record OrderResponse(Long id,BigDecimal total,String message){}
enum PaymentMethod { CASH, UPI }
record ReceivePayment(@NotNull PaymentMethod paymentMethod){}
record OrderSummary(Long id,Long customerId,Long townId,String customerName,String townName,String phone,String notes,BigDecimal total,LocalDateTime createdAt,String createdBy,String paymentStatus,String paymentMethod,String receivedBy,LocalDateTime receivedAt,List<OrderItemSummary> lines){}
record OrderItemSummary(String productName,String packSize,int quantity,BigDecimal unitPrice,BigDecimal lineTotal){}


