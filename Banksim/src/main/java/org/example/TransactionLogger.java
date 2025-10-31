package org.example;

import java.io.*;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;

// Enhanced TransactionLogger with database support
class TransactionLogger {
    private static final String CSV_FILE = "transactions.csv";

    public TransactionLogger() {
        initializeCSVFile();
    }

    private void initializeCSVFile() {
        try {
            File file = new File(CSV_FILE);
            if (!file.exists()) {
                try (PrintWriter pw = new PrintWriter(new FileWriter(CSV_FILE, true))) {
                    pw.println("TransactionID,Type,FromAccount,ToAccount,Amount,Timestamp,Description");
                }
                System.out.println("Transaction log file created: " + CSV_FILE);
            }
        } catch (IOException e) {
            System.out.println("Error initializing transaction log: " + e.getMessage());
        }
    }

    public void logTransaction(TransactionType txType, String fromAccount, String toAccount,
                               BigDecimal amount, String description) {
        TransactionRecord record = new TransactionRecord(txType, fromAccount, toAccount, amount, description);

        try (PrintWriter pw = new PrintWriter(new FileWriter(CSV_FILE, true))) {
            pw.printf("%s,%s,%s,%s,%.2f,%s,%s%n",
                    record.getTxId(),
                    record.getTxType(),
                    record.getFromAccount() != null ? record.getFromAccount() : "",
                    record.getToAccount() != null ? record.getToAccount() : "",
                    record.getAmount(),
                    record.getCreatedAt(),
                    record.getDescription());
        } catch (IOException e) {
            System.out.println("Error writing to transaction log: " + e.getMessage());
        }
    }

    public void logTransactionToDB(Connection conn, TransactionType txType, String fromAccount,
                                   String toAccount, BigDecimal amount, String description) {
        TransactionRecord record = new TransactionRecord(txType, fromAccount, toAccount, amount, description);

        String sql = "INSERT INTO transactions (transaction_id, transaction_type, from_account, to_account, amount, description, created_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, record.getTxId().toString());
            pstmt.setString(2, record.getTxType().toString());
            pstmt.setString(3, record.getFromAccount());
            pstmt.setString(4, record.getToAccount());
            pstmt.setBigDecimal(5, record.getAmount());
            pstmt.setString(6, record.getDescription());
            pstmt.setTimestamp(7, Timestamp.valueOf(record.getCreatedAt()));

            pstmt.executeUpdate();

            // Also log to CSV for backup
            logTransaction(txType, fromAccount, toAccount, amount, description);
        } catch (SQLException e) {
            System.out.println("Error logging transaction to database: " + e.getMessage());
            // Fall back to CSV logging
            logTransaction(txType, fromAccount, toAccount, amount, description);
        }
    }

    public void printUserTransactionHistoryFromDB(Connection conn, String accountNumber) {
        String sql = "SELECT transaction_id, transaction_type, from_account, to_account, amount, description, created_at " +
                "FROM transactions WHERE from_account = ? OR to_account = ? ORDER BY created_at DESC LIMIT 20";

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, accountNumber);
            pstmt.setString(2, accountNumber);

            try (ResultSet rs = pstmt.executeQuery()) {
                boolean foundTransactions = false;

                System.out.printf("%-15s %-10s %-15s %-15s %-10s %-20s %s%n",
                        "TransactionID", "Type", "From", "To", "Amount", "Timestamp", "Description");
                System.out.println("---------------------------------------------------------------------------------------------------");

                while (rs.next()) {
                    System.out.printf("%-15s %-10s %-15s %-15s %-10s %-20s %s%n",
                            rs.getString("transaction_id").substring(0, 8) + "...",
                            rs.getString("transaction_type"),
                            rs.getString("from_account") != null ? rs.getString("from_account") : "",
                            rs.getString("to_account") != null ? rs.getString("to_account") : "",
                            rs.getBigDecimal("amount"),
                            rs.getTimestamp("created_at"),
                            rs.getString("description"));
                    foundTransactions = true;
                }

                if (!foundTransactions) {
                    System.out.println("No transactions found for this account.");
                }
            }
        } catch (SQLException e) {
            System.out.println("Error reading transaction history from database: " + e.getMessage());
        }
    }

    public void printAllTransactionsFromDB(Connection conn) {
        String sql = "SELECT transaction_id, transaction_type, from_account, to_account, amount, description, created_at " +
                "FROM transactions ORDER BY created_at DESC LIMIT 50";

        try (PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            System.out.println("\n=== All Transactions (Last 50) ===");
            System.out.printf("%-15s %-10s %-15s %-15s %-10s %-20s %s%n",
                    "TransactionID", "Type", "From", "To", "Amount", "Timestamp", "Description");
            System.out.println("---------------------------------------------------------------------------------------------------");

            boolean foundTransactions = false;
            while (rs.next()) {
                System.out.printf("%-15s %-10s %-15s %-15s %-10s %-20s %s%n",
                        rs.getString("transaction_id").substring(0, 8) + "...",
                        rs.getString("transaction_type"),
                        rs.getString("from_account") != null ? rs.getString("from_account") : "",
                        rs.getString("to_account") != null ? rs.getString("to_account") : "",
                        rs.getBigDecimal("amount"),
                        rs.getTimestamp("created_at"),
                        rs.getString("description"));
                foundTransactions = true;
            }

            if (!foundTransactions) {
                System.out.println("No transactions found.");
            }
        } catch (SQLException e) {
            System.out.println("Error reading all transactions from database: " + e.getMessage());
        }
    }
}