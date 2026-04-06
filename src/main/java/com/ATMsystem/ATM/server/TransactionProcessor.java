package com.ATMsystem.ATM.server;



import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.mindrot.jbcrypt.BCrypt;

public class TransactionProcessor {

    private final AccountStore accountStore;
    private final Gson gson = new Gson();

    public TransactionProcessor(AccountStore accountStore) {
        this.accountStore = accountStore;
    }

    /**
     * Entry point — receives decrypted JSON request, returns JSON response string.
     * Expected request format:
     * {
     *   "card"   : "1234567890123456",
     *   "pin"    : "1234",
     *   "type"   : "BALANCE" | "DEPOSIT" | "WITHDRAW",
     *   "amount" : 500.00        // ignored for BALANCE
     * }
     */
    public String process(String requestJson) {
        try {
            JsonObject req = gson.fromJson(requestJson, JsonObject.class);

            String card   = req.get("card").getAsString();
            String pin    = req.get("pin").getAsString();
            String type   = req.get("type").getAsString().toUpperCase();
            double amount = req.has("amount") ? req.get("amount").getAsDouble() : 0.0;

            // ── Step 1: Authenticate ──────────────────────────────────────
            if (!accountStore.cardExists(card)) {
                return error("CARD_NOT_FOUND", "Card number not recognised.");
            }
            if (!accountStore.verifyPin(card, pin)) {
                accountStore.recordFailedAttempt(card);
                int remaining = 3 - accountStore.getFailedAttempts(card);
                if (remaining <= 0) {
                    accountStore.lockCard(card);
                    return error("CARD_LOCKED", "Too many incorrect PINs. Card locked.");
                }
                return error("INVALID_PIN", "Incorrect PIN. " + remaining + " attempt(s) left.");
            }
            if (accountStore.isLocked(card)) {
                return error("CARD_LOCKED", "This card is locked. Contact your bank.");
            }

            // Reset failed attempts on successful PIN
            accountStore.resetFailedAttempts(card);

            // ── Step 2: Route transaction ─────────────────────────────────
            return switch (type) {
                case "BALANCE"  -> handleBalance(card);
                case "DEPOSIT"  -> handleDeposit(card, amount);
                case "WITHDRAW" -> handleWithdraw(card, amount);
                default         -> error("UNKNOWN_TYPE", "Transaction type not supported: " + type);
            };

        } catch (Exception e) {
            return error("SERVER_ERROR", "Internal error: " + e.getMessage());
        }
    }

    // ── Handlers ──────────────────────────────────────────────────────────────

    private String handleBalance(String card) {
        double balance = accountStore.getBalance(card);
        JsonObject res = new JsonObject();
        res.addProperty("status",  "SUCCESS");
        res.addProperty("type",    "BALANCE");
        res.addProperty("balance", balance);
        res.addProperty("message", String.format("Available balance: ₹%.2f", balance));
        return gson.toJson(res);
    }

    private String handleDeposit(String card, double amount) {
        if (amount <= 0) {
            return error("INVALID_AMOUNT", "Deposit amount must be greater than zero.");
        }
        if (amount > 100_000) {
            return error("LIMIT_EXCEEDED", "Maximum single deposit is ₹1,00,000.");
        }

        accountStore.deposit(card, amount);
        double newBalance = accountStore.getBalance(card);

        JsonObject res = new JsonObject();
        res.addProperty("status",     "SUCCESS");
        res.addProperty("type",       "DEPOSIT");
        res.addProperty("deposited",  amount);
        res.addProperty("balance",    newBalance);
        res.addProperty("message",    String.format("₹%.2f deposited. New balance: ₹%.2f", amount, newBalance));
        return gson.toJson(res);
    }

    private String handleWithdraw(String card, double amount) {
        if (amount <= 0) {
            return error("INVALID_AMOUNT", "Withdrawal amount must be greater than zero.");
        }
        if (amount % 100 != 0) {
            return error("INVALID_AMOUNT", "Withdrawal must be in multiples of ₹100.");
        }
        if (amount > 20_000) {
            return error("LIMIT_EXCEEDED", "Maximum single withdrawal is ₹20,000.");
        }

        boolean success = accountStore.withdraw(card, amount);
        if (!success) {
            double balance = accountStore.getBalance(card);
            return error("INSUFFICIENT_FUNDS",
                    String.format("Insufficient funds. Available: ₹%.2f", balance));
        }

        double newBalance = accountStore.getBalance(card);
        JsonObject res = new JsonObject();
        res.addProperty("status",    "SUCCESS");
        res.addProperty("type",      "WITHDRAW");
        res.addProperty("withdrawn", amount);
        res.addProperty("balance",   newBalance);
        res.addProperty("message",   String.format("₹%.2f dispensed. Remaining balance: ₹%.2f", amount, newBalance));
        return gson.toJson(res);
    }

    // ── Utility ───────────────────────────────────────────────────────────────

    private String error(String code, String message) {
        JsonObject res = new JsonObject();
        res.addProperty("status",  "ERROR");
        res.addProperty("code",    code);
        res.addProperty("message", message);
        return gson.toJson(res);
    }
}
