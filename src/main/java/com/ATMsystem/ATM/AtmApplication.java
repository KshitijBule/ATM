package com.ATMsystem.ATM;

import com.ATMsystem.ATM.client.ATMConsole;
import com.ATMsystem.ATM.server.AccountStore;
import com.ATMsystem.ATM.server.BankServer;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class AtmApplication {

	public static void main(String[] args) {
		SpringApplication.run(AtmApplication.class, args);
	}

	@Bean
	public CommandLineRunner startSystem() {
		return args -> {

			// ── 1. Shared account store ───────────────────────────────────
			AccountStore accountStore = new AccountStore();

			// ── 2. Bank server on background daemon thread ────────────────
			BankServer bankServer = new BankServer(accountStore);

			Thread serverThread = new Thread(() -> {
				try {
					bankServer.start();
				} catch (Exception e) {
					System.err.println("[SERVER] Failed to start: " + e.getMessage());
					System.exit(1);
				}
			});
			serverThread.setName("bank-server-thread");
			serverThread.setDaemon(true);
			serverThread.start();

			// ── 3. Wait for server to bind port ───────────────────────────
			System.out.println("[SYSTEM] Starting bank server...");
			Thread.sleep(600);
			System.out.println("[SYSTEM] Server ready. Launching ATM console.\n");

			// ── 4. Launch console (blocks until user exits) ───────────────
			new ATMConsole().run();
		};
	}
}
