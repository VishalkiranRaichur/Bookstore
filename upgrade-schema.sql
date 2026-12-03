-- Run this ONCE if your bookstore database was created before the Role and
-- OrderStatus columns were added to schema.sql. Without these columns the app
-- fails with "Unknown column 'Role'" / "Unknown column 'OrderStatus'".
-- (Fresh setups don't need it: just run schema.sql and sample-data.sql.)
USE bookstore;

ALTER TABLE Customers
    ADD COLUMN Role VARCHAR(20) NOT NULL DEFAULT 'CUSTOMER' AFTER Password,
    ADD CONSTRAINT chk_customers_role CHECK (Role IN ('CUSTOMER', 'ADMIN'));

ALTER TABLE Orders
    ADD COLUMN OrderStatus VARCHAR(20) NOT NULL DEFAULT 'Pending' AFTER TotalAmount,
    ADD CONSTRAINT chk_orders_status CHECK (OrderStatus IN
        ('Pending', 'Processing', 'Shipped', 'Delivered', 'Cancelled'));

-- Demo admin account.
UPDATE Customers SET Role = 'ADMIN' WHERE Email = 'layla.reed@example.com';
