-- Online Bookstore final MySQL schema.
-- Run this file before sample-data.sql.
CREATE DATABASE IF NOT EXISTS bookstore
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE bookstore;

-- One author can be associated with many books.
CREATE TABLE IF NOT EXISTS Authors (
    AuthorID INT UNSIGNED NOT NULL AUTO_INCREMENT,
    AuthorName VARCHAR(150) NOT NULL,
    PRIMARY KEY (AuthorID),
    UNIQUE KEY uq_authors_name (AuthorName)
) ENGINE = InnoDB;

-- AuthorID enforces that every book refers to an existing author.
CREATE TABLE IF NOT EXISTS Books (
    BookID INT UNSIGNED NOT NULL AUTO_INCREMENT,
    Title VARCHAR(255) NOT NULL,
    Genre VARCHAR(100) NOT NULL,
    Price DECIMAL(10, 2) NOT NULL,
    AuthorID INT UNSIGNED NOT NULL,
    PRIMARY KEY (BookID),
    KEY idx_books_title (Title),
    KEY idx_books_genre (Genre),
    KEY idx_books_author (AuthorID),
    CONSTRAINT chk_books_price_nonnegative CHECK (Price >= 0),
    CONSTRAINT fk_books_author
        FOREIGN KEY (AuthorID) REFERENCES Authors (AuthorID)
        ON UPDATE CASCADE
        ON DELETE RESTRICT
) ENGINE = InnoDB;

-- Email is unique because it is the login identifier used by Database.java.
-- Role is CUSTOMER for shoppers and ADMIN for staff who can use the Admin tab.
CREATE TABLE IF NOT EXISTS Customers (
    CustomerID INT UNSIGNED NOT NULL AUTO_INCREMENT,
    CustomerName VARCHAR(150) NOT NULL,
    Email VARCHAR(254) NOT NULL,
    Password VARCHAR(97) NOT NULL,
    Role VARCHAR(20) NOT NULL DEFAULT 'CUSTOMER',
    PRIMARY KEY (CustomerID),
    UNIQUE KEY uq_customers_email (Email),
    CONSTRAINT chk_customers_role CHECK (Role IN ('CUSTOMER', 'ADMIN'))
) ENGINE = InnoDB;

-- Each order belongs to exactly one customer; TotalAmount is retained as the
-- order header amount while queries.sql also demonstrates recalculation.
-- OrderStatus is updated by admins from the Admin tab.
CREATE TABLE IF NOT EXISTS Orders (
    OrderID INT UNSIGNED NOT NULL AUTO_INCREMENT,
    CustomerID INT UNSIGNED NOT NULL,
    OrderDate DATE NOT NULL,
    TotalAmount DECIMAL(10, 2) NOT NULL,
    OrderStatus VARCHAR(20) NOT NULL DEFAULT 'Pending',
    PRIMARY KEY (OrderID),
    KEY idx_orders_customer_date (CustomerID, OrderDate),
    CONSTRAINT chk_orders_total_nonnegative CHECK (TotalAmount >= 0),
    CONSTRAINT chk_orders_status CHECK (OrderStatus IN
        ('Pending', 'Processing', 'Shipped', 'Delivered', 'Cancelled')),
    CONSTRAINT fk_orders_customer
        FOREIGN KEY (CustomerID) REFERENCES Customers (CustomerID)
        ON UPDATE CASCADE
        ON DELETE RESTRICT
) ENGINE = InnoDB;

-- OrderItems is the order-detail/junction table. The composite key prevents
-- the same book from appearing twice in one order. Price is the price snapshot
-- charged at purchase time, rather than the book's current catalog price.
CREATE TABLE IF NOT EXISTS OrderItems (
    OrderID INT UNSIGNED NOT NULL,
    BookID INT UNSIGNED NOT NULL,
    Quantity INT UNSIGNED NOT NULL,
    Price DECIMAL(10, 2) NOT NULL,
    PRIMARY KEY (OrderID, BookID),
    KEY idx_order_items_book (BookID),
    CONSTRAINT chk_order_items_quantity_positive CHECK (Quantity > 0),
    CONSTRAINT chk_order_items_price_nonnegative CHECK (Price >= 0),
    CONSTRAINT fk_order_items_order
        FOREIGN KEY (OrderID) REFERENCES Orders (OrderID)
        ON UPDATE CASCADE
        ON DELETE CASCADE,
    CONSTRAINT fk_order_items_book
        FOREIGN KEY (BookID) REFERENCES Books (BookID)
        ON UPDATE CASCADE
        ON DELETE RESTRICT
) ENGINE = InnoDB;

-- A customer may review a book once; a book may have many customer reviews.
CREATE TABLE IF NOT EXISTS Reviews (
    ReviewID INT UNSIGNED NOT NULL AUTO_INCREMENT,
    CustomerID INT UNSIGNED NOT NULL,
    BookID INT UNSIGNED NOT NULL,
    Rating TINYINT UNSIGNED NOT NULL,
    ReviewText TEXT NOT NULL,
    PRIMARY KEY (ReviewID),
    UNIQUE KEY uq_reviews_customer_book (CustomerID, BookID),
    KEY idx_reviews_book (BookID),
    CONSTRAINT chk_reviews_rating CHECK (Rating BETWEEN 1 AND 5),
    CONSTRAINT fk_reviews_customer
        FOREIGN KEY (CustomerID) REFERENCES Customers (CustomerID)
        ON UPDATE CASCADE
        ON DELETE CASCADE,
    CONSTRAINT fk_reviews_book
        FOREIGN KEY (BookID) REFERENCES Books (BookID)
        ON UPDATE CASCADE
        ON DELETE CASCADE
) ENGINE = InnoDB;
