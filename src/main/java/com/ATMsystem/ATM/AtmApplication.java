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
	public AccountStore accountStore() {
		return new AccountStore();
	}


}
