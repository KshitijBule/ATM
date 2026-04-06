package com.ATMsystem.ATM.controller;

import com.ATMsystem.ATM.server.AccountStore;
import com.ATMsystem.ATM.server.TransactionProcessor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/atm")
@CrossOrigin(origins = "*")
public class ATMController {

    private final TransactionProcessor processor;

    public ATMController(AccountStore accountStore) {
        this.processor = new TransactionProcessor(accountStore);
    }

    @PostMapping("/transaction")
    public String transaction(@RequestBody String requestJson) {
        return processor.process(requestJson);
    }
}
