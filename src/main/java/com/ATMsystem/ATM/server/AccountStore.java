package com.ATMsystem.ATM.server;

// AccountStore.java
import org.mindrot.jbcrypt.BCrypt; // add jbcrypt dependency

import java.util.HashMap;
import java.util.Map;
import org.mindrot.jbcrypt.BCrypt;
import java.util.concurrent.ConcurrentHashMap;

public class AccountStore {

    // ── Inner record ──────────────────────────────────────────────────────────
    private record Account(
            String cardNumber,
            String hashedPin,
            double balance,
            boolean locked,
            int failedAttempts
    ) {
        Account withBalance(double b)      { return new Account(cardNumber, hashedPin, b,       locked, failedAttempts); }
        Account withLocked(boolean l)      { return new Account(cardNumber, hashedPin, balance, l,      failedAttempts); }
        Account withFailedAttempts(int f)  { return new Account(cardNumber, hashedPin, balance, locked, f);             }
    }

    private final ConcurrentHashMap<String, Account> db = new ConcurrentHashMap<>();

    // ── Seed data (replace with DB in production) ─────────────────────────────
    public AccountStore() {
        registerCard("1234567890123456", "1234", 5000.00);
        registerCard("9876543210987654", "6789", 12000.00);
        registerCard("1111222233334444", "0000", 500.00);
    }

    public void registerCard(String cardNo, String plainPin, double initialBalance) {
        String hash = BCrypt.hashpw(plainPin, BCrypt.gensalt(12));
        db.put(cardNo, new Account(cardNo, hash, initialBalance, false, 0));
    }

    // ── Read methods (called by TransactionProcessor) ─────────────────────────

    /** Called before verifyPin — avoids NPE on unknown cards */
    public boolean cardExists(String cardNo) {
        return db.containsKey(cardNo);
    }

    /** BCrypt check — safe even if PIN is guessed via timing */
    public boolean verifyPin(String cardNo, String plainPin) {
        Account acc = db.get(cardNo);
        if (acc == null) return false;
        return BCrypt.checkpw(plainPin, acc.hashedPin());
    }

    /** Checked AFTER verifyPin fails — decides whether to lock */
    public int getFailedAttempts(String cardNo) {
        Account acc = db.get(cardNo);
        return acc == null ? 0 : acc.failedAttempts();
    }

    /** Checked on every request after PIN succeeds */
    public boolean isLocked(String cardNo) {
        Account acc = db.get(cardNo);
        return acc != null && acc.locked();
    }

    /** Called by handleBalance, handleDeposit, handleWithdraw */
    public double getBalance(String cardNo) {
        Account acc = db.get(cardNo);
        if (acc == null) throw new IllegalArgumentException("Card not found: " + cardNo);
        return acc.balance();
    }

    // ── Write methods (all synchronized — atomic read-then-write) ─────────────

    /** Incremented each time verifyPin returns false */
    public synchronized void recordFailedAttempt(String cardNo) {
        Account acc = db.get(cardNo);
        if (acc == null) return;
        db.put(cardNo, acc.withFailedAttempts(acc.failedAttempts() + 1));
    }

    /** Called when remaining attempts drop to 0 */
    public synchronized void lockCard(String cardNo) {
        Account acc = db.get(cardNo);
        if (acc == null) return;
        db.put(cardNo, acc.withLocked(true));
    }

    /** Called on every successful PIN — resets the counter */
    public synchronized void resetFailedAttempts(String cardNo) {
        Account acc = db.get(cardNo);
        if (acc == null) return;
        db.put(cardNo, acc.withFailedAttempts(0));
    }

    /** Returns false if balance < amount — TransactionProcessor checks this */
    public synchronized boolean withdraw(String cardNo, double amount) {
        Account acc = db.get(cardNo);
        if (acc == null || acc.balance() < amount) return false;
        db.put(cardNo, acc.withBalance(acc.balance() - amount));
        return true;
    }

    /** Always succeeds if card exists */
    public synchronized void deposit(String cardNo, double amount) {
        Account acc = db.get(cardNo);
        if (acc == null) throw new IllegalArgumentException("Card not found: " + cardNo);
        db.put(cardNo, acc.withBalance(acc.balance() + amount));
    }

    /** Admin utility — not called by TransactionProcessor but useful for testing */
    public synchronized void unlockCard(String cardNo) {
        Account acc = db.get(cardNo);
        if (acc == null) return;
        db.put(cardNo, acc.withLocked(false).withFailedAttempts(0));
    }
}