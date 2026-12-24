package com.lakshmisridevi.teaorder;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
class Expense {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
  @Column(nullable=false,unique=true,length=36) String requestKey;
  @Column(nullable=false,length=100) String category;
  @Column(nullable=false,length=250) String description;
  @Column(nullable=false,precision=14,scale=2) BigDecimal amount;
  @Column(nullable=false) LocalDate paidDate;
  @Column(nullable=false,length=20) String paymentMethod;
  @Column(nullable=false,length=50) String recordedBy;
  @Column(nullable=false) LocalDateTime recordedAt;
}
