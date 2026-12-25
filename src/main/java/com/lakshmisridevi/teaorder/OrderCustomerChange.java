package com.lakshmisridevi.teaorder;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
class OrderCustomerChange {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
  @ManyToOne(optional=false) TeaOrder saleOrder;
  @ManyToOne(optional=false) Customer previousCustomer;
  @ManyToOne(optional=false) Customer newCustomer;
  @Column(nullable=false,length=50) String changedBy;
  @Column(nullable=false) LocalDateTime changedAt;
}
