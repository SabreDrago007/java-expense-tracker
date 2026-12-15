# Java Expense Tracker

A small command-line personal finance application built with Java 17. Record income and expenses, browse transactions, and see a monthly balance. The project uses only the Java standard library and stores data locally in CSV.

## Requirements

- Java Development Kit (JDK) 17 or later
- Apache Maven 3.8 or later

## Build

From this folder, package the application:

```bash
mvn clean package
```

## Use

```bash
# Show commands
java -jar target/expense-tracker-1.0.0.jar --help

# Record an expense (today's date is used when omitted)
java -jar target/expense-tracker-1.0.0.jar add expense 12.50 Food Lunch

# Record income on a chosen date
java -jar target/expense-tracker-1.0.0.jar add income 2500.00 Salary Paycheck 2026-12-01

# View all transactions, or filter by month
java -jar target/expense-tracker-1.0.0.jar list
java -jar target/expense-tracker-1.0.0.jar list 2026-12

# View the current month, or select a month
java -jar target/expense-tracker-1.0.0.jar summary
java -jar target/expense-tracker-1.0.0.jar summary 2026-12
```

Transactions are written to `data/transactions.csv` under the current working directory. The file is excluded from Git so personal financial information is not committed. Amounts may have up to two decimal places; dates use ISO formats (`YYYY-MM-DD`, `YYYY-MM`).

## Implementation

- Java 17 records model transactions; enums constrain transaction types.
- `BigDecimal` keeps monetary calculations precise.
- CSV values are quoted and escaped so notes and categories may include commas or quotation marks.
- Input is validated before saving, and malformed stored rows produce a clear error.
- GitHub Actions packages the application with Java 17 on pushes and pull requests.

## Project write-up (under 300 words)

I developed a command-line expense tracker in Java 17 to manage income and expenses. Users can record a transaction with an amount, category, note, and optional date; list all transactions or filter them by month; and calculate monthly income, expenses, and balance.

I used `BigDecimal` for monetary values to avoid floating-point rounding errors, `LocalDate` and `YearMonth` for date handling, and a record and enum to represent transactions and transaction types. The application saves entries to a local CSV file, escaping commas and quotation marks so notes and categories are preserved. Input validation checks transaction types, positive amounts, decimal precision, and date formats before writing data.

I organized the project as a Maven application with a runnable JAR and added a GitHub Actions workflow to package it using Java 17. The implementation uses only the Java standard library, making it easy to build and run without adding application dependencies. Personal transaction data stays in a local file that Git ignores.

## License

This project is available under the MIT License. See [LICENSE](LICENSE).

