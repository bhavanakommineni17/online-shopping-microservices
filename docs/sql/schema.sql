CREATE DATABASE IF NOT EXISTS userdb;
CREATE DATABASE IF NOT EXISTS productdb;
CREATE DATABASE IF NOT EXISTS orderdb;
CREATE DATABASE IF NOT EXISTS paymentdb;

-- Hibernate creates service-owned tables from JPA entities.
-- These table definitions document the primary domain and coordination tables.
USE productdb;
CREATE TABLE IF NOT EXISTS stock_reservations (
  reservation_id VARCHAR(80) NOT NULL PRIMARY KEY,
  product_id BIGINT NOT NULL,
  quantity INT NOT NULL,
  status VARCHAR(32) NOT NULL
);

USE orderdb;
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
