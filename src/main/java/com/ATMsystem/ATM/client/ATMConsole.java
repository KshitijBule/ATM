package com.ATMsystem.ATM.client;



import com.ATMsystem.ATM.client.ATMClient;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.util.Scanner;

public class ATMConsole {

    private final ATMClient atmClient = new ATMClient();
    private final Gson      gson      = new Gson();
    private final Scanner   scanner   = new Scanner(System.in);

    // Session state
    private String  cardNumber    = null;
    private String  pin           = null;
    private boolean sessionActive = false;

    public void run() {
        printBanner();
        while (true) {
            if (!sessionActive) {
                startSession();
            } else {
                showMainMenu();
            }
        }
    }

    // ── Session start ─────────────────────────────────────────────────────────

    private void startSession() {
        System.out.println("\n┌─────────────────────────────┐");
        System.out.println("│     Insert your card        │");
        System.out.println("└─────────────────────────────┘");
        System.out.print("  Card number : ");
        cardNumber = scanner.nextLine().trim();

        if (cardNumber.equalsIgnoreCase("exit")) {
            goodbye();
        }

        System.out.print("  PIN         : ");
        pin = readPin();

        if (pin.length() < 4 || pin.length() > 6) {
            printError("PIN must be 4-6 digits.");
            cardNumber = null;
            return;
        }

        System.out.println("\n  Verifying credentials...");
        String response = sendRequest("BALANCE", 0);
        if (response == null) {
            cardNumber = null;
            pin        = null;
            return;
        }

        JsonObject res = gson.fromJson(response, JsonObject.class);
        if ("ERROR".equals(res.get("status").getAsString())) {
            printError(res.get("message").getAsString());

            // Auto-end if card is locked on first attempt
            String code = res.has("code") ? res.get("code").getAsString() : "";
            if ("CARD_LOCKED".equals(code)) {
                System.out.println("  Please contact your bank to unlock your card.");
            }

            cardNumber = null;
            pin        = null;
            return;
        }

        sessionActive = true;
        System.out.println("\n  Welcome! Authentication successful.");
        printBalance(res);
    }

    // ── Main menu ─────────────────────────────────────────────────────────────

    private void showMainMenu() {
        System.out.println("\n┌─────────────────────────────┐");
        System.out.println("│         Main Menu           │");
        System.out.println("├─────────────────────────────┤");
        System.out.println("│  1. Balance inquiry         │");
        System.out.println("│  2. Deposit                 │");
        System.out.println("│  3. Withdraw                │");
        System.out.println("│  4. Exit / Eject card       │");
        System.out.println("└─────────────────────────────┘");
        System.out.print("  Choose option: ");

        String choice = scanner.nextLine().trim();

        switch (choice) {
            case "1" -> doBalance();
            case "2" -> doDeposit();
            case "3" -> doWithdraw();
            case "4" -> endSession();
            default  -> printError("Invalid option. Please choose 1-4.");
        }
    }

    // ── Transaction handlers ──────────────────────────────────────────────────

    private void doBalance() {
        System.out.println("\n  Fetching balance...");
        String response = sendRequest("BALANCE", 0);
        if (response == null) return;

        JsonObject res = gson.fromJson(response, JsonObject.class);
        if (isSuccess(res)) {
            printBalance(res);
        } else {
            printError(res.get("message").getAsString());
        }
    }

    private void doDeposit() {
        System.out.print("\n  Enter deposit amount (Rs.): ");
        double amount = readAmount();
        if (amount < 0) return;

        System.out.printf("  Confirm deposit of Rs.%.2f ? (y/n): ", amount);
        if (!confirm()) {
            System.out.println("  Cancelled.");
            return;
        }

        System.out.println("  Processing...");
        String response = sendRequest("DEPOSIT", amount);
        if (response == null) return;

        JsonObject res = gson.fromJson(response, JsonObject.class);
        if (isSuccess(res)) {
            printSuccess(res.get("message").getAsString());
            printBalance(res);
        } else {
            printError(res.get("message").getAsString());
        }
    }

    private void doWithdraw() {
        System.out.print("\n  Enter withdrawal amount (Rs., multiples of 100): ");
        double amount = readAmount();
        if (amount < 0) return;

        System.out.printf("  Confirm withdrawal of Rs.%.2f ? (y/n): ", amount);
        if (!confirm()) {
            System.out.println("  Cancelled.");
            return;
        }

        System.out.println("  Processing...");
        String response = sendRequest("WITHDRAW", amount);
        if (response == null) return;

        JsonObject res = gson.fromJson(response, JsonObject.class);
        if (isSuccess(res)) {
            printSuccess(res.get("message").getAsString());
            System.out.println("  Please collect your cash.");
            printBalance(res);
        } else {
            printError(res.get("message").getAsString());
            String code = res.has("code") ? res.get("code").getAsString() : "";
            if ("CARD_LOCKED".equals(code)) {
                System.out.println("  Card locked. Please contact your bank.");
                endSession();
            }
        }
    }

    // ── Session end ───────────────────────────────────────────────────────────

    private void endSession() {
        System.out.println("\n  Card ejected. Thank you for banking with us.");
        System.out.println("  -------------------------------------------");
        cardNumber    = null;
        pin           = null;
        sessionActive = false;
    }

    // ── Network call ──────────────────────────────────────────────────────────

    private String sendRequest(String type, double amount) {
        try {
            return atmClient.sendTransaction(cardNumber, pin, type, amount);
        } catch (Exception e) {
            printError("Network error: " + e.getMessage());
            return null;
        }
    }

    // ── Input helpers ─────────────────────────────────────────────────────────

    private String readPin() {
        java.io.Console console = System.console();
        if (console != null) {
            char[] pwd = console.readPassword();
            return new String(pwd);
        }
        // IDE fallback — PIN visible
        System.out.print("(running in IDE - PIN will be visible): ");
        return scanner.nextLine().trim();
    }

    private double readAmount() {
        try {
            String input = scanner.nextLine().trim();
            double val   = Double.parseDouble(input);
            if (val <= 0) {
                printError("Amount must be positive.");
                return -1;
            }
            return val;
        } catch (NumberFormatException e) {
            printError("Invalid amount. Please enter a number.");
            return -1;
        }
    }

    private boolean confirm() {
        String input = scanner.nextLine().trim().toLowerCase();
        return input.equals("y") || input.equals("yes");
    }

    // ── Display helpers ───────────────────────────────────────────────────────

    private void printBanner() {
        System.out.println("╔══════════════════════════════════╗");
        System.out.println("║     Secure ATM System v1.0       ║");
        System.out.println("║   RSA + AES Encrypted Channel    ║");
        System.out.println("╚══════════════════════════════════╝");
        System.out.println("  Type 'exit' at card prompt to quit.\n");
    }

    private void printBalance(JsonObject res) {
        if (res.has("balance")) {
            System.out.printf("  Account balance : Rs.%.2f%n",
                    res.get("balance").getAsDouble());
        }
    }

    private void printSuccess(String msg) {
        System.out.println("  [OK] " + msg);
    }

    private void printError(String msg) {
        System.out.println("  [ERROR] " + msg);
    }

    private boolean isSuccess(JsonObject res) {
        return "SUCCESS".equals(res.get("status").getAsString());
    }

    private void goodbye() {
        System.out.println("\n  Goodbye! Stay secure.");
        System.exit(0);
    }
}