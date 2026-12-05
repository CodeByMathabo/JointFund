# JointFund

A lightweight, local Java web application for managing shared group savings, tracking member contributions, calculating late fees, and verifying that saved transaction records have not been altered.

---

## Demo Video
[![Watch the JointFund demo](https://img.youtube.com/vi/wX-QY8i2db0/0.jpg)](https://youtu.be/wX-QY8i2db0)
---

## Why I Built This

For my Java software development coursework, the goal was to build a financial savings application demonstrating Object-Oriented Programming (OOP), database persistence, exception handling, and a user interface without relying on heavy third-party frameworks.

I chose to build **JointFund** around group savings clubs (such as workplace funds, burial societies, or community stokvels) because managing shared money manually in notebooks or chat messages often leads to confusion over who has paid, whose turn it is to receive the payout, and whether old numbers were changed.

---

## What It Does

* **Group & Member Setup:** Create a savings group with a fixed contribution amount, choose a late-penalty rule (flat fee or percentage), and add members in their payout rotation order.
* **Contribution & Payout Tracking:** Record member deposits, manually apply penalties, and pay the next member in order from the available group balance.
* **Tamper-Evident Ledger Check:** Every transaction generates a `SHA-256` hash linked to the previous transaction. Running the integrity check verifies the entire history and flags the exact row if a record in the database file was manually edited.
* **Zero External Setup:** Runs locally using Java's built-in HTTP server and saves data to a local SQLite file—no cloud hosting or separate database server required.

---

## How to Run It

You need **JDK 25** and **Maven** installed.

### Build and run from source
1. Clone this repository:
   ```bash
   git clone https://github.com/CodeByMathabo/JointFund.git
   cd JointFund
   ```
2. Build the project and run the tests:
   ```bash
   mvn clean package
   ```
3. Start the application:
   ```bash
   java -jar target/JointFund.jar
   ```
4. Open `http://localhost:8080` in your browser. Press `Ctrl+C` in the terminal to stop the app.

The app creates `jointfund.db` in the directory where you start it. Keep this file to preserve your groups and transaction history.

---

## How It Is Structured

I structured the project using a standard 3-tier architecture so the web interface, business rules, and database queries stay separate and easy to test:

```text
Browser (HTML / CSS Forms)
        │
        ▼  HTTP GET / POST
Web Layer (com.sun.net.httpserver.HttpServer)
        │
        ▼  Java Method Calls
Service Layer (FundService, PenaltyRule, LedgerVerifier)
        │
        ▼  JDBC PreparedStatements
Data Layer (SQLite Database)
```

### Project Packages
* `com.mathabo.jointfund.model` — Core classes (`SavingsGroup`, `Member`, `Transaction`) using `BigDecimal` so currency calculations never suffer from floating-point rounding errors.
* `com.mathabo.jointfund.service` — Business logic for checking payout turns, applying late-fee rules via the **Strategy Pattern** (`PenaltyRule` interface implemented by `FlatPenalty` and `PercentPenalty`), and verifying `SHA-256` transaction hashes.
* `com.mathabo.jointfund.dao` — Raw JDBC data access classes using parameterized `PreparedStatement` queries and database transactions (`setAutoCommit(false)`) to keep balances consistent.
* `com.mathabo.jointfund.web` — Uses Java's built-in `HttpServer` to serve HTML pages and parse standard `POST` form submissions without external web frameworks.

---

## Testing

I wrote unit tests using **JUnit 5** to verify:
* Deposit totals and rotational payout order logic.
* Flat-fee vs. percentage late-penalty calculations.
* Hash-chain verification catching modified transaction amounts.

To run the test suite:
```bash
mvn test
```

---

## What I Learned

* Why financial applications must use `BigDecimal` instead of `double` or `float` for money calculations.
* How HTTP requests, form parsing, and routing work at a basic level without relying on Spring Boot or external web libraries.
* How to structure database transactions and `SHA-256` hash chains to protect financial records against silent data changes.
