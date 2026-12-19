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
import java.util.Set;
import java.util.TreeMap;
import java.security.Principal;

@RestController @RequestMapping("/api")
class ApiController {
  @PersistenceContext EntityManager em;
  @GetMapping("/me") java.util.Map<String,String> me(Principal principal){return java.util.Map.of("username",principal.getName());}
  @GetMapping("/towns") List<Town> towns(){return em.createQuery("from Town t order by t.name",Town.class).getResultList();}
  @PostMapping("/towns") @ResponseStatus(HttpStatus.CREATED) @Transactional Town addTown(@Valid @RequestBody NewTown request){
    String name=request.name().trim().replaceAll("\\s+"," ");if(name.isBlank())throw new IllegalArgumentException("Town name is required");
    em.createNativeQuery("select 1 from pg_advisory_xact_lock(72183250)").getSingleResult();
    List<Town> existing=em.createQuery("from Town t order by t.id",Town.class).getResultList();
    if(existing.stream().anyMatch(t->t.name!=null&&t.name.trim().replaceAll("\\s+"," ").equalsIgnoreCase(name)))throw new IllegalArgumentException("This town already exists. Please select it from the list.");Town town=new Town(name);em.persist(town);em.flush();return town;
  }
  @GetMapping("/customers") List<Customer> customers(@RequestParam Long townId){return em.createQuery("from Customer c where c.town.id=:id and (c.archived is null or c.archived=false) order by c.name",Customer.class).setParameter("id",townId).getResultList();}
  @GetMapping("/customers/{id}") CustomerResponse customer(@PathVariable Long id){Customer c=em.find(Customer.class,id);if(c==null||Boolean.TRUE.equals(c.archived))throw new IllegalArgumentException("Customer not found");return customerResponse(c);}
  private CustomerResponse customerResponse(Customer c){return new CustomerResponse(c.id,c.name,c.phone,c.secondPhone,c.shopName,c.referenceName,c.address,c.town.id,c.town.name);}
  @PutMapping("/customers/{id}") @Transactional CustomerResponse updateCustomer(@PathVariable Long id,@Valid @RequestBody UpdateCustomer request){
    Customer c=em.find(Customer.class,id,LockModeType.PESSIMISTIC_WRITE);if(c==null||Boolean.TRUE.equals(c.archived))throw new IllegalArgumentException("Customer not found");
    Town town=em.find(Town.class,request.townId());if(town==null)throw new IllegalArgumentException("Please select an existing town");
    c.name=request.name().trim().replaceAll("\\s+"," ");c.phone=request.phone().trim();c.secondPhone=trimOptional(request.secondPhone());c.shopName=trimOptional(request.shopName());c.referenceName=trimOptional(request.referenceName());c.address=request.address().trim();c.town=town;return customerResponse(c);
  }
  @PostMapping("/customers") @ResponseStatus(HttpStatus.CREATED) @Transactional CustomerResponse createCustomer(@Valid @RequestBody CreateCustomer request){
    String townName=request.town().trim().replaceAll("\\s+"," ");
    if(townName.isBlank()) throw new IllegalArgumentException("Town is required");
    List<Town> matches=em.createQuery("from Town t where lower(trim(t.name))=lower(:name) order by t.id",Town.class).setParameter("name",townName).setMaxResults(1).getResultList();
    if(matches.isEmpty())throw new IllegalArgumentException("Please select an existing town or add it first");Town town=matches.get(0);
    Customer customer=new Customer(request.name().trim(),request.phone().trim(),request.address().trim(),town);
    customer.secondPhone=trimOptional(request.secondPhone());customer.shopName=trimOptional(request.shopName());customer.referenceName=trimOptional(request.referenceName());em.persist(customer);em.flush();
    return new CustomerResponse(customer.id,customer.name,customer.phone,customer.secondPhone,customer.shopName,customer.referenceName,customer.address,town.id,town.name);
  }
  private static String trimOptional(String value){return value==null||value.isBlank()?null:value.trim();}
  @GetMapping("/products") List<Product> products(){List<Product> products=em.createQuery("from Product p where p.archived is null or p.archived=false order by p.name",Product.class).getResultList();java.util.Set<Long> ids=new java.util.HashSet<>(em.createQuery("select i.id from ProductImage i",Long.class).getResultList());products.forEach(p->p.hasImage=ids.contains(p.id));return products;}
  @PostMapping(value="/products/{id}/image",consumes="multipart/form-data") @Transactional Map<String,String> uploadProductImage(@PathVariable Long id,@RequestPart("image") org.springframework.web.multipart.MultipartFile image) throws java.io.IOException {
    Product product=em.find(Product.class,id,LockModeType.PESSIMISTIC_WRITE);if(product==null||Boolean.TRUE.equals(product.archived))throw new IllegalArgumentException("Product not found");
    if(image.isEmpty()||image.getSize()>2L*1024*1024)throw new IllegalArgumentException("Choose a JPG or PNG image of 2 MB or less");
    byte[] bytes=image.getBytes();String type;try{type=paymentImageType(bytes);}catch(IllegalArgumentException e){throw new IllegalArgumentException("Please upload a JPG or PNG product image");}
    try{if(javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes))==null)throw new IllegalArgumentException("The image could not be read");}catch(java.io.IOException e){throw new IllegalArgumentException("The image could not be read");}
    ProductImage saved=em.find(ProductImage.class,id);if(saved==null){saved=new ProductImage();saved.id=id;em.persist(saved);}saved.contentType=type;saved.imageData=bytes;return Map.of("message","Product image saved");
  }
  @GetMapping("/products/{id}/image") org.springframework.http.ResponseEntity<byte[]> productImage(@PathVariable Long id){ProductImage image=em.find(ProductImage.class,id);if(image==null)return org.springframework.http.ResponseEntity.notFound().build();return org.springframework.http.ResponseEntity.ok().contentType(org.springframework.http.MediaType.parseMediaType(image.contentType)).header("X-Content-Type-Options","nosniff").header("Cache-Control","no-store").body(image.imageData);}
  @DeleteMapping("/products/{id}/image") @Transactional Map<String,String> deleteProductImage(@PathVariable Long id){Product product=em.find(Product.class,id,LockModeType.PESSIMISTIC_WRITE);if(product==null||Boolean.TRUE.equals(product.archived))throw new IllegalArgumentException("Product not found");ProductImage image=em.find(ProductImage.class,id);if(image!=null)em.remove(image);return Map.of("message","Product image removed");}
  @GetMapping("/product-categories") List<String> productCategories(){return em.createQuery("select c.name from ProductCategory c order by c.name",String.class).getResultList();}
  @PostMapping("/product-categories") @ResponseStatus(HttpStatus.CREATED) @Transactional Map<String,String> createProductCategory(@Valid @RequestBody NewProductCategory request){String name=request.name().trim().replaceAll("\\s+"," ");if(name.isBlank())throw new IllegalArgumentException("Category name is required");String key=name.toLowerCase(java.util.Locale.ROOT);int created=em.createNativeQuery("insert into product_category (name,normalized_name) values (:name,:key) on conflict (normalized_name) do nothing").setParameter("name",name).setParameter("key",key).executeUpdate();if(created==0)throw new IllegalArgumentException("This category already exists. Please select it from the list.");return Map.of("name",name);}
  private String resolveCategory(String value){String name=trimOptional(value);if(name==null)return null;String key=name.replaceAll("\\s+"," ").toLowerCase(java.util.Locale.ROOT);List<String> names=em.createQuery("select c.name from ProductCategory c where c.normalizedName=:key",String.class).setParameter("key",key).getResultList();if(names.isEmpty())throw new IllegalArgumentException("Please select an existing category");return names.get(0);}
  @PatchMapping("/products/{id}/category") @Transactional Map<String,String> updateProductCategory(@PathVariable Long id,@Valid @RequestBody ProductCategoryRequest request){Product p=em.find(Product.class,id,LockModeType.PESSIMISTIC_WRITE);if(p==null||Boolean.TRUE.equals(p.archived))throw new IllegalArgumentException("Product not found");p.category=resolveCategory(request.category());return Map.of("message","Product category updated");}
  @PatchMapping("/customers/{id}") @Transactional Map<String,String> renameCustomer(@PathVariable Long id,@Valid @RequestBody RenameRequest request){Customer c=em.find(Customer.class,id,LockModeType.PESSIMISTIC_WRITE);if(c==null||Boolean.TRUE.equals(c.archived))throw new IllegalArgumentException("Customer not found");c.name=request.name().trim().replaceAll("\\s+"," ");return Map.of("message","Customer name updated");}
  @DeleteMapping("/customers/{id}") @Transactional Map<String,String> deleteCustomer(@PathVariable Long id){Customer c=em.find(Customer.class,id,LockModeType.PESSIMISTIC_WRITE);if(c==null||Boolean.TRUE.equals(c.archived))throw new IllegalArgumentException("Customer not found");List<TeaOrder> open=em.createQuery("from TeaOrder o where o.customer.id=:id and (o.paymentStatus is null or o.paymentStatus in ('PENDING','PARTIAL'))",TeaOrder.class).setParameter("id",id).getResultList();for(TeaOrder o:open)if(o.paymentStatus==null||o.total.subtract(allocated(o.id)).signum()>0)throw new IllegalArgumentException("Customer cannot be deleted while there is an outstanding or unconfirmed balance");Long pending=em.createQuery("select count(o) from TeaOrder o where o.customer.id=:id and o.fulfillmentStatus='OPEN'",Long.class).setParameter("id",id).getSingleResult();if(pending>0)throw new IllegalArgumentException("Customer cannot be removed while an order awaits dispatch");if(customerCredit(c).signum()>0)throw new IllegalArgumentException("Customer cannot be removed while a credit balance remains");c.archived=true;return Map.of("message","Customer removed");}
  @PatchMapping("/products/{id}") @Transactional Map<String,String> renameProduct(@PathVariable Long id,@Valid @RequestBody RenameRequest request){Product p=em.find(Product.class,id,LockModeType.PESSIMISTIC_WRITE);if(p==null||Boolean.TRUE.equals(p.archived))throw new IllegalArgumentException("Product not found");p.name=request.name().trim().replaceAll("\\s+"," ");return Map.of("message","Product name updated");}
  @DeleteMapping("/products/{id}") @Transactional Map<String,String> deleteProduct(@PathVariable Long id){Product p=em.find(Product.class,id,LockModeType.PESSIMISTIC_WRITE);if(p==null||Boolean.TRUE.equals(p.archived))throw new IllegalArgumentException("Product not found");if(p.getStockQuantity().signum()!=0)throw new IllegalArgumentException("Product cannot be removed while it has stock");Long pending=em.createQuery("select count(l) from OrderLine l where l.product.id=:id and l.order.fulfillmentStatus='OPEN'",Long.class).setParameter("id",id).getSingleResult();if(pending>0)throw new IllegalArgumentException("Product cannot be removed while an order awaits dispatch");p.archived=true;return Map.of("message","Product removed");}
  @PostMapping("/products") @ResponseStatus(HttpStatus.CREATED) @Transactional Product createProduct(@Valid @RequestBody CreateProduct request){
    String name=request.name().trim().replaceAll("\\s+"," "), unit=request.packSize().trim().replaceAll("\\s+"," ");
    List<Product> matches=em.createQuery("from Product p where lower(trim(p.name))=lower(:name) and lower(trim(p.packSize))=lower(:unit)",Product.class).setParameter("name",name).setParameter("unit",unit).setMaxResults(1).getResultList();
    if(!matches.isEmpty())throw new IllegalArgumentException("A product with this name and unit already exists");
    Product product=new Product(name,unit,request.price());product.category=resolveCategory(request.category());product.stockQuantity=BigDecimal.ZERO;em.persist(product);em.flush();return product;
  }
  @GetMapping("/orders") List<OrderSummary> orders(){
    List<TeaOrder> orders=em.createQuery("select o from TeaOrder o join fetch o.customer c join fetch c.town order by o.createdAt desc",TeaOrder.class).getResultList();
    return orders.stream().map(o -> new OrderSummary(o.id,o.customer.id,o.customer.town.id,o.customer.name,o.customer.town.name,o.customer.phone,o.notes,o.total,o.createdAt,o.createdBy,o.paymentStatus,o.paymentMethod,o.receivedBy,o.receivedAt,o.fulfillmentStatus==null?"DISPATCHED":o.fulfillmentStatus,o.dispatchedAt,o.dispatchedBy,
      em.createQuery("from OrderLine l join fetch l.product where l.order.id=:orderId",OrderLine.class).setParameter("orderId",o.id).getResultList().stream()
        .map(l -> new OrderItemSummary(l.product.id,l.product.name,l.product.packSize,l.quantity,l.unitPrice,l.lineTotal,l.product.getStockQuantity(),l.id)).toList(),o.dispatchedLineman,o.creditApplied)).toList();
  }
  @GetMapping("/dispatch/orders") List<DispatchOrderSummary> dispatchOrders(){return orders().stream().map(o->{Customer c=em.find(Customer.class,o.customerId());return new DispatchOrderSummary(o.id(),o.customerId(),o.townId(),o.customerName(),c==null?null:c.shopName,o.townName(),o.phone(),c==null?null:c.address,o.notes(),o.createdAt(),o.createdBy(),o.fulfillmentStatus(),o.dispatchedAt(),o.dispatchedBy(),o.lines().stream().map(l->new DispatchItemSummary(l.productId(),l.productName(),l.packSize(),l.quantity(),l.availableStock(),l.lineId())).toList(),o.dispatchedLineman());}).toList();}
  private boolean isActiveLineman(SalesUser user){if(user==null||Boolean.FALSE.equals(user.accountEnabled))return false;if(user.teamRoleId!=null){TeamRole role=em.find(TeamRole.class,user.teamRoleId);return role!=null&&"linemen".equals(role.normalizedName);}return user.teamRole!=null&&"linemen".equalsIgnoreCase(user.teamRole.trim());}
  @GetMapping("/dispatch/linemen") List<LinemanView> linemen(){return em.createQuery("from SalesUser u order by u.username",SalesUser.class).getResultList().stream().filter(this::isActiveLineman).map(u->new LinemanView(u.id,u.username)).toList();}
  @GetMapping("/dispatch/products") List<DispatchProduct> dispatchProducts(){return em.createQuery("from Product p where p.archived is null or p.archived=false order by p.name",Product.class).getResultList().stream().map(p->new DispatchProduct(p.id,p.name,p.packSize)).toList();}
  @PutMapping("/dispatch/orders/{id}/items") @Transactional Map<String,String> editDispatchItems(@PathVariable Long id,@Valid @RequestBody DispatchEditRequest request){
    TeaOrder order=em.find(TeaOrder.class,id,LockModeType.PESSIMISTIC_WRITE);if(order==null)throw new IllegalArgumentException("Order not found");if(!"OPEN".equals(order.fulfillmentStatus))throw new IllegalArgumentException("Only orders awaiting dispatch can be edited");
    List<OrderLine> existing=em.createQuery("from OrderLine l join fetch l.product where l.order.id=:orderId",OrderLine.class).setParameter("orderId",id).getResultList();
    Map<Long,OrderLine> byId=new java.util.HashMap<>();for(OrderLine line:existing)byId.put(line.id,line);
    if(request.originalLineIds().size()!=byId.size()||!byId.keySet().equals(new java.util.HashSet<>(request.originalLineIds())))throw new IllegalArgumentException("This order changed. Close and reopen it before saving.");
    List<LineRequest> lines=new java.util.ArrayList<>();Set<Long> used=new java.util.HashSet<>();for(DispatchEditLine item:request.lines()){BigDecimal price=null;if(item.lineId()!=null){OrderLine old=byId.get(item.lineId());if(old==null||!used.add(item.lineId())||!old.product.id.equals(item.productId()))throw new IllegalArgumentException("Invalid existing order item");price=old.unitPrice;}lines.add(new LineRequest(item.productId(),item.quantity(),price));}
    Map<Long,Product> products=orderProducts(lines);em.createQuery("delete from OrderLine l where l.order.id=:id").setParameter("id",id).executeUpdate();saveLines(order,lines,products);em.flush();return Map.of("message","Order items updated successfully");
  }
  @PostMapping("/orders") @ResponseStatus(HttpStatus.CREATED) @Transactional OrderResponse create(@Valid @RequestBody CreateOrder request, Principal principal){
    Customer customer=em.find(Customer.class,request.customerId(),LockModeType.PESSIMISTIC_WRITE); if(customer==null||Boolean.TRUE.equals(customer.archived)) throw new IllegalArgumentException("Customer was not found");
    Map<Long,Product> products=orderProducts(request.lines());
    TeaOrder order=new TeaOrder(); order.customer=customer; order.notes=request.notes(); order.createdAt=LocalDateTime.now(); order.createdBy=principal.getName(); order.fulfillmentStatus="OPEN"; order.paymentStatus="NOT_DISPATCHED"; em.persist(order);
    saveLines(order,request.lines(),products);
    em.flush(); return new OrderResponse(order.id,order.total,"Order #"+order.id+" created successfully");
  }
  private Map<Long,Product> orderProducts(List<LineRequest> lines){Map<Long,Product> products=new TreeMap<>();for(Long productId:lines.stream().map(LineRequest::productId).distinct().sorted().toList()){Product p=em.find(Product.class,productId,LockModeType.PESSIMISTIC_WRITE);if(p==null||Boolean.TRUE.equals(p.archived))throw new IllegalArgumentException("Product was not found");products.put(productId,p);}return products;}
  private void saveLines(TeaOrder order,List<LineRequest> lines,Map<Long,Product> products){order.total=BigDecimal.ZERO;for(LineRequest input:lines){Product p=products.get(input.productId());BigDecimal price=input.unitPrice()==null?p.price:input.unitPrice();OrderLine l=new OrderLine();l.order=order;l.product=p;l.quantity=input.quantity();l.unitPrice=price;l.lineTotal=price.multiply(input.quantity()).setScale(2,java.math.RoundingMode.HALF_UP);order.total=order.total.add(l.lineTotal);em.persist(l);}}
  @PutMapping("/orders/{id}") @Transactional OrderResponse editOrder(@PathVariable Long id,@Valid @RequestBody CreateOrder request){
    TeaOrder order=em.find(TeaOrder.class,id,LockModeType.PESSIMISTIC_WRITE);if(order==null)throw new IllegalArgumentException("Order not found");if(!"OPEN".equals(order.fulfillmentStatus))throw new IllegalArgumentException("Only orders awaiting dispatch can be edited");
    if(!order.customer.id.equals(request.customerId()))throw new IllegalArgumentException("The customer cannot be changed on an existing order");
    Map<Long,Product> products=orderProducts(request.lines());em.createQuery("delete from OrderLine l where l.order.id=:id").setParameter("id",id).executeUpdate();order.notes=request.notes();saveLines(order,request.lines(),products);em.flush();return new OrderResponse(order.id,order.total,"Order updated successfully");
  }
  @PostMapping("/orders/{id}/dispatch") @Transactional Map<String,String> dispatch(@PathVariable Long id,@Valid @RequestBody DispatchRequest input,Principal principal){
    TeaOrder order=em.find(TeaOrder.class,id);if(order==null)throw new IllegalArgumentException("Order not found");Customer customer=em.find(Customer.class,order.customer.id,LockModeType.PESSIMISTIC_WRITE);em.refresh(order,LockModeType.PESSIMISTIC_WRITE);if(!"OPEN".equals(order.fulfillmentStatus))throw new IllegalArgumentException("Order has already been dispatched");
    SalesUser lineman=em.find(SalesUser.class,input.linemanId());if(!isActiveLineman(lineman))throw new IllegalArgumentException("Select an active user with the LINEMEN role");
    List<OrderLine> lines=em.createQuery("from OrderLine l join fetch l.product where l.order.id=:orderId",OrderLine.class).setParameter("orderId",id).getResultList();if(lines.isEmpty())throw new IllegalArgumentException("The order has no products");
    Map<Long,BigDecimal> quantities=new TreeMap<>();for(OrderLine line:lines)quantities.merge(line.product.id,line.quantity,BigDecimal::add);
    Map<Long,Product> products=new TreeMap<>();for(var entry:quantities.entrySet()){Product p=em.find(Product.class,entry.getKey(),LockModeType.PESSIMISTIC_WRITE);if(p==null||Boolean.TRUE.equals(p.archived))throw new IllegalArgumentException("A product is no longer available");if(p.getStockQuantity().compareTo(entry.getValue())<0)throw new IllegalArgumentException("Awaiting stock for "+p.name+": "+p.getStockQuantity()+" available, "+entry.getValue()+" required. Record a purchase or edit the order.");products.put(entry.getKey(),p);}
    for(var entry:quantities.entrySet()){Product p=products.get(entry.getKey());p.stockQuantity=p.getStockQuantity().subtract(entry.getValue());}
    for(OrderLine l:lines){StockMovement movement=new StockMovement();movement.product=products.get(l.product.id);movement.movementType="SALE";movement.quantity=l.quantity;movement.unitPrice=l.unitPrice;movement.partyName=order.customer.name;movement.transactionDate=LocalDate.now(ZoneId.of("Asia/Kolkata"));movement.createdAt=LocalDateTime.now();movement.createdBy=principal.getName();movement.saleOrder=order;em.persist(movement);}
    order.fulfillmentStatus="DISPATCHED";order.dispatchedAt=LocalDateTime.now();order.dispatchedBy=principal.getName();order.dispatchedLineman=lineman.username;BigDecimal credit=customerCredit(customer),applied=credit.min(order.total);order.creditApplied=applied;customer.creditBalance=credit.subtract(applied);order.paymentStatus=applied.signum()==0?"PENDING":applied.compareTo(order.total)==0?"RECEIVED":"PARTIAL";if("RECEIVED".equals(order.paymentStatus)){order.receivedAt=order.dispatchedAt;order.receivedBy="Customer credit";order.paymentMethod="CREDIT";}return Map.of("message","Order dispatched and stock updated");
  }
  @PostMapping("/stock/purchases") @ResponseStatus(HttpStatus.CREATED) @Transactional Map<String,String> purchase(@Valid @RequestBody PurchaseRequest input,Principal principal){
    Product p=em.find(Product.class,input.productId(),LockModeType.PESSIMISTIC_WRITE);if(p==null||Boolean.TRUE.equals(p.archived))throw new IllegalArgumentException("Product was not found");
    p.stockQuantity=p.getStockQuantity().add(input.quantity());if(p.stockQuantity.compareTo(new BigDecimal("9999999999999999.999"))>0)throw new IllegalArgumentException("Quantity is too large");
    String supplierName=input.supplier().trim().replaceAll("\\s+"," ");String key=supplierName.toLowerCase(java.util.Locale.ROOT);List<Supplier> found=em.createQuery("from Supplier s where s.normalizedName=:name",Supplier.class).setParameter("name",key).getResultList();Supplier supplier;if(found.isEmpty()){supplier=new Supplier();supplier.name=supplierName;supplier.normalizedName=key;em.persist(supplier);em.flush();}else{supplier=em.find(Supplier.class,found.get(0).id,LockModeType.PESSIMISTIC_WRITE);}
    StockMovement movement=new StockMovement();movement.product=p;movement.movementType="PURCHASE";movement.quantity=input.quantity();movement.unitPrice=input.unitPrice();movement.partyName=supplierName;movement.supplier=supplier;movement.purchasePaymentStatus=input.paymentStatus().name();movement.purchaseAmount=input.unitPrice().multiply(input.quantity()).setScale(2,java.math.RoundingMode.HALF_UP);movement.transactionDate=input.transactionDate();movement.createdAt=LocalDateTime.now();movement.createdBy=principal.getName();em.persist(movement);
    return Map.of("message","Purchase recorded and stock updated");
  }
  @GetMapping("/stock/movements") List<StockMovementSummary> movements(){return em.createQuery("select m from StockMovement m join fetch m.product left join fetch m.saleOrder order by m.transactionDate desc, m.id desc",StockMovement.class).getResultList().stream().map(m->new StockMovementSummary(m.id,m.product.id,m.product.name,m.product.packSize,m.movementType,m.quantity,m.unitPrice,m.partyName,m.transactionDate,m.createdBy,m.saleOrder==null?null:m.saleOrder.id,m.purchasePaymentStatus)).toList();}
  @PostMapping("/stock/purchases/{id}/confirm-status") @Transactional Map<String,String> confirmPurchaseStatus(@PathVariable Long id,@Valid @RequestBody PurchaseStatusRequest request){StockMovement movement=em.find(StockMovement.class,id,LockModeType.PESSIMISTIC_WRITE);if(movement==null||!"PURCHASE".equals(movement.movementType)||movement.purchasePaymentStatus!=null)throw new IllegalArgumentException("Purchase was not found or its status is already confirmed");String name=movement.partyName==null?"":movement.partyName.trim().replaceAll("\\s+"," ");if(name.isBlank())throw new IllegalArgumentException("This purchase has no supplier name");String key=name.toLowerCase(java.util.Locale.ROOT);List<Supplier> found=em.createQuery("from Supplier s where s.normalizedName=:name",Supplier.class).setParameter("name",key).getResultList();Supplier supplier;if(found.isEmpty()){supplier=new Supplier();supplier.name=name;supplier.normalizedName=key;em.persist(supplier);em.flush();}else supplier=em.find(Supplier.class,found.get(0).id,LockModeType.PESSIMISTIC_WRITE);movement.supplier=supplier;movement.purchasePaymentStatus=request.paymentStatus().name();movement.purchaseAmount=movement.unitPrice.multiply(movement.quantity).setScale(2,java.math.RoundingMode.HALF_UP);return Map.of("message","Purchase payment status confirmed");}
  private BigDecimal supplierBalance(Long id){BigDecimal billed=em.createQuery("select coalesce(sum(m.purchaseAmount),0) from StockMovement m where m.supplier.id=:id and m.purchasePaymentStatus='UNPAID'",BigDecimal.class).setParameter("id",id).getSingleResult();BigDecimal paid=em.createQuery("select coalesce(sum(p.amount),0) from SupplierPayment p where p.supplier.id=:id",BigDecimal.class).setParameter("id",id).getSingleResult();return billed.subtract(paid);}
  @GetMapping("/suppliers") List<SupplierSummary> suppliers(){return em.createQuery("from Supplier s order by s.name",Supplier.class).getResultList().stream().map(s->new SupplierSummary(s.id,s.name,supplierBalance(s.id))).toList();}
  @GetMapping("/supplier-payments") List<SupplierPaymentSummary> supplierPayments(){return em.createQuery("select p from SupplierPayment p join fetch p.supplier order by p.paidAt desc",SupplierPayment.class).getResultList().stream().map(p->new SupplierPaymentSummary(p.id,p.supplier.id,p.supplier.name,p.amount,p.method,p.paidBy,p.paidAt)).toList();}
  @PostMapping("/suppliers/{id}/payments") @ResponseStatus(HttpStatus.CREATED) @Transactional Map<String,String> supplierPayment(@PathVariable Long id,@Valid @RequestBody PartialPayment input,Principal principal){Supplier supplier=em.find(Supplier.class,id,LockModeType.PESSIMISTIC_WRITE);if(supplier==null)throw new IllegalArgumentException("Supplier not found");BigDecimal balance=supplierBalance(id);SupplierPayment payment=new SupplierPayment();payment.supplier=supplier;payment.amount=input.amount();payment.method=input.paymentMethod().name();payment.paidBy=principal.getName();payment.paidAt=LocalDateTime.now();em.persist(payment);return Map.of("message","Supplier payment recorded","balance",balance.subtract(input.amount()).toPlainString());}
  private BigDecimal customerCredit(Customer c){return c.creditBalance==null?BigDecimal.ZERO:c.creditBalance;}
  private BigDecimal allocated(Long id){BigDecimal amount=em.createQuery("select coalesce(sum(a.amount),0) from PaymentAllocation a where a.saleOrder.id=:id",BigDecimal.class).setParameter("id",id).getSingleResult();TeaOrder order=em.find(TeaOrder.class,id);return (amount==null?BigDecimal.ZERO:amount).add(order==null||order.creditApplied==null?BigDecimal.ZERO:order.creditApplied);}
  private void requirePayableOrder(TeaOrder order){if(order==null)throw new IllegalArgumentException("Order not found");if(order.fulfillmentStatus!=null&&!"DISPATCHED".equals(order.fulfillmentStatus))throw new IllegalArgumentException("Payment can be recorded only after dispatch");if(!"PENDING".equals(order.paymentStatus)&&!"PARTIAL".equals(order.paymentStatus)&&!"RECEIVED".equals(order.paymentStatus))throw new IllegalArgumentException("Payment status for this order must be confirmed first");}
  @GetMapping("/linemen/orders/{id}/balance") @Transactional OrderPaymentBalance orderPaymentBalance(@PathVariable Long id){TeaOrder order=em.find(TeaOrder.class,id);requirePayableOrder(order);BigDecimal due="RECEIVED".equals(order.paymentStatus)?BigDecimal.ZERO:order.total.subtract(allocated(id));return new OrderPaymentBalance(order.id,order.total,due,order.paymentStatus);}
  @GetMapping("/linemen/receipts/{id}") @Transactional PaymentSummary linemanReceipt(@PathVariable Long id,Principal principal){List<CustomerPayment> rows=em.createQuery("select p from CustomerPayment p join fetch p.customer c join fetch c.town where p.id=:id",CustomerPayment.class).setParameter("id",id).getResultList();if(rows.isEmpty())throw new IllegalArgumentException("Receipt not found");CustomerPayment p=rows.get(0);if(p.requestKey==null||!principal.getName().equals(p.receivedBy))throw new IllegalArgumentException("Receipt not found");List<Long> linked=em.createQuery("select a.saleOrder.id from PaymentAllocation a where a.payment.id=:id",Long.class).setParameter("id",id).getResultList();return new PaymentSummary(p.id,p.customer.id,p.customer.name,p.customer.town.id,p.customer.town.name,p.amount,p.method,p.receivedBy,p.receivedAt,null,false,linked.size()==1?linked.get(0):null);}
  @PostMapping(value="/linemen/orders/{id}/payment",consumes="multipart/form-data") @ResponseStatus(HttpStatus.CREATED) @Transactional Map<String,String> orderPayment(@PathVariable Long id,@Valid @RequestPart("payment") LinemanPaymentRequest input,@RequestPart(value="image",required=false) org.springframework.web.multipart.MultipartFile image,Principal principal) throws java.io.IOException {
    byte[] imageBytes=null;String imageType=null;if(image!=null&&!image.isEmpty()){if(input.paymentMethod()!=PaymentMethod.UPI)throw new IllegalArgumentException("Transaction images can only be attached to UPI payments");if(image.getSize()>3L*1024*1024)throw new IllegalArgumentException("Transaction image must be 3 MB or smaller");imageBytes=image.getBytes();imageType=paymentImageType(imageBytes);}
    TeaOrder order=em.find(TeaOrder.class,id);if(order==null)throw new IllegalArgumentException("Order not found");Customer customer=em.find(Customer.class,order.customer.id,LockModeType.PESSIMISTIC_WRITE);em.refresh(order,LockModeType.PESSIMISTIC_WRITE);
    String key=input.requestId().toString();List<CustomerPayment> existing=em.createQuery("from CustomerPayment p where p.requestKey=:key",CustomerPayment.class).setParameter("key",key).setMaxResults(1).getResultList();
    if(!existing.isEmpty()){CustomerPayment p=existing.get(0);Long count=em.createQuery("select count(a) from PaymentAllocation a where a.payment.id=:payment and a.saleOrder.id=:order",Long.class).setParameter("payment",p.id).setParameter("order",id).getSingleResult();if(count!=1||p.amount.compareTo(input.amount())!=0||!p.method.equals(input.paymentMethod().name()))throw new IllegalArgumentException("Payment request does not match the earlier transaction");BigDecimal remaining="RECEIVED".equals(order.paymentStatus)?BigDecimal.ZERO:order.total.subtract(allocated(id));return Map.of("message","Payment was already recorded","receiptId",p.id.toString(),"balance",remaining.toPlainString());}
    requirePayableOrder(order);BigDecimal due="RECEIVED".equals(order.paymentStatus)?BigDecimal.ZERO:order.total.subtract(allocated(id)).max(BigDecimal.ZERO);
    CustomerPayment payment=new CustomerPayment();payment.customer=customer;payment.amount=input.amount();payment.method=input.paymentMethod().name();payment.receivedBy=principal.getName();payment.receivedAt=LocalDateTime.now();payment.requestKey=key;em.persist(payment);em.flush();PaymentAllocation allocation=new PaymentAllocation();allocation.payment=payment;allocation.saleOrder=order;allocation.amount=input.amount().min(due);em.persist(allocation);customer.creditBalance=customerCredit(customer).add(input.amount().subtract(allocation.amount));if(imageBytes!=null){PaymentImage stored=new PaymentImage();stored.id=payment.id;stored.contentType=imageType;stored.imageData=imageBytes;em.persist(stored);}BigDecimal remaining=due.subtract(input.amount()).max(BigDecimal.ZERO);order.paymentStatus=remaining.signum()==0?"RECEIVED":"PARTIAL";if(remaining.signum()==0&&due.signum()>0){order.receivedBy=payment.receivedBy;order.receivedAt=payment.receivedAt;order.paymentMethod=payment.method;}em.flush();return Map.of("message","Payment recorded successfully","receiptId",payment.id.toString(),"balance",remaining.toPlainString());
  }
  @GetMapping("/accounts") List<AccountSummary> accounts(){
    List<Customer> customers=em.createQuery("select c from Customer c join fetch c.town where c.archived is null or c.archived=false order by c.name",Customer.class).getResultList();
    return customers.stream().map(c->{BigDecimal balance=em.createQuery("from TeaOrder o where o.customer.id=:id and o.paymentStatus in ('PENDING','PARTIAL')",TeaOrder.class).setParameter("id",c.id).getResultList().stream().map(o->o.total.subtract(allocated(o.id))).reduce(BigDecimal.ZERO,BigDecimal::add);return new AccountSummary(c.id,c.name,c.shopName,c.town.name,c.phone,balance,customerCredit(c));}).toList();
  }
  @GetMapping("/payments") List<PaymentSummary> payments(){
    List<PaymentSummary> result=new java.util.ArrayList<>();
    java.util.Set<Long> imageIds=new java.util.HashSet<>(em.createQuery("select i.id from PaymentImage i",Long.class).getResultList());
    for(CustomerPayment p:em.createQuery("select p from CustomerPayment p join fetch p.customer c join fetch c.town order by p.receivedAt desc",CustomerPayment.class).getResultList()){List<Long> linked=p.requestKey==null?List.of():em.createQuery("select a.saleOrder.id from PaymentAllocation a where a.payment.id=:id",Long.class).setParameter("id",p.id).getResultList();result.add(new PaymentSummary(p.id,p.customer.id,p.customer.name,p.customer.town.id,p.customer.town.name,p.amount,p.method,p.receivedBy,p.receivedAt,null,imageIds.contains(p.id),linked.size()==1?linked.get(0):null));}
    for(TeaOrder o:em.createQuery("select o from TeaOrder o join fetch o.customer c join fetch c.town where o.paymentStatus='RECEIVED' and (o.creditApplied is null or o.creditApplied=0) and not exists (select a.id from PaymentAllocation a where a.saleOrder=o)",TeaOrder.class).getResultList())result.add(new PaymentSummary(null,o.customer.id,o.customer.name,o.customer.town.id,o.customer.town.name,o.total,o.paymentMethod,o.receivedBy,o.receivedAt,o.id,false,null));
    return result;
  }
  @PostMapping(value="/customers/{id}/payments",consumes="application/json") @ResponseStatus(HttpStatus.CREATED) @Transactional Map<String,String> customerPayment(@PathVariable Long id,@Valid @RequestBody PartialPayment input,Principal principal){
    Customer customer=em.find(Customer.class,id,LockModeType.PESSIMISTIC_WRITE);if(customer==null)throw new IllegalArgumentException("Customer was not found");
    List<TeaOrder> open=em.createQuery("from TeaOrder o where o.customer.id=:id and o.paymentStatus in ('PENDING','PARTIAL') order by o.createdAt,o.id",TeaOrder.class).setParameter("id",id).setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultList();
    BigDecimal balance=BigDecimal.ZERO;Map<Long,BigDecimal> outstanding=new java.util.LinkedHashMap<>();for(TeaOrder o:open){BigDecimal due=o.total.subtract(allocated(o.id));outstanding.put(o.id,due);balance=balance.add(due);}
    
    CustomerPayment payment=new CustomerPayment();payment.customer=customer;payment.amount=input.amount();payment.method=input.paymentMethod().name();payment.receivedBy=principal.getName();payment.receivedAt=LocalDateTime.now();em.persist(payment);
    BigDecimal remaining=input.amount();for(TeaOrder o:open){if(remaining.signum()==0)break;BigDecimal due=outstanding.get(o.id),applied=remaining.min(due);if(applied.signum()==0)continue;PaymentAllocation a=new PaymentAllocation();a.payment=payment;a.saleOrder=o;a.amount=applied;em.persist(a);remaining=remaining.subtract(applied);o.paymentStatus=applied.compareTo(due)==0?"RECEIVED":"PARTIAL";if(o.paymentStatus.equals("RECEIVED")){o.receivedAt=payment.receivedAt;o.receivedBy=payment.receivedBy;o.paymentMethod=payment.method;}}
    customer.creditBalance=customerCredit(customer).add(remaining);em.flush(); Map<String,String> result=new java.util.HashMap<>(); result.put("message","Payment received successfully"); result.put("balance",balance.subtract(input.amount()).max(BigDecimal.ZERO).toPlainString());result.put("credit",customer.creditBalance.toPlainString()); if(payment.id!=null) result.put("receiptId",payment.id.toString()); return result;
  }
  @PostMapping(value="/customers/{id}/payments",consumes="multipart/form-data") @ResponseStatus(HttpStatus.CREATED) @Transactional Map<String,String> customerPaymentWithImage(@PathVariable Long id,@Valid @RequestPart("payment") PartialPayment input,@RequestPart(value="image",required=false) org.springframework.web.multipart.MultipartFile image,Principal principal) throws java.io.IOException {
    byte[] bytes=null;String contentType=null;
    if(image!=null&&!image.isEmpty()){
      if(input.paymentMethod()!=PaymentMethod.UPI)throw new IllegalArgumentException("Transaction images can only be attached to UPI payments");
      if(image.getSize()>3L*1024*1024)throw new IllegalArgumentException("Transaction image must be 3 MB or smaller");
      bytes=image.getBytes();contentType=paymentImageType(bytes);
    }
    Map<String,String> result=customerPayment(id,input,principal);
    if(bytes!=null){PaymentImage saved=new PaymentImage();saved.id=Long.valueOf(result.get("receiptId"));saved.contentType=contentType;saved.imageData=bytes;em.persist(saved);}
    return result;
  }
  static String paymentImageType(byte[] bytes){
    if(bytes.length>=3&&(bytes[0]&255)==255&&(bytes[1]&255)==216&&(bytes[2]&255)==255)return "image/jpeg";
    if(bytes.length>=8&&(bytes[0]&255)==137&&bytes[1]==80&&bytes[2]==78&&bytes[3]==71&&bytes[4]==13&&bytes[5]==10&&bytes[6]==26&&bytes[7]==10)return "image/png";
    throw new IllegalArgumentException("Please upload a JPG or PNG transaction image");
  }
  @GetMapping("/payments/{id}/image") org.springframework.http.ResponseEntity<byte[]> paymentImage(@PathVariable Long id){
    PaymentImage image=em.find(PaymentImage.class,id);if(image==null)return org.springframework.http.ResponseEntity.notFound().build();
    return org.springframework.http.ResponseEntity.ok().contentType(org.springframework.http.MediaType.parseMediaType(image.contentType)).header("X-Content-Type-Options","nosniff").header("Cache-Control","no-store").body(image.imageData);
  }
  @PostMapping("/orders/{id}/receive") @Transactional java.util.Map<String,String> receive(@PathVariable Long id, @Valid @RequestBody ReceivePayment request, Principal principal){
    int changed=em.createQuery("update TeaOrder o set o.paymentStatus='RECEIVED', o.paymentMethod=:method, o.receivedBy=:user, o.receivedAt=:time where o.id=:id and o.receivedAt is null and (o.paymentStatus is null or o.paymentStatus = 'PENDING')")
      .setParameter("method",request.paymentMethod().name()).setParameter("user",principal.getName()).setParameter("time",LocalDateTime.now()).setParameter("id",id).executeUpdate();
    if(changed==0) throw new IllegalArgumentException("Order was not found or has already been marked received");
    return java.util.Map.of("message","Payment marked as received");
  }
  @ResponseStatus(HttpStatus.BAD_REQUEST) @ExceptionHandler({IllegalArgumentException.class}) java.util.Map<String,String> invalid(Exception e){return java.util.Map.of("message",e.getMessage());}
}
record CreateOrder(@NotNull Long customerId, String notes, @NotEmpty List<@Valid LineRequest> lines){}
record RenameRequest(@NotBlank @Size(max=200) String name){}
record ProductCategoryRequest(@Size(max=100) String category){}
record NewProductCategory(@NotBlank @Size(max=100) String name){}
record CreateProduct(@NotBlank @Size(max=200) String name,@NotBlank @Size(max=100) String packSize,@NotNull @DecimalMin("0.00") @jakarta.validation.constraints.Digits(integer=12,fraction=2) BigDecimal price,@Size(max=100) String category){CreateProduct(String name,String packSize,BigDecimal price){this(name,packSize,price,null);}}
record CreateCustomer(@NotBlank @Size(max=200) String name,@NotBlank @Size(max=50) String phone,@NotBlank @Size(max=250) String address,@NotBlank @Size(max=120) String town,@Size(max=50) String secondPhone,@Size(max=200) String shopName,@Size(max=200) String referenceName){}
record UpdateCustomer(@NotBlank @Size(max=200) String name,@NotBlank @Size(max=50) String phone,@Size(max=50) String secondPhone,@Size(max=200) String shopName,@Size(max=200) String referenceName,@NotBlank @Size(max=250) String address,@NotNull Long townId){}
record NewTown(@NotBlank @Size(max=120) String name){}
record CustomerResponse(Long id,String name,String phone,String secondPhone,String shopName,String referenceName,String address,Long townId,String townName){}
record LineRequest(@NotNull Long productId,@NotNull @DecimalMin("0.001") @jakarta.validation.constraints.Digits(integer=16,fraction=3) BigDecimal quantity,@DecimalMin(value="0.00",inclusive=true) BigDecimal unitPrice){}
enum PurchasePaymentStatus { PAID, UNPAID }
record PurchaseStatusRequest(@NotNull PurchasePaymentStatus paymentStatus){}
record PurchaseRequest(@NotNull Long productId,@NotNull @DecimalMin("0.001") @jakarta.validation.constraints.Digits(integer=16,fraction=3) BigDecimal quantity,@NotNull @DecimalMin("0.00") @jakarta.validation.constraints.Digits(integer=12,fraction=2) BigDecimal unitPrice,@NotBlank @Size(max=200) String supplier,@NotNull LocalDate transactionDate,@NotNull PurchasePaymentStatus paymentStatus){}
record SupplierSummary(Long id,String name,BigDecimal balance){}
record SupplierPaymentSummary(Long id,Long supplierId,String supplierName,BigDecimal amount,String paymentMethod,String paidBy,LocalDateTime paidAt){}
record StockMovementSummary(Long id,Long productId,String productName,String packSize,String movementType,BigDecimal quantity,BigDecimal unitPrice,String partyName,LocalDate transactionDate,String createdBy,Long orderId,String purchasePaymentStatus){}
record OrderResponse(Long id,BigDecimal total,String message){}
enum PaymentMethod { CASH, UPI }
record ReceivePayment(@NotNull PaymentMethod paymentMethod){}
record DispatchRequest(@NotNull Long linemanId){}
record LinemanView(Long id,String username){}
record PartialPayment(@NotNull @DecimalMin(value="0.01") @jakarta.validation.constraints.Digits(integer=12,fraction=2) BigDecimal amount,@NotNull PaymentMethod paymentMethod){}
record LinemanPaymentRequest(@NotNull @DecimalMin(value="0.01") @jakarta.validation.constraints.Digits(integer=12,fraction=2) BigDecimal amount,@NotNull PaymentMethod paymentMethod,@NotNull java.util.UUID requestId){}
record OrderPaymentBalance(Long orderId,BigDecimal total,BigDecimal balance,String paymentStatus){}
record AccountSummary(Long customerId,String customerName,String shopName,String townName,String phone,BigDecimal balance,BigDecimal credit){}
record PaymentSummary(Long id,Long customerId,String customerName,Long townId,String townName,BigDecimal amount,String paymentMethod,String receivedBy,LocalDateTime receivedAt,Long legacyOrderId,boolean hasImage,Long orderId){}
record OrderSummary(Long id,Long customerId,Long townId,String customerName,String townName,String phone,String notes,BigDecimal total,LocalDateTime createdAt,String createdBy,String paymentStatus,String paymentMethod,String receivedBy,LocalDateTime receivedAt,String fulfillmentStatus,LocalDateTime dispatchedAt,String dispatchedBy,List<OrderItemSummary> lines,String dispatchedLineman,BigDecimal creditApplied){}
record OrderItemSummary(Long productId,String productName,String packSize,BigDecimal quantity,BigDecimal unitPrice,BigDecimal lineTotal,BigDecimal availableStock,Long lineId){}
record DispatchItemSummary(Long productId,String productName,String packSize,BigDecimal quantity,BigDecimal availableStock,Long lineId){}
record DispatchProduct(Long id,String name,String packSize){}
record DispatchEditLine(Long lineId,@NotNull Long productId,@NotNull @DecimalMin("0.001") @jakarta.validation.constraints.Digits(integer=16,fraction=3) BigDecimal quantity){}
record DispatchEditRequest(@NotNull List<@NotNull Long> originalLineIds,@NotEmpty List<@NotNull @Valid DispatchEditLine> lines){}
record DispatchOrderSummary(Long id,Long customerId,Long townId,String customerName,String shopName,String townName,String phone,String address,String notes,LocalDateTime createdAt,String createdBy,String fulfillmentStatus,LocalDateTime dispatchedAt,String dispatchedBy,List<DispatchItemSummary> lines,String dispatchedLineman){}





