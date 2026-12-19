package com.lakshmisridevi.teaorder;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DispatchSummaryTest {
  @Test void dispatchResponseDoesNotIncludeFinancialFields() throws Exception {
    var line=new DispatchItemSummary(1L,"Tea","Bag",BigDecimal.ONE,BigDecimal.TEN,7L);
    var order=new DispatchOrderSummary(1L,2L,3L,"Customer","Shop","Town","123","Market street","Deliver tomorrow",null,"sales", "OPEN",null,null,List.of(line),null);
    var json=new ObjectMapper().findAndRegisterModules().readTree(new ObjectMapper().findAndRegisterModules().writeValueAsString(order));
    assertFalse(json.has("total"));assertFalse(json.has("paymentMethod"));assertFalse(json.get("lines").get(0).has("unitPrice"));assertEquals("Tea",json.get("lines").get(0).get("productName").asText());
  }
}


