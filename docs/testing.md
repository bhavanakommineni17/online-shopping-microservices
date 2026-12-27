# Testing and Verification

## Automated tests

Run in each service directory:

```powershell
.\mvnw.cmd test
.\mvnw.cmd verify
```

The source tests include application context checks, checkout pricing, invalid references, payment failure and stock compensation, ambiguous payment handling, an idempotent payment test, and a JPA test for conditional stock decrement. H2 is test-only. It does not touch MySQL or existing records.

## Live integration checklist

Use fresh test user/product records. Do not delete existing records. Record the created IDs and restore any inventory explicitly if a scenario leaves a reservation:

1. Verify existing user/product/order/payment CRUD APIs directly and through Gateway.
2. Register a new user and create a product with a known price and a small stock count.
3. Place a successful checkout and verify authoritative unit price, calculated total, `CONFIRMED`, one successful payment, stock decrement, and outbox/event rows.
4. Try unknown user and unknown product IDs; expect 404 and no stock/payment mutation.
5. Request more than available stock; expect 409, `STOCK_UNAVAILABLE`, no payment, and nonnegative product stock.
6. Use a total above the payment simulator threshold; expect `PAYMENT_FAILED`, one payment, and stock restoration.
7. Submit the same payment request/order ID twice; verify one payment record and the same result.
8. Send simultaneous reservations whose combined quantity exceeds stock; confirm at most available stock is reserved and never negative.
9. Temporarily make a dependency unavailable only in an isolated test environment; verify 503/open circuit and explicit unknown state. Do not stop services used by other users.
10. Restart the broker during a test and verify outbox events are published when it returns and duplicate deliveries do not repeat effects.
11. Verify service registration, gateway routing, Compose health, and persisted database rows.

## Postman

Import `postman/Online-Shopping.postman_collection.json` and `postman/Online-Shopping.postman_environment.json`. Set `testPassword` to a disposable local-only value and set IDs to fresh records created in your run. Keep the password variable secret and do not export a populated environment.

## Screenshot checklist

- [ ] Eureka page showing all five registered clients, plus Discovery Server health
- [ ] Gateway success responses for each service route
- [ ] User and product CRUD
- [ ] Successful checkout including returned authoritative price
- [ ] Failed checkout and restored inventory
- [ ] Insufficient stock / invalid reference error responses
- [ ] Payment duplicate prevention
- [ ] MySQL verification of order, reservation, payment, outbox, inbox
- [ ] Compose `ps` showing healthy services and broker

Only capture screenshots from actual runs. Existing service screenshots remain in their current `ScreenShots` folders.
