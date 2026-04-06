package com.ATMsystem.ATM.controller;

import com.ATMsystem.ATM.common.CryptoUtil;
import com.ATMsystem.ATM.server.AccountStore;
import com.ATMsystem.ATM.server.TransactionProcessor;
import com.google.gson.JsonObject;
import org.springframework.web.bind.annotation.*;

import javax.crypto.SecretKey;
import java.security.KeyPair;
import java.security.PublicKey;
import java.util.Base64;

@RestController
@RequestMapping("/api/atm")
@CrossOrigin(origins = "*")
public class ATMController {

    private final TransactionProcessor processor;

    public ATMController(AccountStore accountStore) {
        this.processor = new TransactionProcessor(accountStore);
    }

    // ── Normal transaction endpoint ───────────────────────────────────────────
    @PostMapping("/transaction")
    public String transaction(@RequestBody String requestJson) {
        return processor.process(requestJson);
    }

    // ── Crypto demo endpoint — shows full RSA+AES exchange ───────────────────
    @PostMapping("/crypto-demo")
    public String cryptoDemo(@RequestBody String requestJson) throws Exception {
        JsonObject result = new JsonObject();

        // Step 1: Generate RSA key pair (server side)
        KeyPair rsaKeyPair = CryptoUtil.generateRSAKeyPair();
        String publicKeyB64  = CryptoUtil.publicKeyToBase64(rsaKeyPair.getPublic());
        String privateKeyB64 = Base64.getEncoder()
                .encodeToString(rsaKeyPair.getPrivate().getEncoded());

        result.addProperty("rsaPublicKey",  publicKeyB64);
        result.addProperty("rsaPrivateKey", privateKeyB64);

        // Step 2: Client generates AES key, encrypts it with RSA public key
        SecretKey aesKey       = CryptoUtil.generateAESKey();
        String aesKeyB64       = CryptoUtil.aesKeyToBase64(aesKey);
        PublicKey pubKey       = CryptoUtil.base64ToPublicKey(publicKeyB64);
        byte[] encryptedAESKey = CryptoUtil.encryptWithRSA(aesKey.getEncoded(), pubKey);
        String encryptedAESB64 = Base64.getEncoder().encodeToString(encryptedAESKey);

        result.addProperty("aesKeyPlain",     aesKeyB64);
        result.addProperty("aesKeyEncrypted", encryptedAESB64);

        // Step 3: Server decrypts AES key using RSA private key
        byte[] decryptedAESBytes = CryptoUtil.decryptWithRSA(
                encryptedAESKey, rsaKeyPair.getPrivate()
        );
        String decryptedAESB64 = Base64.getEncoder().encodeToString(decryptedAESBytes);
        result.addProperty("aesKeyDecrypted", decryptedAESB64);
        result.addProperty("aesKeyMatch",     aesKeyB64.equals(decryptedAESB64));

        // Step 4: Encrypt the transaction payload with AES
        String encryptedPayload = CryptoUtil.encryptAES(requestJson, aesKey);
        result.addProperty("payloadPlain",     requestJson);
        result.addProperty("payloadEncrypted", encryptedPayload);

        // Step 5: Decrypt and process
        String decryptedPayload = CryptoUtil.decryptAES(encryptedPayload, aesKey);
        result.addProperty("payloadDecrypted", decryptedPayload);

        // Step 6: Run actual transaction and encrypt response
        String responseJson      = processor.process(decryptedPayload);
        String encryptedResponse = CryptoUtil.encryptAES(responseJson, aesKey);
        String decryptedResponse = CryptoUtil.decryptAES(encryptedResponse, aesKey);

        result.addProperty("responseEncrypted", encryptedResponse);
        result.addProperty("responseDecrypted", decryptedResponse);

        return result.toString();
    }
}
