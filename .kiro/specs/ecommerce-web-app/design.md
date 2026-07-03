# Design Document: E-Commerce Web Application

## Overview

This document describes the technical design for a full-stack e-commerce web application. The system is structured as a RESTful backend API with a relational (or document) database, exposing endpoints consumed by a frontend client. 

The backend is organized around four logical service domains: authentication, catalog, cart, and orders. These domains map directly to the business requirements and are implemented as separate modules (not separate deployable services) within a single API process, sharing a database connection pool and common middleware.

Key design decisions:
- Stateless authentication via JWT (no server-side session storage)
- Role-based access enforced at the middleware layer before handlers execute
- Soft-delete for products (inactive flag) to preserve order history referential integrity
- Transactional checkout to prevent overselling under concurrent load
- ORM-based database abstraction to support MySQL, PostgreSQL, and MongoDB through configuration

---

## Architecture

The system follows a layered architecture:

```
┌────────────────────────────────────────────┐
│                  Client                    │
│          (Browser / Mobile App)            │
└───────────────────┬────────────────────────┘
                    │ HTTPS / REST
┌───────────────────▼────────────────────────┐
│               API Layer                    │
│  ┌──────────────────────────────────────┐  │
│  │  Middleware Chain                    │  │
│  │  (Body Parser → Auth → RBAC → Rate) │  │
│  └──────────────────────────────────────┘  │
│  ┌──────────┐ ┌─────────┐ ┌────────────┐  │
│  │   Auth   │ │Catalog  │ │  Cart &    │  │
│  │  Router  │ │ Router  │ │  Orders    │  │
│  └────┬─────┘ └────┬────┘ │  Router   │  │
│       │             │      └─────┬──────┘  │
│  ┌────▼─────────────▼────────────▼──────┐  │
│  │           Service Layer              │  │
│  │  (AuthService, CatalogService,       │  │
│  │   CartService, OrderService)         │  │
│  └──────────────────┬───────────────────┘  │
│  ┌──────────────────▼───────────────────┐  │
│  │         Repository Layer             │  │
│  │  (UserRepo, ProductRepo, CartRepo,   │  │
│  │   OrderRepo)                         │  │
│  └──────────────────┬───────────────────┘  │
└─────────────────────┼──────────────────────┘
                       │
┌──────────────────────▼───────────────────┐
│              Database                    │
│     (MySQL / PostgreSQL / MongoDB)       │
└──────────────────────────────────────────┘
```

### Request Lifecycle

1. Request arrives at the API process
2. Global middleware runs: body size limit, JSON parser, request logger
3. Route-specific middleware runs: JWT verification, role authorization
4. Router dispatches to the appropriate handler
5. Handler calls into the service layer with validated inputs
6. Service layer applies business logic and calls repository methods
7. Repository executes database queries and returns domain objects
8. Handler serializes the response and sends it

### Authentication Flow

```
Client                API                  Database
  │                    │                      │
  │── POST /auth/reg ──▶│                      │
  │                    │── hash password ─────▶│
  │                    │── INSERT user ────────▶│
  │◀── 201 Created ────│                      │
  │                    │                      │
  │── POST /auth/login ▶│                      │
  │                    │── SELECT user ────────▶│
  │                    │◀─ user row ───────────│
  │                    │── verify hash         │
  │◀── 200 + JWT token ─│                      │
  │                    │                      │
  │── GET /products    │                      │
  │   Authorization:   │                      │
  │   Bearer <token> ──▶│                      │
  │                    │── verify JWT (local)  │
  │◀── 200 products ───│                      │
```

---

## Components and Interfaces

### Auth Module

Handles registration, login, and token verification middleware.

```
POST   /api/auth/register
POST   /api/auth/login
```

**AuthService interface:**
```
register(email, password) → { userId, email, role }
login(email, password)    → { token: JWT }
verifyToken(token)        → { userId, role } | throws 401
```

**Middleware:**
```
authenticate(req, res, next)     – validates Bearer JWT, attaches req.user
requireRole(role)(req, res, next) – checks req.user.role, returns 403 if mismatch
```

### Catalog Module

Handles product listing, search, filtering, and admin CRUD.

```
GET    /api/products              – paginated list (public)
GET    /api/products/:id          – single product (public)
POST   /api/products              – create (admin only)
PATCH  /api/products/:id          – partial update (admin only)
DELETE /api/products/:id          – soft delete (admin only)
```

Query parameters for listing: `page`, `limit`, `search`, `category`

**CatalogService interface:**
```
listProducts(filters, pagination) → { items: Product[], total, page, limit }
getProduct(id)                    → Product | throws 404
createProduct(data)               → Product
updateProduct(id, partialData)    → Product
deleteProduct(id)                 → void
```

### Cart Module

```
GET    /api/cart                  – current cart (customer)
POST   /api/cart/items            – add item (customer)
PATCH  /api/cart/items/:productId – update quantity (customer)
DELETE /api/cart/items/:productId – remove item (customer)
```

**CartService interface:**
```
getCart(userId)                            → Cart
addItem(userId, productId, quantity)       → Cart | throws 422
updateItem(userId, productId, quantity)    → Cart
removeItem(userId, productId)              → Cart
clearCart(userId)                          → void
```

### Order Module

```
POST   /api/orders                – checkout (customer)
GET    /api/orders                – customer order history (customer)
GET    /api/orders/:id            – single order (customer, own only)
GET    /api/admin/orders          – all orders (admin)
PATCH  /api/admin/orders/:id      – update status (admin)
```

**OrderService interface:**
```
checkout(userId)                        → Order | throws 400 | 422
getOrdersForCustomer(userId)            → Order[]
getOrder(orderId, requestingUserId)     → Order | throws 403 | 404
getAllOrders(pagination)                → { items: Order[], total, page, limit }
updateOrderStatus(orderId, status)      → Order | throws 400
```

---

## Data Models

### User

| Field       | Type         | Notes                              |
|-------------|-------------|-------------------------------------|
| id          | UUID / ObjectId | Primary key                    |
| email       | string       | Unique, indexed                    |
| passwordHash| string       | bcrypt hash with embedded salt     |
| role        | enum         | "user" \| "admin", default "user"  |
| createdAt   | timestamp    |                                    |

### Product

| Field       | Type         | Notes                              |
|-------------|-------------|-------------------------------------|
| id          | UUID / ObjectId | Primary key                    |
| name        | string       | Required, indexed for search       |
| description | string       | Indexed for search                 |
| price       | decimal      | Required, ≥ 0                      |
| stockQty    | integer      | Required, ≥ 0                      |
| category    | string       | Indexed for filter                 |
| isActive    | boolean      | Default true; false = soft-deleted |
| createdAt   | timestamp    |                                    |
| updatedAt   | timestamp    |                                    |

### CartItem

| Field       | Type         | Notes                              |
|-------------|-------------|-------------------------------------|
| id          | UUID / ObjectId | Primary key                    |
| userId      | FK → User    | Indexed                            |
| productId   | FK → Product |                                    |
| quantity    | integer      | ≥ 1                                |
| addedAt     | timestamp    |                                    |

For MongoDB: CartItems are embedded as an array within a Cart document keyed by `userId`.

### Order

| Field       | Type         | Notes                                        |
|-------------|-------------|-----------------------------------------------|
| id          | UUID / ObjectId | Primary key                              |
| userId      | FK → User    | Indexed                                      |
| status      | enum         | "pending" \| "processing" \| "shipped" \| "delivered" \| "cancelled" |
| totalPrice  | decimal      | Computed at checkout time, stored immutably  |
| createdAt   | timestamp    | Indexed descending                           |
| updatedAt   | timestamp    |                                              |

### OrderItem

| Field       | Type         | Notes                              |
|-------------|-------------|-------------------------------------|
| id          | UUID / ObjectId | Primary key                    |
| orderId     | FK → Order   |                                    |
| productId   | FK → Product | Nullable after product deletion    |
| productName | string       | Snapshot at order time             |
| unitPrice   | decimal      | Snapshot at order time             |
| quantity    | integer      |                                    |

For MongoDB: OrderItems are embedded as an array within the Order document.

### Entity Relationship Diagram

```mermaid
erDiagram
    USER {
        uuid id PK
        string email
        string passwordHash
        string role
        timestamp createdAt
    }
    PRODUCT {
        uuid id PK
        string name
        string description
        decimal price
        int stockQty
        string category
        boolean isActive
        timestamp createdAt
        timestamp updatedAt
    }
    CART_ITEM {
        uuid id PK
        uuid userId FK
        uuid productId FK
        int quantity
        timestamp addedAt
    }
    ORDER {
        uuid id PK
        uuid userId FK
        string status
        decimal totalPrice
        timestamp createdAt
        timestamp updatedAt
    }
    ORDER_ITEM {
        uuid id PK
        uuid orderId FK
        uuid productId FK
        string productName
        decimal unitPrice
        int quantity
    }

    USER ||--o{ CART_ITEM : "has"
    PRODUCT ||--o{ CART_ITEM : "referenced by"
    USER ||--o{ ORDER : "places"
    ORDER ||--|{ ORDER_ITEM : "contains"
    PRODUCT ||--o{ ORDER_ITEM : "referenced by"
```

---

## Correctness Properties

*A property is a characteristic or behavior that should hold true across all valid executions of a system — essentially, a formal statement about what the system should do. Properties serve as the bridge between human-readable specifications and machine-verifiable correctness guarantees.*

### Property 1: Registration creates a retrievable user

*For any* valid (email, password) pair submitted to the registration endpoint, the system should create a user record that can subsequently be found by that email, and the returned response should have a 2xx status code.

**Validates: Requirements 1.1**

---

### Property 2: Duplicate email registration is rejected

*For any* email address that has already been registered, a second registration attempt with that same email should return a 409 Conflict response and not create a duplicate user record.

**Validates: Requirements 1.2**

---

### Property 3: Login round-trip returns valid JWT with correct claims

*For any* user registered with a given email and password, logging in with those same credentials should return a JWT that, when decoded, contains the correct userId and role fields matching the registered user.

**Validates: Requirements 1.3**

---

### Property 4: Invalid or expired tokens are rejected on all protected endpoints

*For any* protected API endpoint and any request carrying an invalid or expired token (including malformed JWTs, tampered signatures, or past-expiry tokens), the response should be 401 Unauthorized.

**Validates: Requirements 1.4**

---

### Property 5: Passwords are never stored in plaintext

*For any* two users registered with the same password, the stored passwordHash values should differ from each other and differ from the plaintext password (proving per-user salting via bcrypt or equivalent).

**Validates: Requirements 1.5**

---

### Property 6: RBAC is consistently enforced across roles and endpoints

*For any* product management endpoint (POST/PATCH/DELETE /api/products), a request from an admin-role user should succeed (not return 401 or 403), a request from a customer-role user should return 403, and a request with no token should return 401.

**Validates: Requirements 2.1, 2.2, 2.3**

---

### Property 7: Newly registered users default to the "user" role

*For any* new registration (not explicitly assigning a role), the resulting user record should have role equal to "user".

**Validates: Requirements 2.4**

---

### Property 8: Product list only returns active products

*For any* catalog state containing a mix of active and inactive (soft-deleted) products, the product listing endpoint should return only active products, and the pagination metadata (total, page, limit) should reflect only active products.

**Validates: Requirements 3.1, 4.3**

---

### Property 9: Search returns all and only matching products (case-insensitive)

*For any* search term and any set of products, the search results should include every product whose name or description contains the term (case-insensitively) and should not include any product that does not match the term.

**Validates: Requirements 3.2**

---

### Property 10: Category filter returns only products in that category

*For any* category value and any set of products, the filtered results should contain only products belonging to that category.

**Validates: Requirements 3.3**

---

### Property 11: Product fetch by ID returns all required fields

*For any* existing product, fetching it by ID should return a response containing name, description, price, stockQty, and category.

**Validates: Requirements 3.4**

---

### Property 12: Product creation is a round-trip

*For any* valid product payload submitted by an admin, the response should contain an assigned ID, and a subsequent GET /api/products/:id should return a product with all the same field values.

**Validates: Requirements 4.1**

---

### Property 13: Partial update only modifies provided fields

*For any* existing product and any non-empty subset of updatable fields, a PATCH request should update exactly those fields and leave all other fields unchanged.

**Validates: Requirements 4.2**

---

### Property 14: Invalid product creation inputs are rejected with 400

*For any* product creation request where any required field (name, price, stockQty) is absent, or where price or stockQty is a negative number, the response should be 400 Bad Request and no product should be created in the database.

**Validates: Requirements 4.4, 4.5**

---

### Property 15: Adding an item to the cart is idempotent with quantity accumulation

*For any* user and product, adding the product to the cart N times (each with quantity Q) should result in a cart item with total quantity N×Q (or create the item if it did not exist). Setting the item quantity to zero or explicitly deleting it should result in the item being absent from the cart.

**Validates: Requirements 5.1, 5.2, 5.3**

---

### Property 16: Cart contents include all required display fields

*For any* cart with at least one item, the GET /api/cart response should include for each line item: product name, unit price, quantity, and line total (unit price × quantity).

**Validates: Requirements 5.4**

---

### Property 17: Checkout atomicity — order created, stock decremented, cart cleared

*For any* non-empty cart where all items have sufficient stock, a successful checkout should atomically: (1) create an Order with status "pending" and return its ID, (2) decrement each product's stockQty by the ordered quantity, and (3) leave the customer's cart empty.

**Validates: Requirements 6.1, 6.2, 6.3**

---

### Property 18: Customer order list is owner-scoped and sorted by date descending

*For any* customer with one or more orders, the GET /api/orders response should include only that customer's orders (no other customers' orders) and should be sorted by createdAt in descending order.

**Validates: Requirements 7.1**

---

### Property 19: Cross-customer order access is forbidden

*For any* two distinct customers A and B, customer A requesting customer B's order by ID should return 403 Forbidden.

**Validates: Requirements 7.3**

---

### Property 20: Admin order list is paginated and spans all customers

*For any* set of orders across multiple customers, the admin GET /api/admin/orders response should include orders from all customers and include pagination metadata.

**Validates: Requirements 8.1**

---

### Property 21: Order status update is a round-trip

*For any* existing order and any valid status value, an admin PATCH /api/admin/orders/:id with that status should return the updated order with the new status, and a subsequent fetch of that order should reflect the same status.

**Validates: Requirements 8.2**

---

### Property 22: Invalid order status values are rejected with 400

*For any* string that is not a member of the valid order status enum, an admin attempt to set that status should return 400 Bad Request and the response body should list the valid status values.

**Validates: Requirements 8.3**

---

### Property 23: All API responses are JSON

*For any* request to any API endpoint (regardless of success or error outcome), the response should have Content-Type: application/json and a body parseable as JSON.

**Validates: Requirements 10.1**

---

## Error Handling

### Error Response Schema

All error responses use a consistent JSON envelope:

```json
{
  "error": {
    "code": "PRODUCT_NOT_FOUND",
    "message": "Product with id '...' was not found.",
    "details": []
  }
}
```

For validation errors (400), `details` contains field-level errors:

```json
{
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Request validation failed.",
    "details": [
      { "field": "price", "message": "Price must be a non-negative number." }
    ]
  }
}
```

### HTTP Status Code Mapping

| Condition                                 | Status Code |
|-------------------------------------------|-------------|
| Successful creation                       | 201         |
| Successful read / update                  | 200         |
| Missing required field / invalid value    | 400         |
| Missing or invalid JWT                    | 401         |
| Insufficient role                         | 403         |
| Resource not found                        | 404         |
| Duplicate unique constraint (email)       | 409         |
| Payload exceeds 1MB                       | 413         |
| Out-of-stock / business rule violation    | 422         |
| Unhandled exception / DB failure          | 500         |

### Error Handling Rules

1. **No stack traces in responses**: The global error handler catches all unhandled exceptions and returns a generic 500 response. Stack traces are written to the server log only.
2. **Transactional rollback**: Any write operation that fails mid-transaction (checkout, order creation) must roll back all partial writes before returning an error response.
3. **Input validation before DB access**: Validate all request inputs at the handler layer before any database call is made, to avoid partial writes.
4. **404 vs 403 ordering**: When a request targets a resource by ID, check existence before checking ownership to prevent ID enumeration leaking resource existence.

---

## Testing Strategy

### Dual Testing Approach

Both unit tests and property-based tests are required and complementary:

- **Unit tests** target specific examples, integration points, and edge cases
- **Property-based tests** verify universal properties across many randomly generated inputs

### Unit Tests

Unit tests should cover:

- Specific success-path examples for each endpoint (register → login → make purchase)
- All error conditions (invalid inputs, missing fields, wrong role, expired tokens)
- Edge cases: empty cart checkout, zero-stock add-to-cart, DB transaction rollback
- JWT signing and verification logic
- Password hashing — verify hash ≠ plaintext and two users with same password have different hashes
- Soft-delete: deleted product does not appear in listing

Avoid writing unit tests for cases already comprehensively covered by property tests.

### Property-Based Tests

**Library selection by language:**
- TypeScript/JavaScript: `fast-check`
- Python: `hypothesis`
- Java/Kotlin: `jqwik`
- Go: `gopter`

**Configuration**: Each property test must run a minimum of **100 iterations**.

**Tagging format** (in test comment or description):

```
Feature: ecommerce-web-app, Property {N}: {property_text}
```

**Property test coverage:**

| Property | Test Description |
|----------|-----------------|
| P1 | For any valid (email, password), registration succeeds and user is findable |
| P2 | For any registered email, re-registration returns 409 |
| P3 | For any registered user, login returns JWT with correct userId and role |
| P4 | For any protected endpoint, invalid/expired token returns 401 |
| P5 | For any two users with same password, hashes differ from each other and from plaintext |
| P6 | For any product management endpoint, admin succeeds, customer gets 403, unauthenticated gets 401 |
| P7 | For any new registration, resulting role is "user" |
| P8 | For any catalog with active/inactive mix, listing returns only active |
| P9 | For any search term and product set, results match term case-insensitively |
| P10 | For any category and product set, filter returns only matching category |
| P11 | For any existing product, GET by ID returns all required fields |
| P12 | For any valid product payload, create then fetch returns same data |
| P13 | For any product and partial update, only specified fields change |
| P14 | For any invalid product creation input (missing or negative), returns 400 |
| P15 | For any user/product, add N times accumulates quantity; zero/delete removes item |
| P16 | For any non-empty cart, GET cart includes name, unit price, quantity, line total |
| P17 | For any sufficient-stock cart, checkout creates pending order, decrements stock, clears cart |
| P18 | For any customer's order list, only their orders returned, sorted desc by date |
| P19 | For any two customers, accessing the other's order returns 403 |
| P20 | For any multi-customer order set, admin list includes all orders with pagination |
| P21 | For any order and valid status, admin PATCH then GET reflects new status |
| P22 | For any invalid status string, admin PATCH returns 400 with valid status list |
| P23 | For any API endpoint and any input, response Content-Type is application/json |

### Test Data Generators

Property tests should use custom generators (arbitraries) for:

- `validEmail()` — generates structurally valid email addresses
- `validPassword()` — generates passwords meeting minimum requirements
- `productPayload()` — generates products with name, positive price, non-negative stockQty, category
- `partialProductUpdate()` — generates non-empty subsets of product fields
- `cartItem(productId)` — generates a cart line item with quantity ≥ 1
- `invalidStatusString()` — generates strings guaranteed not in the valid status enum

### Integration Testing

Integration tests (against a real or containerized database) should cover:

- Full registration → login → browse → add to cart → checkout → view order lifecycle
- Concurrent checkout with shared stock (two users checking out the same last-stock item simultaneously should result in exactly one 422 and one success)
- Database failover: simulate connection drop and verify graceful 500 response
