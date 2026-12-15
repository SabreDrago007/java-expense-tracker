package com.himavarsh.expensetracker;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** A small, dependency-free personal finance tracker that stores entries in CSV. */
public final class ExpenseTracker {
    private static final Path DATA_FILE = Path.of("data", "transactions.csv");
    private static final String HEADER = "id,type,amount,date,category,note";

    private ExpenseTracker() { }

    public static void main(String[] args) {
        if (args.length == 0 || isHelp(args[0])) {
            printHelp();
            return;
        }

        try {
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "add" -> add(args);
                case "list" -> list(args);
                case "summary" -> summary(args);
                default -> throw new IllegalArgumentException("Unknown command: " + args[0]);
            }
        } catch (IllegalArgumentException | IOException exception) {
            System.err.println("Error: " + exception.getMessage());
            System.err.println("Run with --help to see available commands.");
            System.exit(1);
        }
    }

    private static void add(String[] args) throws IOException {
        if (args.length < 5) {
            throw new IllegalArgumentException("Usage: add <income|expense> <amount> <category> <note> [date]");
        }
        Type type;
        try {
            type = Type.valueOf(args[1].toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Type must be income or expense.");
        }

        BigDecimal amount;
        try {
            amount = new BigDecimal(args[2]).setScale(2, RoundingMode.UNNECESSARY);
        } catch (NumberFormatException | ArithmeticException exception) {
            throw new IllegalArgumentException("Amount must be a positive number with up to two decimal places.");
        }
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero.");
        }
        LocalDate date = args.length > 5 ? parseDate(args[5]) : LocalDate.now();
        String category = args[3].trim();
        String note = join(args, 4, args.length > 5 ? args.length - 1 : args.length);
        if (category.isEmpty() || note.isEmpty()) {
            throw new IllegalArgumentException("Category and note cannot be blank.");
        }

        List<Transaction> transactions = readTransactions();
        transactions.add(new Transaction(UUID.randomUUID().toString(), type, amount, date, category, note));
        writeTransactions(transactions);
        System.out.printf("Added %s of %s for %s on %s.%n", type.name().toLowerCase(Locale.ROOT),
                money(amount), category, date);
    }

    private static void list(String[] args) throws IOException {
        if (args.length > 2) {
            throw new IllegalArgumentException("Usage: list [YYYY-MM]");
        }
        YearMonth filter = args.length == 2 ? parseMonth(args[1]) : null;
        List<Transaction> transactions = readTransactions().stream()
                .filter(transaction -> filter == null || YearMonth.from(transaction.date()).equals(filter))
                .sorted(Comparator.comparing(Transaction::date).thenComparing(Transaction::id).reversed())
                .toList();
        if (transactions.isEmpty()) {
            System.out.println("No transactions found.");
            return;
        }
        System.out.printf("%-12s %-9s %12s  %-16s %s%n", "DATE", "TYPE", "AMOUNT", "CATEGORY", "NOTE");
        for (Transaction transaction : transactions) {
            System.out.printf("%-12s %-9s %12s  %-16s %s%n", transaction.date(),
                    transaction.type().name().toLowerCase(Locale.ROOT), money(transaction.amount()),
                    transaction.category(), transaction.note());
        }
    }

    private static void summary(String[] args) throws IOException {
        if (args.length > 2) {
            throw new IllegalArgumentException("Usage: summary [YYYY-MM]");
        }
        YearMonth month = args.length == 2 ? parseMonth(args[1]) : YearMonth.now();
        BigDecimal income = BigDecimal.ZERO;
        BigDecimal expenses = BigDecimal.ZERO;
        for (Transaction transaction : readTransactions()) {
            if (!YearMonth.from(transaction.date()).equals(month)) continue;
            if (transaction.type() == Type.INCOME) income = income.add(transaction.amount());
            else expenses = expenses.add(transaction.amount());
        }
        System.out.println("Summary for " + month);
        System.out.println("  Income:   " + money(income));
        System.out.println("  Expenses: " + money(expenses));
        System.out.println("  Balance:  " + money(income.subtract(expenses)));
    }

    private static List<Transaction> readTransactions() throws IOException {
        if (!Files.exists(DATA_FILE)) return new ArrayList<>();
        List<String> lines = Files.readAllLines(DATA_FILE, StandardCharsets.UTF_8);
        List<Transaction> transactions = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) continue;
            List<String> fields = parseCsvLine(lines.get(i));
            if (fields.size() != 6) throw new IOException("Invalid transaction data on line " + (i + 1));
            try {
                transactions.add(new Transaction(fields.get(0), Type.valueOf(fields.get(1)),
                        new BigDecimal(fields.get(2)), LocalDate.parse(fields.get(3)), fields.get(4), fields.get(5)));
            } catch (RuntimeException exception) {
                throw new IOException("Invalid transaction data on line " + (i + 1), exception);
            }
        }
        return transactions;
    }

    private static void writeTransactions(List<Transaction> transactions) throws IOException {
        Files.createDirectories(DATA_FILE.getParent());
        List<String> lines = new ArrayList<>();
        lines.add(HEADER);
        for (Transaction transaction : transactions) {
            lines.add(String.join(",", csv(transaction.id()), csv(transaction.type().name()),
                    csv(transaction.amount().toPlainString()), csv(transaction.date().toString()),
                    csv(transaction.category()), csv(transaction.note())));
        }
        Files.write(DATA_FILE, lines, StandardCharsets.UTF_8);
    }

    private static String csv(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private static List<String> parseCsvLine(String line) throws IOException {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char character = line.charAt(i);
            if (quoted && character == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                field.append('"');
                i++;
            } else if (character == '"') {
                quoted = !quoted;
            } else if (character == ',' && !quoted) {
                fields.add(field.toString());
                field.setLength(0);
            } else {
                field.append(character);
            }
        }
        if (quoted) throw new IOException("Unclosed quoted CSV value.");
        fields.add(field.toString());
        return fields;
    }

    private static String join(String[] args, int start, int end) {
        return String.join(" ", java.util.Arrays.copyOfRange(args, start, end)).trim();
    }

    private static LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("Date must use YYYY-MM-DD format.");
        }
    }

    private static YearMonth parseMonth(String value) {
        try {
            return YearMonth.parse(value);
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("Month must use YYYY-MM format.");
        }
    }

    private static String money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static boolean isHelp(String value) {
        return value.equals("--help") || value.equals("-h") || value.equals("help");
    }

    private static void printHelp() {
        System.out.println("Java Expense Tracker — personal finance in your terminal\n");
        System.out.println("Commands:");
        System.out.println("  add <income|expense> <amount> <category> <note> [YYYY-MM-DD]");
        System.out.println("  list [YYYY-MM]");
        System.out.println("  summary [YYYY-MM]");
        System.out.println("  --help");
        System.out.println("\nExamples:");
        System.out.println("  java -jar target/expense-tracker-1.0.0.jar add expense 12.50 Food Lunch");
        System.out.println("  java -jar target/expense-tracker-1.0.0.jar add income 2500.00 Salary Paycheck 2026-12-01");
        System.out.println("  java -jar target/expense-tracker-1.0.0.jar list 2026-12");
        System.out.println("  java -jar target/expense-tracker-1.0.0.jar summary 2026-12");
        System.out.println("\nTransactions are stored in data/transactions.csv in the current directory.");
    }

    private enum Type { INCOME, EXPENSE }

    private record Transaction(String id, Type type, BigDecimal amount, LocalDate date, String category, String note) { }
}

