package com.lakshmisridevi.teaorder;

import java.util.Set;

/** Maps application routes to the modules required to access them. */
final class TeamAccessPolicy {
  private TeamAccessPolicy() {}
  static Set<String> requiredModules(String method, String path) {
    boolean read = "GET".equals(method) || "HEAD".equals(method);
    if (path.equals("/sales.html")) return Set.of("SALES");
    if (path.equals("/dispatch.html")) return Set.of("DISPATCH");
    if (path.equals("/voucher.html")) return Set.of("SALES", "DEBTORS");
    if (path.equals("/purchase.html")) return Set.of("PURCHASE");
    if (path.equals("/coming-soon.html")) return Set.of("ATTENDANCE");
    if (path.equals("/stock.html")) return Set.of("STOCK");
    if (path.equals("/product-history.html")) return Set.of("STOCK", "CREDITORS");
    if (path.equals("/products.html")) return Set.of("PRODUCTS");
    if (path.equals("/debtors.html") || path.equals("/customer-account.html")) return Set.of("DEBTORS");
    if (path.equals("/cash.html")) return Set.of("CASH");
    if (path.equals("/receipt.html")) return Set.of("CASH", "DEBTORS", "LINEMEN");
    if (path.equals("/creditors.html")) return Set.of("CREDITORS");
    if (path.equals("/dashboard.html") || path.equals("/api/profit-loss")) return Set.of("DASHBOARD");
    if (path.equals("/expenses.html") || path.equals("/api/expenses")) return Set.of("EXPENSES");
    if (path.equals("/sales-chat.html") || path.equals("/api/sales-chat")) return Set.of("SALES", "DASHBOARD");
    if (path.equals("/team.html") || path.startsWith("/api/team")) return Set.of("ADMIN");
    if (path.equals("/api/suppliers") && read) return Set.of("CREDITORS", "DASHBOARD");
    if (path.startsWith("/api/suppliers") || path.startsWith("/api/supplier-payments")) return Set.of("CREDITORS");
    if (path.matches("/api/stock/purchases/bills/[^/]+/image") && read) return Set.of("PURCHASE", "STOCK", "CREDITORS");
    if (path.matches("/api/stock/purchases/[^/]+/confirm-status")) return Set.of("CREDITORS");
    if (path.startsWith("/api/stock/purchases")) return Set.of("PURCHASE");
    if (path.startsWith("/api/stock/")) return Set.of("STOCK", "CREDITORS");
    if (path.matches("/api/products/[^/]+/history") && read) return Set.of("STOCK", "CREDITORS");
    if ("POST".equals(method) && (path.equals("/api/products") || path.equals("/api/product-categories"))) return Set.of("PRODUCTS", "PURCHASE");
    if ("PATCH".equals(method) && path.matches("/api/products/[^/]+")) return Set.of("PRODUCTS", "PURCHASE");
    if (path.startsWith("/api/products") || path.startsWith("/api/product-categories")) return read ? Set.of("PRODUCTS", "SALES", "PURCHASE", "STOCK") : Set.of("PRODUCTS");
    if (path.startsWith("/api/accounts")) return Set.of("DEBTORS", "DASHBOARD");
    if (path.startsWith("/api/payments")) return Set.of("CASH", "DEBTORS");
    if (path.matches("/api/customers/[^/]+/payments")) return Set.of("DEBTORS");
    if (path.startsWith("/api/customers") || path.startsWith("/api/towns")) return Set.of("SALES", "DEBTORS");
    if (path.equals("/api/dispatch/orders") && read) return Set.of("DISPATCH");
    if (path.equals("/api/dispatch/linemen") && read) return Set.of("SALES", "DISPATCH");
    if (path.matches("/api/linemen/orders/[^/]+/(balance|payment)")) return Set.of("LINEMEN");
    if (path.matches("/api/linemen/receipts/[^/]+") && read) return Set.of("LINEMEN");
    if (path.equals("/api/dispatch/products") && read) return Set.of("DISPATCH");
    if (path.matches("/api/dispatch/orders/[^/]+/items") && "PUT".equals(method)) return Set.of("DISPATCH");
    if (path.matches("/api/orders/[^/]+/dispatch") && "POST".equals(method)) return Set.of("SALES", "DISPATCH");
    if (path.startsWith("/api/orders")) return read ? Set.of("SALES", "DEBTORS", "DASHBOARD") : Set.of("SALES");
    return Set.of();
  }
}



