package com.lakshmisridevi.teaorder;

import java.time.LocalDate;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/profit-loss")
class ProfitLossController {
  private final ProfitLossService service;
  ProfitLossController(ProfitLossService service){this.service=service;}
  @GetMapping ProfitLossView report(@RequestParam LocalDate from,@RequestParam LocalDate to){return service.report(from,to);}
  @ExceptionHandler(IllegalArgumentException.class) @ResponseStatus(HttpStatus.BAD_REQUEST) Map<String,String> invalid(IllegalArgumentException e){return Map.of("message",e.getMessage());}
}
