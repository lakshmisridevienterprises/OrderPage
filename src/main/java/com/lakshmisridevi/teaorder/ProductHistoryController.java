package com.lakshmisridevi.teaorder;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
class ProductHistoryController {
  @PersistenceContext EntityManager em;
  @GetMapping("/api/products/{id}/history") @Transactional(readOnly=true)
  ProductHistory history(@PathVariable Long id){
    Product product=em.find(Product.class,id);
    if(product==null||Boolean.TRUE.equals(product.archived))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Product not found");
    List<ProductMovement> movements=em.createQuery("select m from StockMovement m left join fetch m.saleOrder left join fetch m.purchaseBill where m.product.id=:id order by m.transactionDate desc,m.createdAt desc,m.id desc",StockMovement.class)
      .setParameter("id",id).getResultList().stream().map(m->new ProductMovement(m.id,m.movementType,m.transactionDate,m.createdAt,m.quantity,m.unitPrice,m.partyName,m.createdBy,m.saleOrder==null?null:m.saleOrder.id,m.purchaseBill==null?null:m.purchaseBill.id)).toList();
    return new ProductHistory(product.id,product.name,product.category,product.packSize,product.getStockQuantity(),movements);
  }
}
record ProductHistory(Long id,String name,String category,String unit,BigDecimal stock,List<ProductMovement> movements){}
record ProductMovement(Long id,String type,LocalDate date,LocalDateTime recordedAt,BigDecimal quantity,BigDecimal unitPrice,String party,String recordedBy,Long orderId,Long purchaseBillId){}
