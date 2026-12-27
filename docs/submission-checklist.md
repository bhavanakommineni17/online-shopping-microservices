# Final Submission Checklist

## Source and build

- [x] Run `mvn -B verify` in all six service modules; 15 tests passed.
- [x] Confirm Java 21 is selected and the project versions remain unchanged.
- [x] Review application configuration for embedded credentials; database user/password values are required environment variables.
- [x] Preserve existing `ScreenShots` directories, host MySQL records, and Compose volumes.

## Runtime

- [x] Start MySQL and RabbitMQ using the local-only `.env.example` values; replace them before reuse outside this test environment.
- [x] Start the six applications, confirm Discovery Server health and five registered Eureka clients.
- [x] Exercise supported Gateway CRUD, bulk, filter, reservation, checkout, recovery, cancellation, and payment routes.
- [x] Verify checkout success/failure, payment idempotency, and inventory compensation against the Compose databases.
- [x] Run concurrent reservations; one request succeeded, one conflicted, and stock did not go negative.
- [x] Validate Compose health and container DNS through live service communication.
- [x] Stop/restart the project User, Product, Payment, and RabbitMQ containers for outage/recovery tests; all are healthy again.
- [!] A controlled payment-service outage left test order 19 in `PAYMENT_UNKNOWN` with its stock reservation retained. Do not automatically release it; there was no payment record after recovery.

## Deliverables

- [x] Include README, `TASKS.md`, docs, SQL reference, Postman collection/environment, and Docker files.
- [x] Provide a screenshot checklist and demonstration sequence; existing screenshots remain unchanged and no screenshots were fabricated.
- [x] Record remaining checks as blocked/pending in `TASKS.md`.
- [x] No actual `.env` file is present; ignore rules exclude local env files, build output, logs, key material, and workspace-local tasks.

## Publishing

- [x] GitHub CLI verified as `bhavanakommineni17`; private repository created and `main` commit `321a56bc685b58609defee3a0dcfc4deff6528fe` pushed and verified.
- [!] Docker Hub publishing is partial. Check `TASKS.md` for current per-image tags/digests, visibility, and the remaining authentication/visibility blockers.
