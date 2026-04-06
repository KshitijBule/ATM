package com.ATMsystem.ATM.server;

import com.ATMsystem.ATM.common.CryptoUtil;

import java.net.*;
import java.io.*;
import java.security.*;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

public class BankServer {

    private static final int PORT = 9090;

    private final KeyPair              rsaKeyPair;
    private final AccountStore         accountStore;
    private final TransactionProcessor processor;

    // ── Constructor ───────────────────────────────────────────────────────────
    public BankServer(AccountStore accountStore) throws Exception {
        this.accountStore = accountStore;
        this.processor    = new TransactionProcessor(accountStore);
        this.rsaKeyPair   = CryptoUtil.generateRSAKeyPair(); // generated once, reused per session
        System.out.println("[SERVER] RSA key pair generated.");
    }

    // ── Start listening ───────────────────────────────────────────────────────
    public void start() throws Exception {
        try (ServerSocket server = new ServerSocket(PORT)) {
            System.out.println("[SERVER] Bank server listening on port " + PORT);
            while (true) {
                Socket client = server.accept();
                System.out.println("[SERVER] ATM connected: " + client.getInetAddress());
                new Thread(() -> handleClient(client)).start();
            }
        }
    }

    // ── Handle one ATM connection ─────────────────────────────────────────────
    private void handleClient(Socket socket) {
        try (
                BufferedReader in  = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                PrintWriter    out = new PrintWriter(socket.getOutputStream(), true)
        ) {
            // Step 1: Send RSA public key to ATM client
            out.println(CryptoUtil.publicKeyToBase64(rsaKeyPair.getPublic()));

            // Step 2: Receive AES session key encrypted with RSA public key
            String encryptedAESKey = in.readLine();
            byte[] aesKeyBytes = CryptoUtil.decryptWithRSA(
                    Base64.getDecoder().decode(encryptedAESKey),
                    rsaKeyPair.getPrivate()
            );
            SecretKey sessionKey = new SecretKeySpec(aesKeyBytes, "AES");

            // Step 3: Receive AES-encrypted JSON transaction request
            String encryptedRequest = in.readLine();
            String requestJson      = CryptoUtil.decryptAES(encryptedRequest, sessionKey);
            System.out.println("[SERVER] Request received (decrypted): " + requestJson);

            // Step 4: Process and send AES-encrypted response
            String responseJson = processor.process(requestJson);
            out.println(CryptoUtil.encryptAES(responseJson, sessionKey));
            System.out.println("[SERVER] Response sent (encrypted).");

        } catch (Exception e) {
            System.err.println("[SERVER] Client error: " + e.getMessage());
        }
    }
}