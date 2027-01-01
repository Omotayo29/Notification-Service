# Notification Service

A Spring Boot service that accepts email and SMS notification requests, stores them in PostgreSQL, and dispatches them asynchronously through RabbitMQ.

## Features

- Asynchronous email and SMS delivery with `QUEUED`, `SENDING`, `RETRYING`, `SENT`, and `FAILED` statuses.
- A transactional outbox: saving a notification and its pending queue publication happen in the same database transaction.
- Idempotent notification creation using the `Idempotency-Key` request header.
- Database-backed templates with variable substitution.
- Delivery status history, bounded retries, a dead-letter queue, and authenticated dead-letter administration.
- HTTP Basic authentication for `/admin/**` and `/actuator/**`.
- Actuator metrics for accepted notifications, delivery attempts, successes, retries, failures, dead letters, and admin requeues.

## Technology

- Java 25 and Spring Boot
- PostgreSQL with Flyway migrations
- RabbitMQ through Spring AMQP
- Mailtrap-compatible SMTP for email
- Twilio Messages API for SMS

RabbitMQ uses Erlang/OTP as its runtime. This service is Java and communicates with the RabbitMQ broker over AMQP; it does not need Erlang source code.

## Requirements

- Java 25
- PostgreSQL
- RabbitMQ
- Mailtrap SMTP credentials for email delivery
- Twilio credentials and an SMS-capable sending number for SMS delivery

By default, Spring Boot expects RabbitMQ at `localhost:5672` with its standard local development credentials. Configure `SPRING_RABBITMQ_*` environment variables if your broker uses different connection settings.

## Configuration and running

Create or edit a `.env` file in the project root, using `.env.example` as a reference. Keep `.env` private and do not commit it. The application imports this file when it starts.

| Variable | Purpose |
| --- | --- |
| `DB_PASSWORD` | Password for the configured PostgreSQL user |
| `MAILTRAP_HOST`, `MAILTRAP_PORT`, `MAILTRAP_USERNAME`, `MAILTRAP_PASSWORD` | SMTP connection settings |
| `MAILTRAP_FROM` | Sender address for email |
| `ADMIN_USERNAME`, `ADMIN_PASSWORD` | Required credentials for admin and metrics endpoints |
| `SMS_TWILIO_ACCOUNT_SID`, `SMS_TWILIO_AUTH_TOKEN`, `SMS_TWILIO_FROM` | Twilio account and SMS sender settings |

Create a PostgreSQL database named `notification_service` before starting the application. Flyway applies the schema migrations automatically at startup. Ensure PostgreSQL and RabbitMQ are running, then start the service from PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

Run the test suite with:

```powershell
.\mvnw.cmd test
```

## API

### Create a notification

`POST /notifications` requires an `Idempotency-Key` header and returns `202 Accepted`.

Example email request:

```http
POST /notifications
Idempotency-Key: email-order-123
Content-Type: application/json
```

```json
{
  "recipient": "person@example.com",
  "channel": "EMAIL",
  "message": "Your order has shipped."
}
```

For SMS, use an E.164 recipient number and `channel: "SMS"`:

```json
{
  "recipient": "+14155552671",
  "channel": "SMS",
  "message": "Your appointment is tomorrow at 10 AM."
}
```

Reuse the same idempotency key only when retrying the same request. The service returns the original notification for an identical retry and returns `409 Conflict` if that key is reused with different request data.

### Check a notification

- `GET /notifications/{id}` returns the current status.
- `GET /notifications/{id}/history` returns its status transitions and reasons.

### Manage templates

All template endpoints require admin credentials:

- `GET /admin/templates` lists enabled templates.
- `POST /admin/templates` creates one.
- `PUT /admin/templates/{id}` updates and enables one.
- `DELETE /admin/templates/{id}` disables one without deleting it.

Email template example:

```json
{
  "name": "order-shipped",
  "channel": "EMAIL",
  "subject": "Order {{orderNumber}} shipped",
  "body": "Hello {{name}}, your order is on its way."
}
```

Use the returned template ID when creating a notification:

```json
{
  "recipient": "person@example.com",
  "channel": "EMAIL",
  "templateId": "YOUR_TEMPLATE_ID",
  "variables": {
    "orderNumber": "123",
    "name": "Sam"
  }
}
```

Provide either `message` or `templateId`, not both. Every placeholder used by a template must have a matching entry in `variables`.

### Admin and metrics

HTTP Basic credentials from `.env` are required for `/admin/**` and `/actuator/**`. `/actuator/health` is public.

- `GET /admin/dead-letters` lists unresolved dead-letter records.
- `POST /admin/dead-letters/{id}/requeue` requeues an eligible failed notification.
- `GET /actuator/metrics` lists available metrics.
- `GET /actuator/metrics/notifications.delivery.succeeded?tag=channel:EMAIL` shows successful email deliveries.

## Delivery behavior and limitations

Notifications are persisted with their outbox records before the relay publishes them to RabbitMQ. The consumer acknowledges a message after processing; unexpected processing failures are requeued. Delivery failures are retried up to three attempts, with 5-second and 30-second retry delays, before being dead-lettered.

SMS delivery requires a Twilio account that permits the requested destination and message content. Trial-account restrictions can limit recipients and message bodies; check the current Twilio account limits before testing. This project has not been verified against a live Twilio account.

RabbitMQ delivery is at-least-once. Idempotency prevents duplicate notification creation from retried API requests, but it cannot guarantee exactly-once delivery if a worker fails after a provider accepts a message.
