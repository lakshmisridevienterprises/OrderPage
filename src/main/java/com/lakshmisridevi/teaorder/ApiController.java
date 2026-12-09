package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.LockModeType;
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
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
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
  @PostMapping("/products") @ResponseStatus(HttpStatus.CREATED) @Transactional Product createProduct(@Valid @RequestBody CreateProduct request){
    String name=request.name().trim().replaceAll("\\s+"," "), unit=request.packSize().trim().replaceAll("\\s+"," ");
    List<Product> matches=em.createQuery("from Product p where lower(trim(p.name))=lower(:name) and lower(trim(p.packSize))=lower(:unit)",Product.class).setParameter("name",name).setParameter("unit",unit).setMaxResults(1).getResultList();
    if(!matches.isEmpty())throw new IllegalArgumentException("A product with this name and unit already exists");
    Product product=new Product(name,unit,request.price());product.stockQuantity=0L;em.persist(product);em.flush();return product;
  }
  @GetMapping("/orders") List<OrderSummary> orders(){
    List<TeaOrder> orders=em.createQuery("select o from TeaOrder o join fetch o.customer c join fetch c.town order by o.createdAt desc",TeaOrder.class).getResultList();
    return orders.stream().map(o -> new OrderSummary(o.id,o.customer.id,o.customer.town.id,o.customer.name,o.customer.town.name,o.customer.phone,o.notes,o.total,o.createdAt,o.createdBy,o.paymentStatus,o.paymentMethod,o.receivedBy,o.receivedAt,
      em.createQuery("from OrderLine l join fetch l.product where l.order.id=:orderId",OrderLine.class).setParameter("orderId",o.id).getResultList().stream()
        .map(l -> new OrderItemSummary(l.product.name,l.product.packSize,l.quantity,l.unitPrice,l.lineTotal)).toList())).toList();
  }
  @PostMapping("/orders") @ResponseStatus(HttpStatus.CREATED) @Transactional OrderResponse create(@Valid @RequestBody CreateOrder request, Principal principal){
    Customer customer=em.find(Customer.class,request.customerId()); if(customer==null) throw new IllegalArgumentException("Customer was not found");
    Map<Long,Long> quantities=new TreeMap<>(); for(LineRequest line:request.lines()) quantities.merge(line.productId(),(long)line.quantity(),Long::sum);
    Map<Long,Product> locked=new TreeMap<>(); for(var entry:quantities.entrySet()){Product p=em.find(Product.class,entry.getKey(),LockModeType.PESSIMISTIC_WRITE); if(p==null) throw new IllegalArgumentException("Product was not found"); if(p.getStockQuantity()<entry.getValue()) throw new IllegalArgumentException("Not enough stock for "+p.name+": "+p.getStockQuantity()+" available, "+entry.getValue()+" needed. Record a purchase first."); locked.put(entry.getKey(),p);}
    TeaOrder order=new TeaOrder(); order.customer=customer; order.notes=request.notes(); order.createdAt=LocalDateTime.now(); order.createdBy=principal.getName(); order.paymentStatus="PENDING"; order.total=BigDecimal.ZERO; em.persist(order);
    for(var entry:quantities.entrySet()){Product p=locked.get(entry.getKey());p.stockQuantity=p.getStockQuantity()-entry.getValue();}
    for(LineRequest input:request.lines()) { Product p=locked.get(input.productId()); BigDecimal price=input.unitPrice()==null?p.price:input.unitPrice(); OrderLine l=new OrderLine(); l.order=order;l.product=p;l.quantity=input.quantity();l.unitPrice=price;l.lineTotal=price.multiply(BigDecimal.valueOf(input.quantity())); order.total=order.total.add(l.lineTotal);em.persist(l); StockMovement movement=new StockMovement(); movement.product=p;movement.movementType="SALE";movement.quantity=input.quantity();movement.unitPrice=price;movement.partyName=customer.name;movement.transactionDate=LocalDate.now(ZoneId.of("Asia/Kolkata"));movement.createdAt=LocalDateTime.now();movement.createdBy=principal.getName();movement.saleOrder=order;em.persist(movement); }
    em.flush(); return new OrderResponse(order.id,order.total,"Order #"+order.id+" created successfully");
  }
  @PostMapping("/stock/purchases") @ResponseStatus(HttpStatus.CREATED) @Transactional Map<String,String> purchase(@Valid @RequestBody PurchaseRequest input,Principal principal){
    Product p=em.find(Product.class,input.productId(),LockModeType.PESSIMISTIC_WRITE);if(p==null)throw new IllegalArgumentException("Product was not found");
    try {p.stockQuantity=Math.addExact(p.getStockQuantity(),input.quantity());} catch(ArithmeticException e){throw new IllegalArgumentException("Quantity is too large");}
    StockMovement movement=new StockMovement();movement.product=p;movement.movementType="PURCHASE";movement.quantity=input.quantity();movement.unitPrice=input.unitPrice();movement.partyName=input.supplier().trim();movement.transactionDate=input.transactionDate();movement.createdAt=LocalDateTime.now();movement.createdBy=principal.getName();em.persist(movement);
    return Map.of("message","Purchase recorded and stock updated");
  }
  @GetMapping("/stock/movements") List<StockMovementSummary> movements(){return em.createQuery("select m from StockMovement m join fetch m.product left join fetch m.saleOrder order by m.transactionDate desc, m.id desc",StockMovement.class).getResultList().stream().map(m->new StockMovementSummary(m.id,m.product.id,m.product.name,m.product.packSize,m.movementType,m.quantity,m.unitPrice,m.partyName,m.transactionDate,m.createdBy,m.saleOrder==null?null:m.saleOrder.id)).toList();}
  @PostMapping("/orders/{id}/receive") @Transactional java.util.Map<String,String> receive(@PathVariable Long id, @Valid @RequestBody ReceivePayment request, Principal principal){
    int changed=em.createQuery("update TeaOrder o set o.paymentStatus='RECEIVED', o.paymentMethod=:method, o.receivedBy=:user, o.receivedAt=:time where o.id=:id and o.receivedAt is null and (o.paymentStatus is null or o.paymentStatus <> 'RECEIVED')")
      .setParameter("method",request.paymentMethod().name()).setParameter("user",principal.getName()).setParameter("time",LocalDateTime.now()).setParameter("id",id).executeUpdate();
    if(changed==0) throw new IllegalArgumentException("Order was not found or has already been marked received");
    return java.util.Map.of("message","Payment marked as received");
  }
  @ResponseStatus(HttpStatus.BAD_REQUEST) @ExceptionHandler({IllegalArgumentException.class}) java.util.Map<String,String> invalid(Exception e){return java.util.Map.of("message",e.getMessage());}
}
record CreateOrder(@NotNull Long customerId, String notes, @NotEmpty List<@Valid LineRequest> lines){}
record CreateProduct(@NotBlank @Size(max=200) String name,@NotBlank @Size(max=100) String packSize,@NotNull @DecimalMin("0.00") @jakarta.validation.constraints.Digits(integer=12,fraction=2) BigDecimal price){}
record CreateCustomer(@NotBlank @Size(max=200) String name,@NotBlank @Size(max=50) String phone,@NotBlank @Size(max=250) String address,@NotBlank @Size(max=120) String town,@Size(max=50) String secondPhone,@Size(max=200) String shopName,@Size(max=200) String referenceName){}
record CustomerResponse(Long id,String name,String phone,String secondPhone,String shopName,String referenceName,String address,Long townId,String townName){}
record LineRequest(@NotNull Long productId,@Min(1) int quantity,@DecimalMin(value="0.00",inclusive=true) BigDecimal unitPrice){}
record PurchaseRequest(@NotNull Long productId,@Min(1) long quantity,@NotNull @DecimalMin("0.00") @jakarta.validation.constraints.Digits(integer=12,fraction=2) BigDecimal unitPrice,@NotBlank @Size(max=200) String supplier,@NotNull LocalDate transactionDate){}
record StockMovementSummary(Long id,Long productId,String productName,String packSize,String movementType,long quantity,BigDecimal unitPrice,String partyName,LocalDate transactionDate,String createdBy,Long orderId){}
record OrderResponse(Long id,BigDecimal total,String message){}
enum PaymentMethod { CASH, UPI }
record ReceivePayment(@NotNull PaymentMethod paymentMethod){}
record OrderSummary(Long id,Long customerId,Long townId,String customerName,String townName,String phone,String notes,BigDecimal total,LocalDateTime createdAt,String createdBy,String paymentStatus,String paymentMethod,String receivedBy,LocalDateTime receivedAt,List<OrderItemSummary> lines){}
record OrderItemSummary(String productName,String packSize,int quantity,BigDecimal unitPrice,BigDecimal lineTotal){}

