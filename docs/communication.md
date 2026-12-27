# Inter-service and Messaging Flows

## Checkout (synchronous request/reply)

```mermaid
sequenceDiagram
    participant C as Client
    participant O as Order Service
    participant U as User Service
    participant P as Product Service
    participant Pay as Payment Service
    C->>O: POST /api/orders/checkout (userId, productId, quantity, method)
    O->>U: Feign GET user
    U-->>O: User or 404
    O->>P: Feign GET product
    P-->>O: Product price and available stock
    O->>O: Persist STOCK_RESERVATION_PENDING + outbox event
    O->>P: Reserve with reservationId=order-{id}
    P->>P: Lock product, conditional decrement, persist reservation
    P-->>O: RESERVED or conflict
    O->>O: Persist PAYMENT_PENDING
    O->>Pay: Feign POST payment using server total
    Pay->>Pay: Lock order key and persist one simulated payment
    Pay-->>O: SUCCESS or FAILED
    alt SUCCESS
        O->>O: Persist CONFIRMED
    else FAILED
        O->>O: Persist COMPENSATION_PENDING
        O->>P: Release reservation (idempotent)
        O->>O: Persist PAYMENT_FAILED after confirmed release
    else Timeout or ambiguous response
        O->>O: Persist PAYMENT_UNKNOWN; do not retry payment/release stock
    end
```

## Event flow

Order and payment services write status payloads and routing keys into their own transactional outbox with the corresponding database state. A scheduled publisher sends unsent entries to the durable `ecommerce.events` topic exchange. If RabbitMQ is unavailable, the outbox entry remains pending. If publish succeeds but marking the row fails, duplicate delivery is possible and expected.

| Event | Routing key | Queue | Consumer behavior |
|---|---|---|---|
| Order status | `order.status` | `payment.order-status` | Payment Service records the event once for audit |
| Payment status | `payment.status` | `order.payment-status` | Order Service reconciles pending/unknown order state; failed payments release the reservation idempotently |

Each consumer acquires a row in its processed-event inbox by event ID. The row lock serializes duplicate deliveries; successful processing records its timestamp in the same transaction. Payment and stock HTTP calls have no automatic retry. Event delivery may be repeated by RabbitMQ; the consumer's persisted idempotency check protects side effects.

## Failure handling

- Feign connect/read timeouts are bounded and automatic retries are not configured.
- A timeout or interrupted process during stock reservation leaves `STOCK_RESERVATION_UNKNOWN` or `STOCK_RESERVATION_PENDING`; its stable reservation ID makes a controlled reservation retry safe.
- A timeout on payment leaves `PAYMENT_UNKNOWN` and keeps reserved stock. `reconcile-payment` only queries payment history; it never creates another payment.
- A definitive payment failure first records `COMPENSATION_PENDING`, then releases stock. If the process crashes or release cannot be confirmed, release may safely be retried by reservation ID.
- Circuit breakers reject calls quickly while a dependency is unhealthy. API responses include a meaningful status and, when available, the persisted order ID.
