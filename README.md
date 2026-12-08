# Leafline Tea Order Desk

A polished telecaller order-entry application for tea products. The screen follows the supplied flow: select **Town**, choose **Customer**, add **Products** with quantities, review the automatically calculated total, and create the order.

## Run locally

Requirements: Java 21 and Maven 3.9+.

```bash
mvn spring-boot:run
```

Set `DATABASE_URL` to your PostgreSQL JDBC URL (for example `jdbc:postgresql://HOST:PORT/DATABASE?sslmode=require`) and set `DATABASE_USERNAME` and `DATABASE_PASSWORD` in your environment or Codespace secrets. Never commit credentials. Open http://localhost:8080. Hibernate creates or updates the application tables at startup.

Sample towns, customers, and tea products are loaded automatically on first start.

## Salesperson accounts

Sign in at `/login` or create a username and password at `/signup`. The `sales_users` table is created on startup, and passwords are stored as BCrypt hashes. Signup is open to anyone who can access the application; everyone who signs up can access all sales data. There is no password reset.

For temporary testing only, set `APP_DEMO_USER_ENABLED=true` when starting the app. This creates username `salesdemo` with password `TeaDemo@2026` if the username does not already exist. Turning the flag off stops automatic creation but does not remove an existing demo account; delete the account from `sales_users` after testing. Do not enable a public test account for normal business use.

