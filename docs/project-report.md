# Project Report — Online Shopping Microservices

## Abstract

This project implements the backend of an online shopping platform as six independently deployable Spring Boot microservices. Product, user, order, and payment data are owned by separate applications and MySQL schemas. Eureka provides service registration, Spring Cloud Gateway provides a single public entry point, OpenFeign supports synchronous checkout coordination, and RabbitMQ distributes durable status events.

## Objectives

- Demonstrate a microservice architecture while preserving the original CRUD APIs.
- Validate users/products and calculate totals from the product catalog during checkout.
- Prevent negative inventory under concurrent reservations.
- Keep order/payment state consistent when downstream calls fail or time out.
- Support event publication and duplicate-safe event consumption.
- Run locally or as a Docker Compose deployment with configuration supplied externally.

## Technology

Java 21; Spring Boot 3.5.16; Spring Cloud 2025.0.3; Maven; Spring Web; Spring Data JPA; MySQL; Eureka; Spring Cloud Gateway; OpenFeign; Resilience4j circuit breakers; RabbitMQ; Docker Compose; Postman.

## Service responsibilities

- **Discovery Server:** Eureka registry on port 8761.
- **API Gateway:** routes product, user, order, and payment APIs on port 8080.
- **Product Service:** product CRUD and transactionally guarded stock reservation/release.
- **User Service:** user CRUD and BCrypt password hashing.
- **Order Service:** order CRUD, checkout orchestration, state transitions, and payment reconciliation.
- **Payment Service:** simulated payment outcomes, per-order idempotency, and payment CRUD.

## Checkout consistency

The checkout workflow validates the user and product, persists the order with its catalog price, reserves stock with a stable order-derived reservation ID, then requests payment. A definitive successful payment confirms the order. A definitive failure marks it failed and releases stock. A timeout does not imply failure: the order remains in an explicit unknown state and the reservation is kept until the remote outcome is reconciled. The payment reconciliation endpoint reads payment history and does not resubmit a payment.

## Limitations

Payments are simulated; no real processor, refund workflow, authentication/authorization layer, or customer-facing frontend is included. Legacy direct order creation is retained for compatibility and does not provide the checkout guarantees; new order flows should use `/api/orders/checkout`. Database schema evolution currently uses Hibernate `ddl-auto=update`; production deployments should move to a reviewed migration tool and apply migrations only after inspecting existing data.
