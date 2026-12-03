-- Online Bookstore query reference.
-- These examples use MySQL session variables so they can be run directly in
-- MySQL Workbench. Replace the example values as needed.

-- 1. Search books by title, author name, or genre.
SET @keyword = 'mystery';
SELECT b.BookID, b.Title, a.AuthorName, b.Genre, b.Price
FROM Books AS b
JOIN Authors AS a ON a.AuthorID = b.AuthorID
WHERE b.Title LIKE CONCAT('%', @keyword, '%')
   OR a.AuthorName LIKE CONCAT('%', @keyword, '%')
   OR b.Genre LIKE CONCAT('%', @keyword, '%')
ORDER BY b.Title;

-- 2. View a customer's order history, newest orders first.
SET @customer_id = 1;
SELECT o.OrderID, o.OrderDate, o.TotalAmount,
       COALESCE(SUM(oi.Quantity), 0) AS ItemCount
FROM Orders AS o
LEFT JOIN OrderItems AS oi ON oi.OrderID = o.OrderID
WHERE o.CustomerID = @customer_id
GROUP BY o.OrderID, o.OrderDate, o.TotalAmount
ORDER BY o.OrderDate DESC, o.OrderID DESC;

-- 3. View the books and line details in one order.
SET @order_id = 1;
SELECT oi.OrderID, oi.BookID, b.Title, oi.Quantity, oi.Price,
       oi.Quantity * oi.Price AS LineTotal
FROM OrderItems AS oi
JOIN Books AS b ON b.BookID = oi.BookID
WHERE oi.OrderID = @order_id
ORDER BY b.Title;

-- 4. Calculate an order total from its detail rows.
SET @order_id = 1;
SELECT oi.OrderID, COALESCE(SUM(oi.Quantity * oi.Price), 0.00) AS CalculatedTotal
FROM OrderItems AS oi
WHERE oi.OrderID = @order_id
GROUP BY oi.OrderID;

-- 5. View all reviews for a book, including the reviewer's name.
SET @book_id = 1;
SELECT r.ReviewID, r.Rating, r.ReviewText, c.CustomerID, c.CustomerName
FROM Reviews AS r
JOIN Customers AS c ON c.CustomerID = r.CustomerID
WHERE r.BookID = @book_id
ORDER BY r.ReviewID DESC;

-- 6. Calculate the average rating for one book.
SET @book_id = 1;
SELECT b.BookID, b.Title, COUNT(r.ReviewID) AS ReviewCount,
       COALESCE(AVG(r.Rating), 0.00) AS AverageRating
FROM Books AS b
LEFT JOIN Reviews AS r ON r.BookID = b.BookID
WHERE b.BookID = @book_id
GROUP BY b.BookID, b.Title;

-- ---------------------------------------------------------------------------
-- Accounts, orders, reviews, and admin queries used by Database.java.
-- ---------------------------------------------------------------------------

-- 7. Check whether a signed-in customer is an administrator.
SET @customer_id = 1;
SELECT Role FROM Customers WHERE CustomerID = @customer_id;

-- 8. Order history including each order's status.
SELECT o.OrderID, o.OrderDate, o.OrderStatus, o.TotalAmount,
       COALESCE(SUM(oi.Quantity), 0) AS ItemCount
FROM Orders AS o
LEFT JOIN OrderItems AS oi ON oi.OrderID = o.OrderID
WHERE o.CustomerID = @customer_id
GROUP BY o.OrderID, o.OrderDate, o.OrderStatus, o.TotalAmount
ORDER BY o.OrderDate DESC, o.OrderID DESC;

-- 9. Place an order as one transaction. The current price is copied into
--    OrderItems so later price changes don't change past orders.
SET @book_id = 6;
SET @quantity = 2;
START TRANSACTION;
SELECT Price INTO @price FROM Books WHERE BookID = @book_id FOR UPDATE;
INSERT INTO Orders (CustomerID, OrderDate, TotalAmount, OrderStatus)
VALUES (@customer_id, CURRENT_DATE, @price * @quantity, 'Pending');
SET @order_id = LAST_INSERT_ID();
INSERT INTO OrderItems (OrderID, BookID, Quantity, Price)
VALUES (@order_id, @book_id, @quantity, @price);
COMMIT;

-- 10. Write a review (UNIQUE (CustomerID, BookID) allows one per book).
INSERT INTO Reviews (CustomerID, BookID, Rating, ReviewText)
VALUES (@customer_id, 4, 5, 'A classic everyone should read.');

-- 11. Admin: add, edit, and delete a book.
INSERT INTO Books (Title, Genre, Price, AuthorID) VALUES ('Emma', 'Fiction', 11.99, 1);
SET @new_book = LAST_INSERT_ID();
UPDATE Books SET Price = 10.99 WHERE BookID = @new_book;
DELETE FROM Books WHERE BookID = @new_book;
-- Books that appear in OrderItems can't be deleted (ON DELETE RESTRICT).

-- 12. Admin: update an order's status.
UPDATE Orders SET OrderStatus = 'Shipped' WHERE OrderID = @order_id;

-- 13. Admin report: number of orders and revenue for each status.
SELECT OrderStatus, COUNT(*) AS Orders, SUM(TotalAmount) AS Revenue
FROM Orders
GROUP BY OrderStatus
ORDER BY Orders DESC;
