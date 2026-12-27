# API Guide

Base URL: `http://localhost:18080` with the supplied Docker Compose port mapping; for local non-container runs, use `http://localhost:8080`. All JSON request bodies use `Content-Type: application/json`.

## Routes

| Method | Path | Purpose |
|---|---|---|
| GET/POST | `/api/users` | List/register users |
| GET/PUT/DELETE | `/api/users/{id}` | Read/update/delete user |
| POST | `/api/users/bulk` | Bulk register |
| GET/POST | `/api/products` | List/create products |
| GET/PUT/DELETE | `/api/products/{id}` | Read/update/delete product |
| POST | `/api/products/bulk` | Bulk create products |
| POST | `/api/products/{id}/reservations` | Atomically reserve available stock |
| POST | `/api/products/reservations/{reservationId}/release` | Idempotently release a reservation |
| GET/POST | `/api/orders` | List/create legacy-compatible orders |
| POST | `/api/orders/checkout` | Validated checkout with server-side price, stock, and payment handling |
| POST | `/api/orders/bulk` | Bulk legacy order creation |
| GET | `/api/orders/{id}` | Read an order |
| GET | `/api/orders/user/{userId}` | List user's orders |
| GET | `/api/orders/product/{productId}` | List product orders |
| GET | `/api/orders/status/{status}` | Filter by status |
| PUT | `/api/orders/{id}/status` | Update allowed order status |
| PUT | `/api/orders/{id}/cancel` | Cancel a cancellable order |
| POST | `/api/orders/{id}/reconcile-payment` | Check known payment result without resubmitting |
| POST | `/api/orders/{id}/retry-stock-reservation` | Retry only the idempotent stock reservation from pending/unknown inventory state |
| POST | `/api/orders/{id}/retry-stock-compensation` | Retry safe, idempotent stock release |
| GET/POST | `/api/payments` | List/process payments |
| GET | `/api/payments/{id}` | Read a payment |
| GET | `/api/payments/order/{orderId}` | Read payments for an order |
| GET | `/api/payments/status/{status}` | Filter by payment status |
| GET | `/api/payments/method/{paymentMethod}` | Filter by payment method |
| GET | `/api/payments/transaction/{transactionId}` | Find by transaction |
| POST | `/api/payments/bulk` | Bulk payment processing |

## Checkout example

```json
{
  "userId": 1,
  "productId": 1,
  "quantity": 2,
  "paymentMethod": "UPI"
}
```

`paymentMethod` accepts `UPI`, `DEBIT_CARD`, `CREDIT_CARD`, or `NET_BANKING`. Client-supplied prices are not part of this checkout request. The product catalog's current price is multiplied by the positive quantity on the server.

## Error behavior

- 400: input validation or invalid status transition.
- 404: referenced user/product/order does not exist.
- 409: stock is insufficient or a conflicting idempotency/payment request exists.
- 503: a dependency is unavailable or its result is ambiguous. The response includes `orderId` when the order was already persisted.

An ambiguous payment response is not a payment failure. Keep the reservation in place and query the order/payment status before any manual action.
