package com.lakshmisridevi.teaorder;

import jakarta.persistence.*;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.util.List;

@Component
class OrderRepository {
  @PersistenceContext private EntityManager em;
  @Transactional public void seedIfEmpty() {
    if (((Number) em.createQuery("select count(t) from Town t").getSingleResult()).longValue() > 0) return;
    Town chennai = new Town("Chennai"), madurai = new Town("Madurai"), coimbatore = new Town("Coimbatore");
    em.persist(chennai); em.persist(madurai); em.persist(coimbatore);
    em.persist(new Customer("Anitha Stores", "98765 43210", "12, Market Road", chennai));
    em.persist(new Customer("Sri Lakshmi Mart", "98412 34567", "48, Anna Nagar", chennai));
    em.persist(new Customer("Meenakshi Traders", "98940 56789", "3, South Masi Street", madurai));
    em.persist(new Customer("Kovai Tea Point", "97890 12345", "82, Gandhipuram", coimbatore));
    em.persist(new Product("Premium Dust Tea", "500 g", new BigDecimal("180.00")));
    em.persist(new Product("Classic Leaf Tea", "1 kg", new BigDecimal("320.00")));
    em.persist(new Product("Masala Chai", "250 g", new BigDecimal("115.00")));
    em.persist(new Product("Cardamom Tea", "250 g", new BigDecimal("145.00")));
  }
}

@Entity class Town { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; String name; Town(){} Town(String name){this.name=name;} public Long getId(){return id;} public String getName(){return name;} }
@Entity class Customer { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; String name; String phone; String secondPhone; String shopName; String referenceName; String address; @Column(precision=19,scale=2) BigDecimal creditBalance; Boolean archived; @ManyToOne Town town; Customer(){} Customer(String n,String p,String a,Town t){name=n;phone=p;address=a;town=t;} public Long getId(){return id;} public String getName(){return name;} public String getPhone(){return phone;} public String getSecondPhone(){return secondPhone;} public String getShopName(){return shopName;} public String getReferenceName(){return referenceName;} public String getAddress(){return address;} }
@Entity class Product { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; String name; String category; String packSize; BigDecimal price; @Column(precision=19,scale=3) BigDecimal stockQuantity; Boolean archived; @Transient boolean hasImage; Product(){} Product(String n,String s,BigDecimal p){name=n;packSize=s;price=p;} public Long getId(){return id;} public String getName(){return name;} public String getCategory(){return category;} public String getPackSize(){return packSize;} public BigDecimal getPrice(){return price;} public BigDecimal getStockQuantity(){return stockQuantity==null?BigDecimal.ZERO:stockQuantity;} public boolean isHasImage(){return hasImage;} }
@Entity class ProductImage { @Id Long id; @Column(nullable=false,length=30) String contentType; @Column(nullable=false,columnDefinition="bytea") byte[] imageData; }
@Entity class ProductCategory { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; @Column(nullable=false,unique=true,length=100) String normalizedName; @Column(nullable=false,length=100) String name; }
@Entity(name="TeaOrder") class TeaOrder { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; @Column(unique=true,length=36) String requestKey; @Column(length=64) String requestFingerprint; @ManyToOne Customer customer; String notes; BigDecimal total; java.time.LocalDateTime createdAt=java.time.LocalDateTime.now(); String createdBy; String fulfillmentStatus; java.time.LocalDateTime dispatchedAt; String dispatchedBy; String dispatchedLineman; @Column(precision=19,scale=2) BigDecimal creditApplied; String paymentStatus; String paymentMethod; String receivedBy; java.time.LocalDateTime receivedAt; TeaOrder(){} }
@Entity class OrderLine { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; @ManyToOne TeaOrder order; @ManyToOne Product product; @Column(precision=19,scale=3) BigDecimal quantity; BigDecimal unitPrice; BigDecimal lineTotal; OrderLine(){} }
@Entity class StockMovement { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; @ManyToOne(optional=false) Product product; String movementType; @Column(precision=19,scale=3) BigDecimal quantity; @Column(precision=14,scale=2) BigDecimal unitPrice; String partyName; java.time.LocalDate transactionDate; java.time.LocalDateTime createdAt; String createdBy; @ManyToOne TeaOrder saleOrder; @ManyToOne Supplier supplier; @ManyToOne PurchaseBill purchaseBill; String purchasePaymentStatus; @Column(precision=19,scale=2) BigDecimal purchaseAmount; }
@Entity class Supplier { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; @Column(nullable=false,unique=true,length=200) String normalizedName; @Column(nullable=false,length=200) String name; }
@Entity class SupplierPayment { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; @ManyToOne(optional=false) Supplier supplier; @Column(nullable=false,precision=19,scale=2) BigDecimal amount; String method; String paidBy; java.time.LocalDateTime paidAt; }
@Entity class CustomerPayment { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; @ManyToOne(optional=false) Customer customer; @Column(precision=14,scale=2,nullable=false) BigDecimal amount; String method; String receivedBy; java.time.LocalDateTime receivedAt; @Column(unique=true,length=36) String requestKey; }
@Entity class PaymentImage { @Id Long id; @Column(nullable=false,length=30) String contentType; @Column(nullable=false,columnDefinition="bytea") byte[] imageData; }
@Entity class PaymentAllocation { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; @ManyToOne(optional=false) CustomerPayment payment; @ManyToOne(optional=false) TeaOrder saleOrder; @Column(precision=14,scale=2,nullable=false) BigDecimal amount; }



@Entity class PurchaseBill { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; @Column(unique=true,length=36,nullable=false) String requestKey; @ManyToOne(optional=false) Supplier supplier; java.time.LocalDate transactionDate; java.time.LocalDateTime createdAt; String createdBy; String paymentStatus; }
@Entity class PurchaseBillImage { @Id Long id; @Column(nullable=false,length=30) String contentType; @Column(nullable=false,columnDefinition="bytea") byte[] imageData; }
