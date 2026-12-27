# Database Schema

The project has four logical schemas: `userdb`, `productdb`, `orderdb`, and `paymentdb`. The application uses Hibernate `ddl-auto=update` to create/update entity tables. The SQL below is a reference for clean local environments; review it against the deployed schema before applying it to an existing database. It creates no sample records and drops nothing.

```sql
CREATE DATABASE IF NOT EXISTS userdb;
CREATE DATABASE IF NOT EXISTS productdb;
CREATE DATABASE IF NOT EXISTS orderdb;
CREATE DATABASE IF NOT EXISTS paymentdb;

USE userdb;
CREATE TABLE IF NOT EXISTS users (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(255) NOT NULL,
  email VARCHAR(255) NOT NULL UNIQUE,
  password VARCHAR(255) NOT NULL,
  phone VARCHAR(255) NOT NULL,
  address VARCHAR(255)
);

USE productdb;
CREATE TABLE IF NOT EXISTS products (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(255) NOT NULL,
  description VARCHAR(255),
  price DOUBLE NOT NULL,
  quantity INT NOT NULL
);
CREATE TABLE IF NOT EXISTS stock_reservations (
  reservation_id VARCHAR(80) NOT NULL PRIMARY KEY,
  product_id BIGINT NOT NULL,
  quantity INT NOT NULL,
  status VARCHAR(32) NOT NULL
);

USE orderdb;
CREATE TABLE IF NOT EXISTS orders (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  quantity INT NOT NULL,
  payment_method VARCHAR(30),
  unit_price DECIMAL(12,2) NOT NULL,
  total_amount DECIMAL(22,2) NOT NULL,
  status VARCHAR(40) NOT NULL,
  order_date DATETIME NOT NULL
);
CREATE TABLE IF NOT EXISTS order_event_outbox (
  event_id VARCHAR(36) NOT NULL PRIMARY KEY,
  routing_key VARCHAR(80) NOT NULL,
  payload LONGTEXT NOT NULL,
  created_at TIMESTAMP(6) NOT NULL,
  published_at TIMESTAMP(6)
);
CREATE TABLE IF NOT EXISTS order_processed_events (
  event_id VARCHAR(36) NOT NULL PRIMARY KEY,
  processed_at TIMESTAMP(6)
);

USE paymentdb;
CREATE TABLE IF NOT EXISTS payments (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  order_id BIGINT NOT NULL,
  amount DECIMAL(22,2) NOT NULL,
  payment_method VARCHAR(32) NOT NULL,
  status VARCHAR(32) NOT NULL,
  transaction_id VARCHAR(255) NOT NULL UNIQUE,
  payment_date DATETIME NOT NULL
);
CREATE TABLE IF NOT EXISTS payment_idempotency_locks (
  order_id BIGINT NOT NULL PRIMARY KEY
);
CREATE TABLE IF NOT EXISTS payment_event_outbox (
  event_id VARCHAR(36) NOT NULL PRIMARY KEY,
  routing_key VARCHAR(80) NOT NULL,
  payload LONGTEXT NOT NULL,
  created_at TIMESTAMP(6) NOT NULL,
  published_at TIMESTAMP(6)
);
CREATE TABLE IF NOT EXISTS payment_processed_events (
  event_id VARCHAR(36) NOT NULL PRIMARY KEY,
  processed_at TIMESTAMP(6)
);
```

> Hibernate's generated SQL types can vary by version/dialect. Use the actual database metadata as authoritative; this script is for schema review/reference, not an instruction to overwrite an existing schema.

## Ownership and relationships

`orders.user_id` and `orders.product_id`, and `payments.order_id`, are service references rather than cross-database foreign keys. A stock reservation has a unique reservation key and tracks whether its quantity is still reserved or already released. Payment lock rows serialize repeat/concurrent attempts for one order. Outbox and processed-event tables support reliable publication and duplicate delivery protection.

Compose initialization SQL is at `docker/mysql/init.sql` and only creates the four schemas.
