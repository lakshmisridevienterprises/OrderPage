package com.lakshmisridevi.teaorder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReceiptPrintTest {
  private String asset(String name) throws IOException {
    try (var stream=getClass().getResourceAsStream("/static/"+name)) {
      assertNotNull(stream,"Missing asset: "+name);
      return new String(stream.readAllBytes(),StandardCharsets.UTF_8);
    }
  }
  @Test void receiptPrintOmitsQrButKeepsPaymentDetails() throws Exception {
    String script=asset("print-doc.js"),styles=asset("print-doc.css");
    assertFalse(script.contains("upi-qr"),"Receipt and voucher rendering must not add the payment QR");
    assertTrue(script.contains("'Payment mode'"));assertTrue(script.contains("'Entered by'"));assertTrue(script.contains("'Date & time'"));
    assertTrue(styles.contains(".receipt .qr{display:none!important}"));
  }
  @Test void upiPaymentSelectionStillShowsQr() throws Exception {
    assertTrue(asset("customer-account.html").contains("src=\"/upi-qr.jpg\""));
    assertTrue(asset("linemen-payment.js").contains("src=\"/upi-qr.jpg\""));
  }
}
