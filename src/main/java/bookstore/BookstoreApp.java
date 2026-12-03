package bookstore;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.*;

public final class BookstoreApp {
    private int customerId; // 0 means signed out; use this ID for orders and reviews.
    private final Database database = new Database();
    private final JFrame window = new JFrame("Bookstore");
    private final CardLayout cards = new CardLayout();
    private final JPanel pages = new JPanel(cards);
    private final JLabel status = new JLabel("Sign in to browse books.");
    private final JTextField email = new JTextField(24);
    private final JPasswordField password = new JPasswordField(24);
    private final JTextField keyword = new JTextField(24);
    private final JTextArea results = new JTextArea();
    private final JTextArea orderResults = new JTextArea();
    private final JTextArea reviewResults = new JTextArea();
    private final JTextArea adminResults = new JTextArea();
    private final JButton adminAdd = new JButton("Add book");
    private final JButton adminEdit = new JButton("Edit book");
    private final JButton adminDelete = new JButton("Delete book");
    private final JButton adminStatus = new JButton("Update order status");

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new BookstoreApp().show());
    }

    private void show() {
        JButton login = new JButton("Sign in");
        JPanel form = new JPanel(new GridLayout(0, 1, 8, 8));
        form.setBorder(BorderFactory.createEmptyBorder(70, 140, 70, 140));
        form.add(new JLabel("Welcome to the bookstore"));
        form.add(new JLabel("Email"));
        form.add(email);
        form.add(new JLabel("Password"));
        form.add(password);
        form.add(login);
        JButton register = new JButton("Create account");
        form.add(register);
        pages.add(form, "login");
        JButton search = new JButton("Search");
        JButton logout = new JButton("Sign out");
        JPanel bar = new JPanel();
        bar.add(new JLabel("Title, author, or genre:"));
        bar.add(keyword);
        bar.add(search);
        bar.add(logout);
        JPanel catalog = new JPanel(new BorderLayout(10, 10));
        catalog.add(bar, BorderLayout.NORTH);
        results.setEditable(false);
        results.setMargin(new java.awt.Insets(12, 12, 12, 12));
        results.setFont(new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 15));
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Books", new JScrollPane(results));
        tabs.addTab("Orders", ordersPanel());
        tabs.addTab("Reviews", reviewsPanel());
        tabs.addTab("Admin", adminPanel());
        tabs.addChangeListener(e -> window.getRootPane().setDefaultButton(
                tabs.getSelectedIndex() == 0 ? search : null));
        catalog.add(tabs, BorderLayout.CENTER);
        catalog.add(new JLabel("Leave the search blank to show all books."), BorderLayout.SOUTH);
        pages.add(catalog, "catalog");

        Runnable find = () -> {
            String term = keyword.getText();
            work(search, () -> database.search(term), books -> {
                results.setText(books.replace("\n", "\n\n"));
                results.setCaretPosition(0);
                status.setText("Customer ID: " + customerId + " | Search complete.");
            });
        };
        search.addActionListener(e -> find.run());
        keyword.addActionListener(e -> {
            if (search.isEnabled())
                find.run();
        });
        login.addActionListener(e -> {
            String address = email.getText();
            char[] entered = password.getPassword();
            password.setText("");
            work(login, () -> {
                try {
                    return database.login(address, entered);
                } finally {
                    Arrays.fill(entered, '\0');
                }
            }, id -> {
                customerId = id;
                if (customerId != 0) {
                    try {
                        setAdminControls(database.isAdmin(customerId));
                    } catch (SQLException roleError) {
                        setAdminControls(false);
                        status.setText("Signed in, but the account role could not be loaded.");
                    }
                    cards.show(pages, "catalog");
                    window.getRootPane().setDefaultButton(search);
                    keyword.requestFocusInWindow();
                    find.run();
                } else {
                    status.setText("Invalid email or password. Try again.");
                    password.requestFocusInWindow();
                }
            });
        });
        register.addActionListener(e -> showRegistration(register));
        logout.addActionListener(e -> {
            if (!search.isEnabled())
                return;
            customerId = 0;
            setAdminControls(false);
            tabs.setSelectedIndex(0);
            cards.show(pages, "login");
            keyword.setText("");
            results.setText("");
            status.setText("Signed out.");
            window.getRootPane().setDefaultButton(login);
        });
        window.add(pages);
        window.add(status, BorderLayout.SOUTH);
        window.getRootPane().setDefaultButton(login);
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        window.setSize(850, 480);
        window.setMinimumSize(new java.awt.Dimension(850, 480));
        window.setLocationRelativeTo(null);
        window.setVisible(true);
    }

    private void showRegistration(JButton register) {
        JTextField name = new JTextField(20);
        JTextField address = new JTextField(20);
        JPasswordField newPassword = new JPasswordField(20);
        JPasswordField confirmation = new JPasswordField(20);
        JPanel form = new JPanel(new GridLayout(0, 1, 8, 8));
        form.add(new JLabel("Name"));
        form.add(name);
        form.add(new JLabel("Email"));
        form.add(address);
        form.add(new JLabel("Password (at least 6 characters)"));
        form.add(newPassword);
        form.add(new JLabel("Confirm password"));
        form.add(confirmation);

        int choice = JOptionPane.showConfirmDialog(window, form, "Create Account",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) return;

        char[] entered = newPassword.getPassword();
        char[] repeated = confirmation.getPassword();
        if (!Arrays.equals(entered, repeated)) {
            Arrays.fill(entered, '\0');
            Arrays.fill(repeated, '\0');
            JOptionPane.showMessageDialog(window, "Passwords do not match.", "Registration error",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
        work(register, () -> {
            try {
                return database.register(name.getText(), address.getText(), entered);
            } finally {
                Arrays.fill(entered, '\0');
                Arrays.fill(repeated, '\0');
            }
        }, id -> {
            email.setText(address.getText().trim());
            password.setText("");
            status.setText("Account created. You can now sign in.");
        });
    }

    private JPanel ordersPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        JPanel buttons = new JPanel();
        JButton place = new JButton("Place order");
        JButton history = new JButton("View order history");
        buttons.add(place);
        buttons.add(history);
        orderResults.setEditable(false);
        orderResults.setMargin(new java.awt.Insets(12, 12, 12, 12));
        panel.add(buttons, BorderLayout.NORTH);
        panel.add(new JScrollPane(orderResults), BorderLayout.CENTER);
        place.addActionListener(e -> showPlaceOrder(place));
        history.addActionListener(e -> refreshOrderHistory(history));
        return panel;
    }

    private JPanel reviewsPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        JPanel buttons = new JPanel();
        JButton read = new JButton("Read reviews");
        JButton write = new JButton("Write review");
        buttons.add(read);
        buttons.add(write);
        reviewResults.setEditable(false);
        reviewResults.setMargin(new java.awt.Insets(12, 12, 12, 12));
        panel.add(buttons, BorderLayout.NORTH);
        panel.add(new JScrollPane(reviewResults), BorderLayout.CENTER);
        read.addActionListener(e -> showReadReviews(read));
        write.addActionListener(e -> showWriteReview(write));
        return panel;
    }

    private JPanel adminPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        JPanel top = new JPanel(new BorderLayout(10, 10));
        JPanel buttons = new JPanel();
        adminAdd.setEnabled(false);
        adminEdit.setEnabled(false);
        adminDelete.setEnabled(false);
        adminStatus.setEnabled(false);
        buttons.add(adminAdd);
        buttons.add(adminEdit);
        buttons.add(adminDelete);
        buttons.add(adminStatus);
        adminResults.setEditable(false);
        adminResults.setMargin(new java.awt.Insets(12, 12, 12, 12));
        top.add(new JLabel("Administrator access is required for catalog and order-status changes."),
                BorderLayout.NORTH);
        top.add(buttons, BorderLayout.CENTER);
        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(adminResults), BorderLayout.CENTER);
        adminAdd.addActionListener(e -> showAddBook(adminAdd));
        adminEdit.addActionListener(e -> showEditBook(adminEdit));
        adminDelete.addActionListener(e -> showDeleteBook(adminDelete));
        adminStatus.addActionListener(e -> showUpdateOrderStatus(adminStatus));
        return panel;
    }

    private void setAdminControls(boolean enabled) {
        adminAdd.setEnabled(enabled);
        adminEdit.setEnabled(enabled);
        adminDelete.setEnabled(enabled);
        adminStatus.setEnabled(enabled);
        adminResults.setText(enabled ? "Administrator signed in.\n" : "Customer access only.\n");
    }

    private void refreshOrderHistory(JButton trigger) {
        work(trigger, () -> database.orderHistory(customerId), text -> {
            orderResults.setText(text.replace("\n", "\n\n"));
            status.setText("Order history loaded.");
        });
    }

    private void showPlaceOrder(JButton trigger) {
        JTextField bookId = new JTextField(8);
        JTextField quantity = new JTextField("1", 8);
        JPanel form = new JPanel(new GridLayout(0, 1, 8, 8));
        form.add(new JLabel("Book ID (shown on the Books tab)"));
        form.add(bookId);
        form.add(new JLabel("Quantity"));
        form.add(quantity);
        int choice = JOptionPane.showConfirmDialog(window, form, "Place Order",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) return;
        try {
            int selectedBook = Integer.parseInt(bookId.getText().trim());
            int amount = Integer.parseInt(quantity.getText().trim());
            work(trigger, () -> database.placeOrder(customerId, selectedBook, amount),
                    id -> {
                        status.setText("Order " + id + " placed successfully.");
                        refreshOrderHistory(trigger);
                    });
        } catch (NumberFormatException e) {
            showInputError("Book ID and quantity must be whole numbers.");
        }
    }

    private void showReadReviews(JButton trigger) {
        String value = JOptionPane.showInputDialog(window, "Enter the Book ID:");
        if (value == null) return;
        try {
            int bookId = Integer.parseInt(value.trim());
            work(trigger, () -> database.reviewsForBook(bookId), text -> {
                reviewResults.setText(text.replace("\n", "\n\n"));
                status.setText("Reviews loaded.");
            });
        } catch (NumberFormatException e) {
            showInputError("Book ID must be a whole number.");
        }
    }

    private void showWriteReview(JButton trigger) {
        JTextField bookId = new JTextField(8);
        JTextField rating = new JTextField(8);
        JTextArea text = new JTextArea(4, 20);
        JPanel form = new JPanel(new GridLayout(0, 1, 8, 8));
        form.add(new JLabel("Book ID"));
        form.add(bookId);
        form.add(new JLabel("Rating (1-5)"));
        form.add(rating);
        form.add(new JLabel("Review"));
        form.add(new JScrollPane(text));
        int choice = JOptionPane.showConfirmDialog(window, form, "Write Review",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) return;
        try {
            int selectedBook = Integer.parseInt(bookId.getText().trim());
            int score = Integer.parseInt(rating.getText().trim());
            work(trigger, () -> {
                database.addReview(customerId, selectedBook, score, text.getText());
                return null;
            }, ignored -> status.setText("Review submitted successfully."));
        } catch (NumberFormatException e) {
            showInputError("Book ID and rating must be whole numbers.");
        }
    }

    private void showAddBook(JButton trigger) {
        JTextField title = new JTextField(20);
        JTextField genre = new JTextField(20);
        JTextField price = new JTextField(10);
        JTextField authorId = new JTextField(10);
        JPanel form = bookForm(title, genre, price, authorId);
        int choice = JOptionPane.showConfirmDialog(window, form, "Add Book",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) return;
        try {
            BigDecimal amount = new BigDecimal(price.getText().trim());
            int author = Integer.parseInt(authorId.getText().trim());
            work(trigger, () -> database.addBook(customerId, title.getText(), genre.getText(), amount, author),
                    id -> adminResults.setText("Book " + id + " added successfully."));
        } catch (NumberFormatException e) {
            showInputError("Price and Author ID must be valid values.");
        }
    }

    private void showEditBook(JButton trigger) {
        JTextField bookId = new JTextField(10);
        JTextField title = new JTextField(20);
        JTextField genre = new JTextField(20);
        JTextField price = new JTextField(10);
        JTextField authorId = new JTextField(10);
        JPanel form = new JPanel(new GridLayout(0, 1, 8, 8));
        form.add(new JLabel("Book ID"));
        form.add(bookId);
        addBookFields(form, title, genre, price, authorId);
        int choice = JOptionPane.showConfirmDialog(window, form, "Edit Book",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) return;
        try {
            int id = Integer.parseInt(bookId.getText().trim());
            BigDecimal amount = new BigDecimal(price.getText().trim());
            int author = Integer.parseInt(authorId.getText().trim());
            work(trigger, () -> {
                database.updateBook(customerId, id, title.getText(), genre.getText(), amount, author);
                return null;
            }, ignored -> adminResults.setText("Book " + id + " updated successfully."));
        } catch (NumberFormatException e) {
            showInputError("Book ID, price, and Author ID must be valid values.");
        }
    }

    private void showDeleteBook(JButton trigger) {
        String value = JOptionPane.showInputDialog(window, "Enter the Book ID to delete:");
        if (value == null) return;
        try {
            int bookId = Integer.parseInt(value.trim());
            int choice = JOptionPane.showConfirmDialog(window,
                    "Delete book " + bookId + "? This cannot be undone.",
                    "Confirm deletion", JOptionPane.YES_NO_OPTION);
            if (choice != JOptionPane.YES_OPTION) return;
            work(trigger, () -> {
                database.deleteBook(customerId, bookId);
                return null;
            }, ignored -> adminResults.setText("Book " + bookId + " deleted successfully."));
        } catch (NumberFormatException e) {
            showInputError("Book ID must be a whole number.");
        }
    }

    private void showUpdateOrderStatus(JButton trigger) {
        JTextField orderId = new JTextField(8);
        JComboBox<String> status = new JComboBox<>(new String[] {
                "Pending", "Processing", "Shipped", "Delivered", "Cancelled"
        });
        JPanel form = new JPanel(new GridLayout(0, 1, 8, 8));
        form.add(new JLabel("Order ID"));
        form.add(orderId);
        form.add(new JLabel("New status"));
        form.add(status);
        int choice = JOptionPane.showConfirmDialog(window, form, "Update Order Status",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) return;
        try {
            int id = Integer.parseInt(orderId.getText().trim());
            work(trigger, () -> {
                database.updateOrderStatus(customerId, id, (String) status.getSelectedItem());
                return null;
            }, ignored -> adminResults.setText("Order " + id + " status updated successfully."));
        } catch (NumberFormatException e) {
            showInputError("Order ID must be a whole number.");
        }
    }

    private JPanel bookForm(JTextField title, JTextField genre, JTextField price, JTextField authorId) {
        JPanel form = new JPanel(new GridLayout(0, 1, 8, 8));
        addBookFields(form, title, genre, price, authorId);
        return form;
    }

    private void addBookFields(JPanel form, JTextField title, JTextField genre,
            JTextField price, JTextField authorId) {
        form.add(new JLabel("Title"));
        form.add(title);
        form.add(new JLabel("Genre"));
        form.add(genre);
        form.add(new JLabel("Price"));
        form.add(price);
        form.add(new JLabel("Author ID"));
        form.add(authorId);
    }

    private void showInputError(String message) {
        JOptionPane.showMessageDialog(window, message, "Input error", JOptionPane.ERROR_MESSAGE);
    }

    private JPanel placeholder(String title, String description, String... actions) {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(25, 25, 25, 25));
        panel.add(new JLabel(title), BorderLayout.NORTH);
        panel.add(new JLabel(description), BorderLayout.CENTER);
        JPanel buttons = new JPanel();
        for (String action : actions) {
            JButton button = new JButton(action);
            button.setEnabled(false);
            buttons.add(button);
        }
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }

    private <T> void work(JButton button, Callable<T> task, Consumer<T> done) {
        button.setEnabled(false);
        status.setText("Please wait...");
        new SwingWorker<T, Void>() {
            protected T doInBackground() throws Exception {
                return task.call();
            }

            protected void done() {
                button.setEnabled(true);
                try {
                    done.accept(get());
                } catch (Exception e) {
                    status.setText("Could not complete the request.");
                    JOptionPane.showMessageDialog(window, e.getCause() == null ? e.getMessage()
                            : e.getCause().getMessage(), "Database error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }
}
