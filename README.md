# E-Commerce Order Management API

A production-style REST backend for an online store, built with **Java and Spring Boot**. It covers the complete order workflow: a product catalog, per-customer shopping carts, and orders that move through a validated status lifecycle, with inventory kept consistent under concurrent access.

The goal of this project was to design and defend the architecture of a realistic business system, not just expose CRUD endpoints. This README explains what was built and why.

## Table of contents

- [Features](#features)
- [Tech stack](#tech-stack)
- [Architecture](#architecture)
- [Database design](#database-design)
- [Order lifecycle](#order-lifecycle)
- [Authentication and authorization](#authentication-and-authorization)
- [API reference](#api-reference)
- [Getting started](#getting-started)
- [Example requests and responses](#example-requests-and-responses)
- [Error responses](#error-responses)
- [Testing](#testing)
- [Security considerations](#security-considerations)
- [Key design decisions](#key-design-decisions)
- [Known limitations and future improvements](#known-limitations-and-future-improvements)
- [Author](#author)

## Features

**Authentication and security**
- Registration and login with stateless JWT authentication
- Role-based access control (`CUSTOMER` and `ADMIN`)
- Ownership checks so customers can only reach their own cart and orders
- Password change that re-verifies the current password
- The admin account is created at startup from environment variables, never through a public endpoint

**Catalog**
- Category management (public reads, admin writes)
- Product management with `BigDecimal` pricing, unique SKUs, and a product status (`ACTIVE`, `INACTIVE`, `DISCONTINUED`)
- Product search with optional name, category, price-range, and status filters, plus pagination and sorting

**Shopping cart**
- One cart per customer, created automatically at registration
- Adding a product that is already in the cart increases its quantity instead of creating a duplicate line
- Prices and availability are always read live from the product
- Stock and availability are validated when items are added or changed

**Orders**
- Place an order from the cart: stock is re-validated, prices are snapshotted, inventory is deducted, and the cart is cleared, all in one transaction
- Paginated order history for customers, and a view of all orders for admins
- A validated status lifecycle that rejects invalid transitions
- Cancellation (restores stock) and a return workflow with a 15-day window and admin approval

**Engineering**
- Layered architecture with DTOs between the API and the entities
- Centralized exception handling with a consistent error format
- Optimistic locking on products to prevent overselling under concurrent orders
- OpenAPI documentation with an interactive Swagger UI and JWT support

## Tech stack

| Area | Technology |
|------|------------|
| Language | Java 26 |
| Framework | Spring Boot 4.1.1 (Spring Framework 7, Spring Security 7) |
| Web | Spring Web MVC |
| Persistence | Spring Data JPA, Hibernate 7 |
| Database | MySQL-compatible (developed against MariaDB 10.4) |
| Security | Spring Security, JWT (JJWT 0.12.5), BCrypt |
| Validation | Bean Validation |
| API docs | springdoc-openapi (OpenAPI 3, Swagger UI) |
| Testing | JUnit 5, Mockito |
| Build | Maven (wrapper included) |
| Other | Lombok |

## Architecture

The application is a modular monolith with a classic layered structure.

```
Ecom-API/
└── ecommerce-order-management-api/
    └── src/main/java/com/clement/ecommerceordermanagementapi/
        ├── config/          Security, OpenAPI, password encoder, admin seeder
        ├── controller/      REST endpoints (HTTP concerns only)
        ├── service/         Business rules and transactions
        ├── repository/      Spring Data JPA repositories
        ├── specification/   Dynamic product search filters
        ├── entity/          JPA entities and enums
        ├── dto/
        │   ├── request/     Validated request bodies
        │   └── response/    API response shapes
        ├── security/        JWT filter and token service
        └── exception/       Custom exceptions and the global handler
```

**Request flow:** `JwtAuthFilter` authenticates the token, the controller validates the request DTO and delegates to a service, the service enforces business rules inside a transaction and talks to repositories, and the global exception handler turns any failure into a consistent JSON error.

**Why DTOs:** entities are never returned from controllers. Responses only contain fields that were deliberately added, so sensitive fields (such as password hashes) cannot leak, and request bodies cannot set fields a client should not control (such as a user's role).

## Database design

```mermaid
erDiagram
    USERS ||--|| CARTS : has
    CARTS ||--o{ CART_ITEMS : contains
    PRODUCTS ||--o{ CART_ITEMS : "referenced by"
    CATEGORIES ||--o{ PRODUCTS : groups
    USERS ||--o{ ORDERS : places
    ORDERS ||--o{ ORDER_ITEMS : contains
    PRODUCTS ||--o{ ORDER_ITEMS : "referenced by"
```

- `carts.user_id` is unique, so each user has exactly one cart.
- `cart_items` has a composite unique constraint on `(cart_id, product_id)`, so a product appears once per cart.
- `products.sku` is unique. Prices are stored as `DECIMAL(10,2)` and mapped to `BigDecimal` to avoid floating-point errors.
- `order_items` stores its own `unit_price` and `subtotal`. See [Key design decisions](#key-design-decisions).
- `orders.order_reference` is a random UUID that is safe to show to customers, unlike the sequential internal ID.
- `products.version` supports optimistic locking.
- Relationships are lazy by default. Queries that need related data fetch it explicitly to avoid N+1 queries.

## Order lifecycle

```
PENDING -> CONFIRMED -> PROCESSING -> SHIPPED -> DELIVERED
   |           |            |
   +-----------+------------+--> CANCELLED

DELIVERED -> RETURN_REQUESTED -> RETURNED
                  |
                  +--> DELIVERED   (admin rejects the return)
```

- Allowed transitions are defined in a single map, so the whole lifecycle can be read and tested in one place. `CANCELLED` and `RETURNED` are terminal.
- Customers can cancel while the order is `PENDING`, `CONFIRMED`, or `PROCESSING`. Cancelling restores the reserved stock.
- Return requests are only accepted for `DELIVERED` orders, within 15 days of the delivery time, and need admin approval.
- Only admins move an order through `CONFIRMED`, `PROCESSING`, `SHIPPED`, and `DELIVERED`.

## Authentication and authorization

- **Stateless JWT:** the server keeps no session. Tokens are signed with an HMAC key and expire after 24 hours.
- **Passwords** are hashed with BCrypt.
- **Roles:** `CUSTOMER` (assigned at registration) and `ADMIN` (created at startup).
- **Admin endpoints** are protected with `@PreAuthorize("hasRole('ADMIN')")`.
- **Ownership:** cart endpoints never take a user ID. The user comes from the verified token. Order lookups query by both order ID and owner, so someone else's order looks like it does not exist.

## API reference

Interactive documentation is available through Swagger UI once the app is running. The tables below summarize the endpoints.

**Auth**

| Method | Endpoint | Access | Description |
|--------|----------|--------|-------------|
| POST | `/api/v1/auth/register` | Public | Register a customer and receive a JWT |
| POST | `/api/v1/auth/login` | Public | Log in and receive a JWT |
| PATCH | `/api/v1/auth/change-password` | Authenticated | Change your password (needs the current one) |

**Categories**

| Method | Endpoint | Access | Description |
|--------|----------|--------|-------------|
| GET | `/api/v1/categories` | Public | List categories |
| GET | `/api/v1/categories/{id}` | Public | Get a category |
| POST | `/api/v1/categories` | Admin | Create a category |
| PUT | `/api/v1/categories/{id}` | Admin | Update a category |
| DELETE | `/api/v1/categories/{id}` | Admin | Delete a category |

**Products**

| Method | Endpoint | Access | Description |
|--------|----------|--------|-------------|
| GET | `/api/v1/products` | Public | List all products |
| GET | `/api/v1/products/{id}` | Public | Get a product |
| GET | `/api/v1/products/search` | Public | Search, filter, paginate, and sort |
| POST | `/api/v1/products` | Admin | Create a product |
| PUT | `/api/v1/products/{id}` | Admin | Update product details (not status) |
| PATCH | `/api/v1/products/{id}/status` | Admin | Set `ACTIVE`, `INACTIVE`, or `DISCONTINUED` |
| DELETE | `/api/v1/products/{id}` | Admin | Delete a product |

Search parameters: `search`, `categoryId`, `minPrice`, `maxPrice`, `status`, `page`, `size`, `sort` (for example `sort=price,asc`). All are optional.

**Cart**

| Method | Endpoint | Access | Description |
|--------|----------|--------|-------------|
| GET | `/api/v1/cart` | Authenticated | View your cart |
| POST | `/api/v1/cart/items` | Authenticated | Add a product (increases quantity if already present) |
| PUT | `/api/v1/cart/items/{itemId}` | Authenticated | Set an item's quantity |
| DELETE | `/api/v1/cart/items/{itemId}` | Authenticated | Remove an item |
| DELETE | `/api/v1/cart` | Authenticated | Clear the cart |

**Orders**

| Method | Endpoint | Access | Description |
|--------|----------|--------|-------------|
| POST | `/api/v1/orders` | Authenticated | Place an order from your cart |
| GET | `/api/v1/orders` | Authenticated | Your order history (paginated, newest first) |
| GET | `/api/v1/orders/{id}` | Authenticated | One of your orders |
| PATCH | `/api/v1/orders/{id}/cancel` | Authenticated | Cancel one of your orders |
| PATCH | `/api/v1/orders/{id}/return-request` | Authenticated | Request a return for a delivered order |
| GET | `/api/v1/orders/admin` | Admin | All orders (paginated) |
| PATCH | `/api/v1/orders/{id}/status` | Admin | Move an order to a new status |

## Getting started

### Prerequisites

- JDK 26 (the project is configured for Java 26)
- A MySQL-compatible database server running locally (MySQL 8+ or MariaDB)
- Git

Maven is not required separately. The included wrapper (`mvnw`) downloads it.

### 1. Clone the repository

```bash
git clone https://github.com/Bellington02/ecommerce-order-management-api.git
cd ecommerce-order-management-api/ecommerce-order-management-api
```

### 2. Set the environment variables

| Variable | Required | Description |
|----------|----------|-------------|
| `JWT_SECRET` | Yes | Base64-encoded signing key, at least 32 bytes before encoding |
| `ADMIN_PASSWORD` | Yes | Password for the admin account created on first startup |
| `SPRING_DATASOURCE_URL` | No | Defaults to `jdbc:mysql://localhost:3306/ecommerce_db?createDatabaseIfNotExist=true` |
| `SPRING_DATASOURCE_USERNAME` | No | Defaults to `root` |
| `SPRING_DATASOURCE_PASSWORD` | No | Defaults to empty |

The application refuses to start if `JWT_SECRET` or `ADMIN_PASSWORD` is missing. This is deliberate, so a secret can never silently fall back to an insecure default.

Generate a signing key:

```powershell
# Windows PowerShell
$b = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```

```bash
# macOS / Linux
openssl rand -base64 32
```

Set the variables for your session:

```powershell
# Windows PowerShell
$env:JWT_SECRET = "your-generated-key"
$env:ADMIN_PASSWORD = "choose-a-strong-password"
```

```bash
# macOS / Linux
export JWT_SECRET="your-generated-key"
export ADMIN_PASSWORD="choose-a-strong-password"
```

In IntelliJ IDEA, add the same variables to the **Environment variables** field of your Spring Boot run configuration.

### 3. Run the application

```bash
# macOS / Linux
./mvnw spring-boot:run

# Windows
mvnw.cmd spring-boot:run
```

The database `ecommerce_db` is created automatically if the database user is allowed to create databases, and the tables are generated on startup.

The app listens on `http://localhost:8080`. On first startup an admin account is created with the email `admin@ecommerce.com`, the username `admin`, and the password you set in `ADMIN_PASSWORD`.

### Docker (in progress)

A Dockerfile and a Docker Compose setup, to run the API and its database together with one command, are being finalized. They are not part of this repository yet.

### Using Swagger UI

1. Open `http://localhost:8080/swagger-ui/index.html`.
2. Call `POST /api/v1/auth/login` with the admin (or a customer) credentials and copy the `token` value from the response.
3. Click **Authorize** at the top of the page, paste the token (without the word `Bearer`), and confirm.
4. Every protected endpoint you try from now on is sent with that token.

The raw OpenAPI document is available at `http://localhost:8080/v3/api-docs`.

<!--
Optional: add a Swagger UI screenshot here once you have one.
![Swagger UI](docs/images/swagger-ui.png)
-->

## Example requests and responses

The examples use `curl` with bash-style quoting. You can also run them from Swagger UI.

**Register a customer**

```bash
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"jane","email":"jane@example.com","password":"password123"}'
```

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "username": "jane",
  "email": "jane@example.com",
  "role": "CUSTOMER"
}
```

**Create a product (admin)**

```bash
curl -X POST http://localhost:8080/api/v1/products \
  -H "Authorization: Bearer <admin-token>" \
  -H "Content-Type: application/json" \
  -d '{"name":"Wireless Headphones","description":"Over-ear, noise cancelling","price":250.00,"sku":"HEADPHONES-001","stockQuantity":40,"categoryId":1}'
```

```json
{
  "id": 1,
  "name": "Wireless Headphones",
  "description": "Over-ear, noise cancelling",
  "price": 250.00,
  "sku": "HEADPHONES-001",
  "stockQuantity": 40,
  "status": "ACTIVE",
  "category": { "id": 1, "name": "Electronics" },
  "createdAt": "2026-11-24T09:15:30",
  "updatedAt": "2026-11-24T09:15:30"
}
```

**Search products**

```bash
curl "http://localhost:8080/api/v1/products/search?search=headphones&minPrice=100&page=0&size=10&sort=price,asc"
```

**Add to cart**

```bash
curl -X POST http://localhost:8080/api/v1/cart/items \
  -H "Authorization: Bearer <customer-token>" \
  -H "Content-Type: application/json" \
  -d '{"productId":1,"quantity":2}'
```

```json
{
  "id": 1,
  "items": [
    {
      "id": 1,
      "productId": 1,
      "productName": "Wireless Headphones",
      "price": 250.00,
      "quantity": 2,
      "subtotal": 500.00,
      "available": true
    }
  ],
  "totalAmount": 500.00
}
```

**Place an order from the cart**

```bash
curl -X POST http://localhost:8080/api/v1/orders \
  -H "Authorization: Bearer <customer-token>"
```

```json
{
  "id": 1,
  "orderReference": "3f1c2a9e-7d4b-4c1a-9b53-2f6e8d0a1c77",
  "status": "PENDING",
  "items": [
    {
      "productId": 1,
      "productName": "Wireless Headphones",
      "quantity": 2,
      "unitPrice": 250.00,
      "subtotal": 500.00
    }
  ],
  "totalAmount": 500.00,
  "deliveredAt": null,
  "createdAt": "2026-11-24T09:20:11",
  "updatedAt": "2026-11-24T09:20:11"
}
```

**Move an order forward (admin)**

```bash
curl -X PATCH http://localhost:8080/api/v1/orders/1/status \
  -H "Authorization: Bearer <admin-token>" \
  -H "Content-Type: application/json" \
  -d '{"status":"CONFIRMED"}'
```

## Error responses

Every error uses the same structure:

```json
{
  "timestamp": "2026-11-24T09:25:42.118",
  "status": 409,
  "error": "INSUFFICIENT_STOCK",
  "message": "Insufficient stock for 'Wireless Headphones': requested 50, only 38 available",
  "path": "/api/v1/cart/items"
}
```

Validation errors also include a `validationErrors` object that maps each invalid field to its message.

| Error code | Status | When it happens |
|------------|--------|-----------------|
| `VALIDATION_FAILED` | 400 | A request body field failed validation |
| `INVALID_PARAMETER` | 400 | A path or query parameter has the wrong type |
| `INVALID_CURRENT_PASSWORD` | 400 | The current password given for a password change is wrong |
| `INVALID_CREDENTIALS` | 401 | Wrong email or password at login |
| `NOT_FOUND` | 404 | The resource does not exist (or is not yours) |
| `DUPLICATE_RESOURCE` | 409 | A unique value (email, username, SKU, category name) is already taken |
| `RESOURCE_IN_USE` | 409 | A category that still has products, or a product that appears in orders or carts, cannot be deleted |
| `DATA_CONFLICT` | 409 | The request conflicts with existing data (a database constraint was violated) |
| `EMPTY_CART` | 409 | Tried to place an order with an empty cart |
| `INSUFFICIENT_STOCK` | 409 | The requested quantity exceeds available stock |
| `PRODUCT_UNAVAILABLE` | 409 | The product is not `ACTIVE` |
| `INVALID_ORDER_STATE` | 409 | The order cannot move to the requested status |
| `RETURN_WINDOW_EXPIRED` | 409 | The 15-day return window has passed |
| `CONCURRENT_MODIFICATION` | 409 | Another request changed the same stock at the same moment; retry |
| `INTERNAL_SERVER_ERROR` | 500 | Unexpected error (details are logged, not returned) |

Requests without a valid token receive a `401`, and requests without the required role receive a `403`.

## Testing

Unit tests use JUnit 5 and Mockito. The order service is tested in isolation, with its repositories replaced by mocks, so the tests are fast and need no database.

`OrderServiceTest` covers order creation:
- an empty cart is rejected and nothing is saved
- totals are calculated correctly and stock is deducted
- insufficient stock is rejected
- an unavailable (discontinued) product is rejected

Run only the unit tests:

```bash
./mvnw test -Dtest=OrderServiceTest
```

The project also contains the standard Spring Boot context-load test. It starts the full application, so it needs the database running and the environment variables set.

## Security considerations

- **Authentication:** stateless JWT with a signing key supplied through the environment, never stored in the repository.
- **Password storage:** BCrypt hashes. Passwords and tokens are never logged or returned.
- **Authorization:** role checks on admin endpoints, plus ownership checks at the query level so customers cannot access each other's carts or orders (protection against broken object-level authorization).
- **No public admin registration:** the admin account is seeded from environment variables at startup, which closes the privilege-escalation route a public admin-registration endpoint would create.
- **Mass assignment:** request DTOs contain only the fields a client may set. The role is assigned by the server.
- **Data exposure:** responses use DTOs, so internal fields never leave the API.
- **Login errors:** wrong email and wrong password return the same message, so accounts cannot be discovered by trying emails.
- **Input validation:** Bean Validation on request bodies, and type checking on path and query parameters.
- **SQL injection:** all queries go through JPA, derived queries, or parameterized JPQL.
- **Concurrency:** optimistic locking prevents two simultaneous orders from overselling the same stock.
- **CSRF:** disabled on purpose, because authentication uses a bearer token and not cookies.

## Key design decisions

| Decision | Reasoning |
|----------|-----------|
| `OrderItem` stores the price at the time of purchase, while `CartItem` reads the live price | An order is a permanent record, so later price changes must not rewrite history. A cart is a temporary state and should show the current price. |
| Order creation runs in one transaction | Stock deduction, order creation, and cart clearing succeed or fail together, so inventory never drifts from the orders. |
| Stock is re-validated at checkout, not only when adding to the cart | Products can sell out or be discontinued while they sit in a cart. |
| Optimistic locking (`@Version`) on products | A transaction alone does not stop two concurrent orders from reading the same stock. A version check makes the second one fail and retry. |
| Order status transitions in one explicit map | The whole lifecycle is readable in one place and easy to test. |
| Cancelling restores stock using the order's own items | The order is the exact record of what was deducted. |
| `Category` to `Product` is one-directional | Products always need their category. Navigating from a category to its products is better done with a repository query, and a two-way link adds serialization and lifecycle complications. |
| Dynamic product search with JPA Specifications | Every filter is optional and combinable, which would need one method per combination with derived query names. |
| `@EntityGraph` for paginated queries that need related data | It avoids N+1 queries without the in-memory pagination problem that `JOIN FETCH` causes with collections. |
| Services are concrete classes, with no interface/implementation pairs | There is one implementation of each, so the extra layer added no value. |
| Order reference is a UUID | The sequential database ID is internal and would reveal order volume. |
| Referenced products are discontinued, not deleted | Order history must stay intact, so a product that appears in orders or carts cannot be deleted. The API returns a clear 409 and points to the `DISCONTINUED` status instead. |


## Known limitations and future improvements

Known limitations:
- No rate limiting or brute-force protection on login.
- Tokens cannot be revoked before they expire (no refresh tokens or logout).
- The schema is generated by Hibernate (`ddl-auto=update`). A real deployment should use migrations.
- Test coverage is focused on the order service. There are no controller or repository tests yet.

Planned improvements:
- Docker and Docker Compose setup for running the API and the database together (in progress)
- Rate limiting, refresh tokens, and password reset by email
- Database migrations with Flyway or Liquibase
- Controller, repository, and concurrency tests, including a test that exercises the optimistic locking path
- Idempotency keys for order creation, so a repeated request cannot create two orders
- CI with GitHub Actions
- Caching and further query optimization if the catalog grows

## Author

Built by Clement Oduro ([@Bellington02](https://github.com/Bellington02)) as a portfolio project to practice designing and securing a Spring Boot backend.
