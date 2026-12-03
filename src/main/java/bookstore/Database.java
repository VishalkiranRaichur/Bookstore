package bookstore;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.HexFormat;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

final class Database {
    Connection connect() throws SQLException {
        String url = System.getenv().getOrDefault("BOOKSTORE_DB_URL", "jdbc:mysql://localhost:3306/bookstore");
        String user = System.getenv().getOrDefault("BOOKSTORE_DB_USER", "root");
        String password = System.getenv().getOrDefault("BOOKSTORE_DB_PASSWORD", "");
        return DriverManager.getConnection(url, user, password);
    }

    int login(String email, char[] password) throws SQLException {
        String sql = "SELECT CustomerID, Email, Password FROM Customers";
        try (
                Connection connection = connect();
                Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery(sql)) {
            while (rows.next()) {
                if (email.trim().equalsIgnoreCase(rows.getString("Email"))
                        && matches(password, rows.getString("Password"))) {
                    return rows.getInt("CustomerID");
                }
            }
        }
        return 0;

    }

    int register(String customerName, String email, char[] password) throws SQLException {
        String name = customerName == null ? "" : customerName.trim();
        String address = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (name.isBlank() || address.isBlank())
            throw new SQLException("Name and email are required.");
        if (password == null || password.length < 6)
            throw new SQLException("Password must contain at least 6 characters.");

        String sql = "INSERT INTO Customers (CustomerName, Email, Password) VALUES (?, ?, ?)";
        try (Connection connection = connect();
                PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setString(2, address);
            statement.setString(3, hashPassword(password));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
            }
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new SQLException("That email is already registered.", e);
        }
        throw new SQLException("Account could not be created.");
    }

    boolean isAdmin(int customerId) throws SQLException {
        String sql = "SELECT Role FROM Customers WHERE CustomerID = ?";
        try (Connection connection = connect();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() && "ADMIN".equalsIgnoreCase(rows.getString("Role"));
            }
        }
    }

    // Stored password: random salt and PBKDF2 hash, both written as hex.
    static boolean matches(char[] password, String stored) throws SQLException {
        if (stored == null || !stored.matches("[0-9a-f]{32}:[0-9a-f]{64}"))
            return false;
        HexFormat hex = HexFormat.of();
        String[] parts = stored.split(":");
        PBEKeySpec spec = new PBEKeySpec(password, hex.parseHex(parts[0]), 600_000, 256);
        try {
            byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
            return MessageDigest.isEqual(hash, hex.parseHex(parts[1]));
        } catch (GeneralSecurityException e) {
            throw new SQLException("Password verification unavailable.", e);
        } finally {
            spec.clearPassword();
        }
    }

    private static String hashPassword(char[] password) throws SQLException {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        PBEKeySpec spec = new PBEKeySpec(password, salt, 600_000, 256);
        try {
            byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
            HexFormat hex = HexFormat.of();
            return hex.formatHex(salt) + ":" + hex.formatHex(hash);
        } catch (GeneralSecurityException e) {
            throw new SQLException("Password hashing unavailable.", e);
        } finally {
            spec.clearPassword();
        }
    }

    String search(String keyword) throws SQLException {
        String sql = """
                SELECT b.BookID, b.Title, a.AuthorName, b.Genre, b.Price
                FROM Books b INNER JOIN Authors a ON b.AuthorID = a.AuthorID
                WHERE LOWER(b.Title) LIKE CONCAT('%', ?, '%')
                   OR LOWER(a.AuthorName) LIKE CONCAT('%', ?, '%')
                   OR LOWER(b.Genre) LIKE CONCAT('%', ?, '%')
                ORDER BY b.Title
                """;
        String term = keyword.trim().toLowerCase(Locale.ROOT);
        StringBuilder books = new StringBuilder();
        try (Connection connection = connect();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, term);
            statement.setString(2, term);
            statement.setString(3, term);
            try (ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                int bookId = rows.getInt("BookID");
                String title = rows.getString("Title");
                String author = rows.getString("AuthorName");
                String genre = rows.getString("Genre");
                books.append(bookId).append(" | ").append(title).append(" | ").append(author).append(" | ")
                        .append(genre).append(" | $").append(rows.getString("Price")).append("\n");
            }
            }
        }
        return books.length() == 0 ? "No books found." : books.toString();
    }

    String orderHistory(int customerId) throws SQLException {
        String sql = """
                SELECT o.OrderID, o.OrderDate, o.OrderStatus, o.TotalAmount,
                       COALESCE(SUM(oi.Quantity), 0) AS ItemCount
                FROM Orders o
                LEFT JOIN OrderItems oi ON oi.OrderID = o.OrderID
                WHERE o.CustomerID = ?
                GROUP BY o.OrderID, o.OrderDate, o.OrderStatus, o.TotalAmount
                ORDER BY o.OrderDate DESC, o.OrderID DESC
                """;
        StringBuilder output = new StringBuilder();
        try (Connection connection = connect();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    output.append("Order ").append(rows.getInt("OrderID"))
                            .append(" | ").append(rows.getDate("OrderDate"))
                            .append(" | ").append(rows.getString("OrderStatus"))
                            .append(" | ").append(rows.getInt("ItemCount")).append(" item(s)")
                            .append(" | $").append(rows.getBigDecimal("TotalAmount")).append("\n");
                }
            }
        }
        return output.length() == 0 ? "No orders found." : output.toString();
    }

    int placeOrder(int customerId, int bookId, int quantity) throws SQLException {
        if (quantity <= 0) throw new SQLException("Quantity must be greater than zero.");
        try (Connection connection = connect()) {
            connection.setAutoCommit(false);
            try {
                BigDecimal price;
                String bookSql = "SELECT Price FROM Books WHERE BookID = ? FOR UPDATE";
                try (PreparedStatement statement = connection.prepareStatement(bookSql)) {
                    statement.setInt(1, bookId);
                    try (ResultSet rows = statement.executeQuery()) {
                        if (!rows.next()) throw new SQLException("Book ID not found.");
                        price = rows.getBigDecimal("Price");
                    }
                }

                BigDecimal total = price.multiply(BigDecimal.valueOf(quantity));
                int orderId;
                String orderSql = """
                        INSERT INTO Orders (CustomerID, OrderDate, TotalAmount, OrderStatus)
                        VALUES (?, CURRENT_DATE, ?, 'Pending')
                        """;
                try (PreparedStatement statement = connection.prepareStatement(orderSql,
                        Statement.RETURN_GENERATED_KEYS)) {
                    statement.setInt(1, customerId);
                    statement.setBigDecimal(2, total);
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("Order ID was not generated.");
                        orderId = keys.getInt(1);
                    }
                }

                String itemSql = "INSERT INTO OrderItems (OrderID, BookID, Quantity, Price) VALUES (?, ?, ?, ?)";
                try (PreparedStatement statement = connection.prepareStatement(itemSql)) {
                    statement.setInt(1, orderId);
                    statement.setInt(2, bookId);
                    statement.setInt(3, quantity);
                    statement.setBigDecimal(4, price);
                    statement.executeUpdate();
                }
                connection.commit();
                return orderId;
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    String reviewsForBook(int bookId) throws SQLException {
        String sql = """
                SELECT r.Rating, r.ReviewText, c.CustomerName
                FROM Reviews r JOIN Customers c ON c.CustomerID = r.CustomerID
                WHERE r.BookID = ?
                ORDER BY r.ReviewID DESC
                """;
        StringBuilder output = new StringBuilder();
        try (Connection connection = connect();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, bookId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    output.append(rows.getString("CustomerName")).append(" | ")
                            .append(rows.getInt("Rating")).append("/5 | ")
                            .append(rows.getString("ReviewText")).append("\n");
                }
            }
        }
        return output.length() == 0 ? "No reviews found." : output.toString();
    }

    void addReview(int customerId, int bookId, int rating, String reviewText) throws SQLException {
        if (rating < 1 || rating > 5) throw new SQLException("Rating must be between 1 and 5.");
        if (reviewText == null || reviewText.isBlank()) throw new SQLException("Review text is required.");
        String sql = "INSERT INTO Reviews (CustomerID, BookID, Rating, ReviewText) VALUES (?, ?, ?, ?)";
        try (Connection connection = connect();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            statement.setInt(2, bookId);
            statement.setInt(3, rating);
            statement.setString(4, reviewText.trim());
            statement.executeUpdate();
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new SQLException("You may review each book only once, and the book must exist.", e);
        }
    }

    int addBook(int customerId, String title, String genre, BigDecimal price, int authorId) throws SQLException {
        requireAdmin(customerId);
        String sql = "INSERT INTO Books (Title, Genre, Price, AuthorID) VALUES (?, ?, ?, ?)";
        try (Connection connection = connect();
                PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, title.trim());
            statement.setString(2, genre.trim());
            statement.setBigDecimal(3, price);
            statement.setInt(4, authorId);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
            }
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new SQLException("Author ID was not found or the book data is invalid.", e);
        }
        throw new SQLException("Book could not be added.");
    }

    void updateBook(int customerId, int bookId, String title, String genre, BigDecimal price, int authorId)
            throws SQLException {
        requireAdmin(customerId);
        String sql = "UPDATE Books SET Title = ?, Genre = ?, Price = ?, AuthorID = ? WHERE BookID = ?";
        try (Connection connection = connect();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, title.trim());
            statement.setString(2, genre.trim());
            statement.setBigDecimal(3, price);
            statement.setInt(4, authorId);
            statement.setInt(5, bookId);
            if (statement.executeUpdate() == 0) throw new SQLException("Book ID not found.");
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new SQLException("Author ID was not found or the book data is invalid.", e);
        }
    }

    void deleteBook(int customerId, int bookId) throws SQLException {
        requireAdmin(customerId);
        String sql = "DELETE FROM Books WHERE BookID = ?";
        try (Connection connection = connect();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, bookId);
            if (statement.executeUpdate() == 0) throw new SQLException("Book ID not found.");
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new SQLException("This book cannot be deleted because it is used by an order.", e);
        }
    }

    void updateOrderStatus(int customerId, int orderId, String status) throws SQLException {
        requireAdmin(customerId);
        if (status == null || status.isBlank()) throw new SQLException("Order status is required.");
        String sql = "UPDATE Orders SET OrderStatus = ? WHERE OrderID = ?";
        try (Connection connection = connect();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status.trim());
            statement.setInt(2, orderId);
            if (statement.executeUpdate() == 0) throw new SQLException("Order ID not found.");
        }
    }

    private void requireAdmin(int customerId) throws SQLException {
        if (!isAdmin(customerId)) throw new SQLException("Administrator access is required.");
    }
}
