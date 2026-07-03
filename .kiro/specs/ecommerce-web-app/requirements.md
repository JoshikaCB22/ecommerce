# Requirements Document

## Introduction

This document defines the requirements for a full-stack e-commerce web application. The system enables customers to browse products, manage a shopping cart, and complete purchases. Administrators manage the product catalog and monitor orders. The application includes user authentication with role-based access control and a RESTful backend API backed by a relational or document database.

## Glossary

- **System**: The e-commerce web application as a whole
- **Catalog**: The collection of all available products displayed to users
- **Product**: An item available for purchase, with attributes such as name, description, price, stock quantity, and category
- **Cart**: A temporary session-scoped or user-scoped collection of products a customer intends to purchase
- **Order**: A confirmed purchase record containing line items, pricing, status, and customer details
- **Customer**: An authenticated user with the "user" role who can browse, shop, and track orders
- **Admin**: An authenticated user with the "admin" role who manages products and views all orders
- **Auth_Service**: The component responsible for user registration, login, and token issuance
- **Catalog_Service**: The component responsible for product listing, search, and filtering
- **Cart_Service**: The component responsible for managing cart state
- **Order_Service**: The component responsible for checkout, order creation, and order status management
- **API**: The RESTful HTTP backend that exposes endpoints consumed by the frontend
- **Database**: The persistent storage layer (MySQL, PostgreSQL, or MongoDB)
- **JWT**: JSON Web Token used for stateless authentication

---

## Requirements

### Requirement 1: User Registration and Login

**User Story:** As a visitor, I want to register and log in, so that I can access personalized features like cart and order history.

#### Acceptance Criteria

1. WHEN a visitor submits a registration form with a valid email and password, THE Auth_Service SHALL create a new Customer account and return a success response.
2. WHEN a visitor submits a registration form with an email that already exists, THE Auth_Service SHALL return a 409 Conflict error with a descriptive message.
3. WHEN a registered user submits valid credentials, THE Auth_Service SHALL return a signed JWT with the user's ID and role.
4. WHEN a request is received with an invalid or expired JWT, THE API SHALL return a 401 Unauthorized response.
5. THE Auth_Service SHALL store passwords using a cryptographic hashing algorithm with a per-user salt.

---

### Requirement 2: Role-Based Access Control

**User Story:** As a system owner, I want role-based access control, so that Admins and Customers can only perform actions appropriate to their role.

#### Acceptance Criteria

1. WHEN an authenticated Admin sends a request to a product management endpoint, THE API SHALL process the request.
2. WHEN an authenticated Customer sends a request to a product management endpoint, THE API SHALL return a 403 Forbidden response.
3. WHEN an unauthenticated user sends a request to a protected endpoint, THE API SHALL return a 401 Unauthorized response.
4. THE Auth_Service SHALL assign the "user" role to all newly registered accounts by default.

---

### Requirement 3: Product Catalog

**User Story:** As a Customer, I want to browse and search the product catalog, so that I can find products I want to buy.

#### Acceptance Criteria

1. THE Catalog_Service SHALL expose an endpoint that returns a paginated list of active products.
2. WHEN a Customer provides a search term, THE Catalog_Service SHALL return all products whose name or description contains the search term (case-insensitive).
3. WHEN a Customer provides a category filter, THE Catalog_Service SHALL return only products belonging to that category.
4. WHEN a Customer requests a product by ID, THE Catalog_Service SHALL return the product's name, description, price, stock quantity, and category.
5. IF a product ID does not exist in the Database, THEN THE Catalog_Service SHALL return a 404 Not Found response.

---

### Requirement 4: Product Management (Admin)

**User Story:** As an Admin, I want to create, update, and remove products, so that I can keep the catalog current.

#### Acceptance Criteria

1. WHEN an Admin submits a valid product creation request, THE Catalog_Service SHALL persist the product to the Database and return the created product with its assigned ID.
2. WHEN an Admin submits a product update request, THE Catalog_Service SHALL update only the fields provided and return the updated product.
3. WHEN an Admin submits a delete request for an existing product, THE Catalog_Service SHALL mark the product as inactive in the Database.
4. IF a product creation request is missing required fields (name, price, or stock quantity), THEN THE Catalog_Service SHALL return a 400 Bad Request response with field-level error details.
5. IF a product price or stock quantity is a negative number, THEN THE Catalog_Service SHALL return a 400 Bad Request response.

---

### Requirement 5: Shopping Cart

**User Story:** As a Customer, I want to add and manage items in my cart, so that I can prepare my purchase before checkout.

#### Acceptance Criteria

1. WHEN an authenticated Customer adds a product to the Cart, THE Cart_Service SHALL add the item or increment its quantity if already present.
2. WHEN an authenticated Customer removes an item from the Cart, THE Cart_Service SHALL remove that line item entirely.
3. WHEN an authenticated Customer updates the quantity of a cart item to zero, THE Cart_Service SHALL remove that line item.
4. WHILE a Customer has items in the Cart, THE Cart_Service SHALL return the current cart contents including product name, unit price, quantity, and line total.
5. IF a Customer attempts to add a product with zero stock to the Cart, THEN THE Cart_Service SHALL return a 422 Unprocessable Entity response.

---

### Requirement 6: Checkout and Order Creation

**User Story:** As a Customer, I want to check out my cart, so that I can place an order and receive a confirmation.

#### Acceptance Criteria

1. WHEN an authenticated Customer initiates checkout with a non-empty cart, THE Order_Service SHALL create an Order record with status "pending" and return the order ID.
2. WHEN an Order is created, THE Order_Service SHALL decrement the stock quantity of each ordered product in the Database.
3. WHEN an Order is created, THE Cart_Service SHALL clear the Customer's cart.
4. IF a product in the cart has insufficient stock at checkout time, THEN THE Order_Service SHALL return a 422 Unprocessable Entity response and leave the cart unchanged.
5. IF the cart is empty at checkout time, THEN THE Order_Service SHALL return a 400 Bad Request response.

---

### Requirement 7: Order Tracking

**User Story:** As a Customer, I want to view my order history and status, so that I can track my purchases.

#### Acceptance Criteria

1. WHEN an authenticated Customer requests their order list, THE Order_Service SHALL return all Orders associated with that Customer, sorted by creation date descending.
2. WHEN an authenticated Customer requests a specific order by ID, THE Order_Service SHALL return the order's line items, total price, status, and creation timestamp.
3. IF a Customer requests an Order that belongs to a different Customer, THEN THE Order_Service SHALL return a 403 Forbidden response.

---

### Requirement 8: Order Management (Admin)

**User Story:** As an Admin, I want to view and update all orders, so that I can manage fulfillment and resolve issues.

#### Acceptance Criteria

1. WHEN an authenticated Admin requests the order list, THE Order_Service SHALL return all Orders across all Customers, with pagination support.
2. WHEN an authenticated Admin updates an Order's status, THE Order_Service SHALL persist the new status and return the updated Order.
3. IF an Admin submits an invalid order status value, THEN THE Order_Service SHALL return a 400 Bad Request response with the list of valid status values.

---

### Requirement 9: Database Integration

**User Story:** As a developer, I want the application to support MySQL, PostgreSQL, or MongoDB, so that the team can choose the database that fits their infrastructure.

#### Acceptance Criteria

1. THE System SHALL persist all product, order, user, and cart data to the configured Database.
2. THE System SHALL read Database connection parameters (host, port, credentials, database name) from environment variables.
3. IF the Database is unreachable at startup, THEN THE System SHALL log a descriptive error message and terminate with a non-zero exit code.
4. IF a Database write operation fails during order creation, THEN THE Order_Service SHALL roll back all changes made within that transaction and return a 500 Internal Server Error.

---

### Requirement 10: API Design and Error Handling

**User Story:** As a frontend developer, I want consistent, well-structured API responses, so that I can build a reliable UI against the backend.

#### Acceptance Criteria

1. THE API SHALL respond to all requests with a JSON body.
2. THE API SHALL include an HTTP status code consistent with the outcome of each operation.
3. IF an unhandled exception occurs, THEN THE API SHALL return a 500 Internal Server Error response without exposing internal stack traces to the client.
4. THE API SHALL enforce a maximum request body size of 1MB and return a 413 Payload Too Large response when exceeded.
