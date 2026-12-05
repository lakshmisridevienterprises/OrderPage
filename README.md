# Leafline Tea Order Desk

A polished telecaller order-entry application for tea products. The screen follows the supplied flow: select **Town**, choose **Customer**, add **Products** with quantities, review the automatically calculated total, and create the order.

## Run locally

Requirements: Java 21 and Maven 3.9+.

```bash
mvn spring-boot:run
```

Open http://localhost:8080. The H2 database console is at http://localhost:8080/h2-console (JDBC URL: `jdbc:h2:file:./data/teaorders`, user `sa`, blank password).

Sample towns, customers, and tea products are loaded automatically on first start.
