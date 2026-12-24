package com.lakshmisridevi.teaorder;

import jakarta.persistence.*;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.security.Principal;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/expenses")
class ExpenseController {
  @PersistenceContext EntityManager em;
  @GetMapping List<ExpenseView> list(@RequestParam LocalDate from,@RequestParam LocalDate to){
    validateDates(from,to);
    return em.createQuery("from Expense e where e.paidDate>=:from and e.paidDate<=:to order by e.paidDate desc,e.id desc",Expense.class).setParameter("from",from).setParameter("to",to).setMaxResults(1000).getResultList().stream().map(ExpenseController::view).toList();
  }
  @PostMapping @ResponseStatus(HttpStatus.CREATED) @Transactional ExpenseView create(@Valid @RequestBody ExpenseRequest input,Principal principal){
    if(input.paidDate().isAfter(LocalDate.now(ZoneId.of("Asia/Kolkata"))))throw new IllegalArgumentException("Payment date cannot be in the future.");
    String key=input.requestId().toString(),category=clean(input.category()),description=clean(input.description());
    if(category.isEmpty()||description.isEmpty())throw new IllegalArgumentException("Category and description are required.");
    em.createNativeQuery("select 1 from pg_advisory_xact_lock(hashtextextended(:key,0))").setParameter("key",key).getSingleResult();
    List<Expense> existing=em.createQuery("from Expense e where e.requestKey=:key",Expense.class).setParameter("key",key).getResultList();
    if(!existing.isEmpty()){Expense e=existing.get(0);if(!e.recordedBy.equals(principal.getName())||!e.category.equals(category)||!e.description.equals(description)||e.amount.compareTo(input.amount())!=0||!e.paidDate.equals(input.paidDate())||!e.paymentMethod.equals(input.paymentMethod().name()))throw new IllegalArgumentException("This request was already used for a different expense.");return view(e);}
    Expense e=new Expense();e.requestKey=key;e.category=category;e.description=description;e.amount=input.amount();e.paidDate=input.paidDate();e.paymentMethod=input.paymentMethod().name();e.recordedBy=principal.getName();e.recordedAt=LocalDateTime.now(ZoneId.of("Asia/Kolkata"));em.persist(e);em.flush();return view(e);
  }
  static void validateDates(LocalDate from,LocalDate to){if(from==null||to==null||from.isAfter(to)||from.plusYears(5).isBefore(to))throw new IllegalArgumentException("Choose a valid date range of up to five years.");}
  private static String clean(String s){return s.trim().replaceAll("\\s+"," ");}
  private static ExpenseView view(Expense e){return new ExpenseView(e.id,e.category,e.description,e.amount,e.paidDate,e.paymentMethod,e.recordedBy,e.recordedAt);}
  @ExceptionHandler(IllegalArgumentException.class) @ResponseStatus(HttpStatus.BAD_REQUEST) Map<String,String> invalid(IllegalArgumentException e){return Map.of("message",e.getMessage());}
}
record ExpenseRequest(@NotNull UUID requestId,@NotBlank @Size(max=100) String category,@NotBlank @Size(max=250) String description,@NotNull @DecimalMin("0.01") @Digits(integer=12,fraction=2) BigDecimal amount,@NotNull LocalDate paidDate,@NotNull ExpenseMethod paymentMethod){}
enum ExpenseMethod { CASH, UPI, BANK_TRANSFER, CARD, OTHER }
record ExpenseView(Long id,String category,String description,BigDecimal amount,LocalDate paidDate,String paymentMethod,String recordedBy,LocalDateTime recordedAt){}
