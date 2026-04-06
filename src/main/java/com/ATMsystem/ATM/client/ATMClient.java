package com.ATMsystem.ATM.client;

// ATMClient.java
import com.ATMsystem.ATM.common.CryptoUtil;

import java.net.*;
import java.io.*;
import java.util.Base64;
import javax.crypto.SecretKey;

public class ATMClient {
    private static final String SERVER = "localhost";
    private static final int    PORT   = 9090;

    public String sendTransaction(String cardNumber, String pin, String type, double amount)
            throws Exception {
        try (
                Socket socket = new Socket(SERVER, PORT);
                BufferedReader in  = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                PrintWriter    out = new PrintWriter(socket.getOutputStream(), true)
        ) {
            // Step 1: Receive server's RSA public key
            String pubKeyB64 = in.readLine();
            var serverPubKey = CryptoUtil.base64ToPublicKey(pubKeyB64);

            // Step 2: Generate AES session key, encrypt it with RSA public key
            SecretKey sessionKey    = CryptoUtil.generateAESKey();
            byte[] encryptedAESKey  = CryptoUtil.encryptWithRSA(sessionKey.getEncoded(), serverPubKey);
            out.println(Base64.getEncoder().encodeToString(encryptedAESKey));

            // Step 3: Send encrypted transaction payload
            String payload = String.format(
                    "{\"card\":\"%s\",\"pin\":\"%s\",\"type\":\"%s\",\"amount\":%.2f}",
                    cardNumber, pin, type, amount
            );
            out.println(CryptoUtil.encryptAES(payload, sessionKey));

            // Step 4: Receive and decrypt response
            String encResponse = in.readLine();
            return CryptoUtil.decryptAES(encResponse, sessionKey);
        }
    }
}
