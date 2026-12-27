# Viva Questions and Answers

1. **Why microservices?** Separate deployable services own distinct business domains and schemas, allowing independent scaling and clear data ownership.
2. **What does Eureka do?** It provides a registry so clients can resolve service instances by logical name instead of hard-coded host/port pairs.
3. **What is the Gateway's role?** It exposes one public address and routes requests to registered services.
4. **How is the checkout price protected?** The order service fetches the catalog product and calculates the amount itself; the checkout DTO has no client price.
5. **How do you prevent overselling?** Product Service uses a row lock plus a conditional `quantity >= requested` update in the same transaction as the reservation record.
6. **Why have a reservation ID?** It makes reserve and release idempotent across retries and lets a caller distinguish one order's reservation.
7. **What if payment times out?** A timeout is ambiguous, not a failure. The order stays `PAYMENT_UNKNOWN`, stock remains reserved, and reconciliation reads payment history without resubmitting.
8. **How is duplicate payment handled concurrently?** A per-order database lock row serializes attempts; matching requests return the existing payment.
9. **Why are circuit breakers used?** They stop repeated calls to a failing dependency and provide fast, meaningful failures rather than consuming threads on long timeouts.
10. **Why not automatically retry Feign calls?** Payment and inventory operations can have committed remotely despite a lost response. Uncontrolled retries or compensation could charge twice or release held stock.
11. **What does the outbox solve?** It atomically stores a status event with the local business update so a broker outage does not lose the event.
12. **Why can RabbitMQ deliver duplicates?** Publish acknowledgement and local outbox marking cannot form one transaction. Consumers therefore lock and persist event IDs before applying effects.
13. **What is a compensating action?** A safe follow-up operation such as releasing a reservation after definitive payment failure; it is idempotent and can be retried.
14. **Why separate schemas?** Each service owns and changes its data independently; other services access it through APIs/events rather than cross-database tables.
15. **What remains a limitation?** Payment is simulated; authentication, refunds, managed schema migrations, production secrets management, and a fresh-host deployment/CI run require additional work. The local Compose stack and live outage recovery have been tested.
