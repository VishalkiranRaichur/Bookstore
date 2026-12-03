# Bookstore

Customers can create accounts, sign in, search for books by title, author, or genre, place orders, view order history, and submit reviews. Administrators can manage the catalog and update order statuses. Leave the search blank to see everything, or use Sign out to go back to login.

Run with `mvn compile exec:java`. Demo login: layla.reed@example.com / demo123.

Passwords use salted PBKDF2 hashes.

The application reads database connection settings from BOOKSTORE_DB_URL,
BOOKSTORE_DB_USER, and BOOKSTORE_DB_PASSWORD. For example:

    export BOOKSTORE_DB_USER=bookstore_app
    export BOOKSTORE_DB_PASSWORD=ChooseYourPassword
    mvn compile exec:java

## More books (optional)

`more-books.sql` adds about 1,000 popular books and their authors so search has more to work with. Run it after `schema.sql` and `sample-data.sql`; running it again won't create duplicates. The books come from [goodbooks-10k](https://github.com/zygmuntz/goodbooks-10k) (Goodreads data, CC BY-SA 4.0). Prices are made up for the demo because the dataset doesn't include them.
