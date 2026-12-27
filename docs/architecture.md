# Architecture

```mermaid
flowchart LR
    Client[Postman / API client] --> Gateway[API Gateway :8080]
    Gateway --> Eureka[Eureka Discovery :8761]
    Gateway --> User[User Service :8082]
    Gateway --> Product[Product Service :8081]
    Gateway --> Order[Order Service :8083]
    Gateway --> Payment[Payment Service :8084]
    User --> UDB[(userdb)]
    Product --> PDB[(productdb)]
    Order --> ODB[(orderdb)]
    Payment --> PayDB[(paymentdb)]
    Order -- Feign: validate user/product, reserve stock, payment --> User
    Order -- Feign --> Product
    Order -- Feign --> Payment
    Order --> Rabbit[(RabbitMQ)]
    Payment --> Rabbit
    Rabbit -- payment.status --> Order
    Rabbit -- order.status --> Payment
    Order -. service registration .-> Eureka
    Product -. service registration .-> Eureka
    User -. service registration .-> Eureka
    Payment -. service registration .-> Eureka
    Gateway -. service registration .-> Eureka
```

Each data-owning service uses its own schema. Services do not share repositories or perform cross-schema joins. Public routes use the gateway; service-to-service calls use Eureka-based Feign clients. Status events use durable topic-exchange routes and each publisher first writes to a database outbox.

The Discovery Server is the registry itself; only the five Eureka clients register in its application list.
