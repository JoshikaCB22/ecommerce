# Implementation Plan: E-Commerce Web Application

## Overview

Implement a layered Java REST API (Spring Boot) with four modules — Auth, Catalog, Cart, Orders — backed by a relational or document database via JPA/Hibernate. Property-based tests use jqwik (100 iterations minimum per property).

## Tasks

- [-] 1. Project setup and shared infrastructure
  - Initialize a Spring Boot project with dependencies: Spring Web, Spring Data JPA, Spring Security, jjwt, jqwik, bcrypt (Spring Security Crypto)
  - Configure datasource to read `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` from environment variables
  - Implement global exception handler (`@ControllerAdvice`) returning the standard JSON error envelope `{ error: { code, message, details } }`
  - Enforce 1 MB request body size limit and return 413 on violation
  - Log DB connection failure at startup and exit with non-zero code if unreachable
  - Write a request logger filter and wire body parser / CORS middleware
  - _Requirements: 9.2, 9.3, 10.1, 10.2, 10.3, 10.4_

- [ ] 2. Data models and database schema
  - [ ] 2.1 Define JPA entities: `User`, `Product`, `CartItem`, `Order`, `OrderItem`
    - Include all fields from the data model tables (UUID PKs, enums, timestamps, `isActive` flag)
    - For `Order.status` use a Java enum: `PENDING`, `PROCESSING`, `SHIPPED`, `DELIVERED`, `CANCELLED`
    - Annotate indexes on `User.email`, `Product.name`, `Product.description`, `Product.category`, `CartItem.userId`, `Order.userId`, `Order.createdAt`
    - _Requirements: 9.1_
  - [ ] 2.2 Create Spring Data JPA repositories: `UserRepository`, `ProductRepository`, `CartItemRepository`, `OrderRepository`, `OrderItemRepository`
    - Add query methods needed for search, category filter, pagination, and owner-scoped lookups
    - _Requirements: 3.1, 3.2, 3.3, 7.1, 8.1_

- [ ] 3. Auth module
  - [ ] 3.1 Implement `AuthService`: `register(email, password)` and `login(email, password)`
    - Hash passwords with `BCryptPasswordEncoder` (per-user salt embedded)
    - On duplicate email throw a mapped 409 exception
    - Sign JWT with `userId` and `role` claims; set appropriate expiry
    - Assign role `"user"` to all new registrations
    - _Requirements: 1.1, 1.2, 1.3, 1.5, 2.4_
  - [ ]* 3.2 Write property test for registration creates a retrievable user (Property 1)
    - **Property 1: Registration creates a retrievable user**
    - Generate random valid (email, password) pairs using jqwik `@ForAll` + custom `Arbitraries`
    - Verify 2xx response and user findable by email afterward
    - **Validates: Requirements 1.1**
  - [ ]* 3.3 Write property test for duplicate email rejection (Property 2)
    - **Property 2: Duplicate email registration is rejected**
    - Register same email twice, assert second attempt returns 409 and no duplicate row exists
    - **Validates: Requirements 1.2**
  - [ ]* 3.4 Write property test for login JWT round-trip (Property 3)
    - **Property 3: Login round-trip returns valid JWT with correct claims**
    - For any registered (email, password), decode returned JWT and assert `userId` and `role` match
    - **Validates: Requirements 1.3**
  - [ ]* 3.5 Write property test for invalid/expired token rejection on all protected endpoints (Property 4)
    - **Property 4: Invalid or expired tokens are rejected on all protected endpoints**
    - Generate malformed, tampered, and expired tokens; assert every protected endpoint returns 401
    - **Validates: Requirements 1.4**
  - [ ]* 3.6 Write property test for password never stored in plaintext (Property 5)
    - **Property 5: Passwords are never stored in plaintext**
    - For any two users sharing the same password, assert `passwordHash` values differ from each other and from the plaintext
    - **Validates: Requirements 1.5**
  - [ ]* 3.7 Write property test for newly registered users default to "user" role (Property 7)
    - **Property 7: Newly registered users default to the "user" role**
    - For any new registration, assert stored role equals `"user"`
    - **Validates: Requirements 2.4**
  - [ ] 3.8 Implement `authenticate` filter and `requireRole` middleware
    - `authenticate`: parse Bearer JWT, attach `UserPrincipal` to security context; return 401 on failure
    - `requireRole`: compare principal role; return 403 on mismatch
    - _Requirements: 1.4, 2.1, 2.2, 2.3_
  - [ ]* 3.9 Write property test for RBAC enforcement across roles and endpoints (Property 6)
    - **Property 6: RBAC is consistently enforced across roles and endpoints**
    - For each product management endpoint: admin gets non-401/403, customer gets 403, no token gets 401
    - **Validates: Requirements 2.1, 2.2, 2.3**
  - [ ] 3.10 Expose `POST /api/auth/register` and `POST /api/auth/login` controllers
    - _Requirements: 1.1, 1.2, 1.3_

- [ ] 4. Checkpoint — Ensure all auth tests pass
  - Run `./mvnw test -Dtest="*Auth*,*Rbac*"`. Ensure all tests pass, ask the user if questions arise.

- [ ] 5. Catalog module
  - [ ] 5.1 Implement `CatalogService`: `listProducts`, `getProduct`, `createProduct`, `updateProduct`, `deleteProduct`
    - `listProducts`: filter by `isActive=true`; support `search` (case-insensitive name/description LIKE), `category`, `page`, `limit`
    - `getProduct`: return 404 if not found or inactive
    - `deleteProduct`: set `isActive=false` (soft delete)
    - Validate on create: `name`, `price`, `stockQty` required; price ≥ 0; stockQty ≥ 0 — return 400 with field details on violation
    - _Requirements: 3.1, 3.2, 3.3, 3.4, 3.5, 4.1, 4.2, 4.3, 4.4, 4.5_
  - [ ]* 5.2 Write property test for product list returns only active products (Property 8)
    - **Property 8: Product list only returns active products**
    - Seed active and inactive products, assert listing returns only active ones and pagination totals match
    - **Validates: Requirements 3.1, 4.3**
  - [ ]* 5.3 Write property test for case-insensitive search correctness (Property 9)
    - **Property 9: Search returns all and only matching products (case-insensitive)**
    - For any search term and product set, assert results are exactly those matching name or description
    - **Validates: Requirements 3.2**
  - [ ]* 5.4 Write property test for category filter correctness (Property 10)
    - **Property 10: Category filter returns only products in that category**
    - For any category, assert every returned product belongs to that category
    - **Validates: Requirements 3.3**
  - [ ]* 5.5 Write property test for product fetch by ID returns all required fields (Property 11)
    - **Property 11: Product fetch by ID returns all required fields**
    - For any existing product, assert response includes `name`, `description`, `price`, `stockQty`, `category`
    - **Validates: Requirements 3.4**
  - [ ]* 5.6 Write property test for product creation round-trip (Property 12)
    - **Property 12: Product creation is a round-trip**
    - For any valid product payload, assert POST response contains an ID and subsequent GET returns same fields
    - **Validates: Requirements 4.1**
  - [ ]* 5.7 Write property test for partial update only modifies provided fields (Property 13)
    - **Property 13: Partial update only modifies provided fields**
    - For any product and non-empty field subset, assert PATCH changes only those fields
    - **Validates: Requirements 4.2**
  - [ ]* 5.8 Write property test for invalid product creation inputs are rejected (Property 14)
    - **Property 14: Invalid product creation inputs are rejected with 400**
    - Generate payloads missing required fields or with negative price/stockQty; assert 400 and no DB row created
    - **Validates: Requirements 4.4, 4.5**
  - [ ] 5.9 Expose catalog REST controllers
    - `GET /api/products`, `GET /api/products/:id` (public)
    - `POST /api/products`, `PATCH /api/products/:id`, `DELETE /api/products/:id` (admin only via `requireRole`)
    - _Requirements: 3.1–3.5, 4.1–4.5, 2.1, 2.2_

- [ ] 6. Checkpoint — Ensure all catalog tests pass
  - Run `./mvnw test -Dtest="*Catalog*,*Product*"`. Ensure all tests pass, ask the user if questions arise.

- [ ] 7. Cart module
  - [ ] 7.1 Implement `CartService`: `getCart`, `addItem`, `updateItem`, `removeItem`, `clearCart`
    - `addItem`: if item exists increment quantity; if product `stockQty = 0` throw 422
    - `updateItem`: if new quantity = 0 remove item; otherwise update
    - `removeItem`: delete the line item
    - `getCart`: compute `lineTotal = unitPrice × quantity` for each item
    - _Requirements: 5.1, 5.2, 5.3, 5.4, 5.5_
  - [ ]* 7.2 Write property test for cart add idempotency and quantity accumulation (Property 15)
    - **Property 15: Adding an item to the cart is idempotent with quantity accumulation**
    - For any user/product, add N times with quantity Q, assert total quantity = N×Q; zero or delete leaves item absent
    - **Validates: Requirements 5.1, 5.2, 5.3**
  - [ ]* 7.3 Write property test for cart contents include all required display fields (Property 16)
    - **Property 16: Cart contents include all required display fields**
    - For any non-empty cart, assert each line item includes `productName`, `unitPrice`, `quantity`, `lineTotal`
    - **Validates: Requirements 5.4**
  - [ ] 7.4 Expose cart REST controllers (customer-only via `requireRole`)
    - `GET /api/cart`, `POST /api/cart/items`, `PATCH /api/cart/items/:productId`, `DELETE /api/cart/items/:productId`
    - _Requirements: 5.1–5.5_

- [ ] 8. Order module
  - [ ] 8.1 Implement `OrderService.checkout(userId)`
    - Within a `@Transactional` block: validate cart non-empty (400), check each item stock (422 if insufficient), create `Order` with status `PENDING`, create `OrderItem` snapshots (name, unitPrice), decrement `Product.stockQty`, call `CartService.clearCart`
    - On any DB write failure, rollback and return 500
    - _Requirements: 6.1, 6.2, 6.3, 6.4, 6.5, 9.4_
  - [ ]* 8.2 Write property test for checkout atomicity (Property 17)
    - **Property 17: Checkout atomicity — order created, stock decremented, cart cleared**
    - For any sufficient-stock cart, assert all three side effects occur atomically on success
    - **Validates: Requirements 6.1, 6.2, 6.3**
  - [ ] 8.3 Implement `OrderService.getOrdersForCustomer(userId)` and `OrderService.getOrder(orderId, requestingUserId)`
    - `getOrdersForCustomer`: return only that user's orders sorted by `createdAt` DESC
    - `getOrder`: check existence (404), then ownership (403); return with line items, total, status, timestamp
    - _Requirements: 7.1, 7.2, 7.3_
  - [ ]* 8.4 Write property test for customer order list is owner-scoped and sorted desc (Property 18)
    - **Property 18: Customer order list is owner-scoped and sorted by date descending**
    - For any customer with orders, assert no other customer's orders appear and list is sorted descending
    - **Validates: Requirements 7.1**
  - [ ]* 8.5 Write property test for cross-customer order access is forbidden (Property 19)
    - **Property 19: Cross-customer order access is forbidden**
    - For any two distinct customers A and B, assert A requesting B's order returns 403
    - **Validates: Requirements 7.3**
  - [ ] 8.6 Implement `OrderService.getAllOrders(pagination)` and `OrderService.updateOrderStatus(orderId, status)`
    - `getAllOrders`: paginated, spans all customers
    - `updateOrderStatus`: validate status is a member of the enum (400 with valid values list on failure); persist and return updated order
    - _Requirements: 8.1, 8.2, 8.3_
  - [ ]* 8.7 Write property test for admin order list spans all customers with pagination (Property 20)
    - **Property 20: Admin order list is paginated and spans all customers**
    - For any set of multi-customer orders, assert admin list contains all orders with pagination metadata
    - **Validates: Requirements 8.1**
  - [ ]* 8.8 Write property test for order status update round-trip (Property 21)
    - **Property 21: Order status update is a round-trip**
    - For any existing order and valid status, PATCH then GET should reflect new status
    - **Validates: Requirements 8.2**
  - [ ]* 8.9 Write property test for invalid order status values are rejected (Property 22)
    - **Property 22: Invalid order status values are rejected with 400**
    - Generate strings not in the valid status enum; assert 400 and response body contains valid status list
    - Use `invalidStatusString()` arbitrary (strings guaranteed outside enum values)
    - **Validates: Requirements 8.3**
  - [ ] 8.10 Expose order REST controllers
    - `POST /api/orders`, `GET /api/orders`, `GET /api/orders/:id` (customer)
    - `GET /api/admin/orders`, `PATCH /api/admin/orders/:id` (admin)
    - _Requirements: 6.1–6.5, 7.1–7.3, 8.1–8.3_

- [ ] 9. Checkpoint — Ensure all order and cart tests pass
  - Run `./mvnw test -Dtest="*Cart*,*Order*"`. Ensure all tests pass, ask the user if questions arise.

- [ ] 10. Cross-cutting property tests
  - [ ]* 10.1 Write property test for all API responses are JSON (Property 23)
    - **Property 23: All API responses are JSON**
    - For any endpoint and any input (valid or invalid), assert `Content-Type: application/json` and body is parseable as JSON
    - **Validates: Requirements 10.1**

- [ ] 11. Integration wiring and end-to-end validation
  - [ ] 11.1 Wire all modules into the Spring Boot application context
    - Confirm bean registration order, datasource initialization, and security filter chain ordering
    - _Requirements: 9.1, 9.2_
  - [ ]* 11.2 Write integration test for full purchase lifecycle
    - Register → login → browse catalog → add to cart → checkout → view order
    - Use `@SpringBootTest` with a containerized DB (Testcontainers)
    - _Requirements: 1.1, 1.3, 3.1, 5.1, 6.1, 7.2_
  - [ ]* 11.3 Write integration test for concurrent checkout with shared stock
    - Two threads simultaneously checking out the same last-stock item; assert exactly one 422 and one success
    - _Requirements: 6.4_

- [ ] 12. Final checkpoint — Ensure all tests pass
  - Run `./mvnw test`. Ensure all tests pass, ask the user if questions arise.

## Notes

- Tasks marked with `*` are optional and can be skipped for a faster MVP
- Each property test must run a minimum of 100 jqwik iterations (`@Property(tries = 100)`)
- Tag each property test with `@Label("Feature: ecommerce-web-app, Property N: ...")`
- Checkpoints use `./mvnw test` (single execution, not watch mode)
- Soft delete on products preserves referential integrity in `OrderItem` snapshots
- Transactional checkout (`@Transactional`) prevents overselling under concurrency
