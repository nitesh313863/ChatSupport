package com.chat.support.serviceImp;

import com.chat.support.constant.ApplicationConstant;
import com.chat.support.dto.request.EncryptMessageRequest;
import com.chat.support.dto.response.EncryptedMessageResponse;
import com.chat.support.dto.response.PreKeyBundleResponse;
import com.chat.support.entities.PreKey;
import com.chat.support.entities.SignedPreKey;
import com.chat.support.entities.User;
import com.chat.support.entities.e2ee.IdentityKeyStoreImpl;
import com.chat.support.entities.e2ee.PreKeyStoreImpl;
import com.chat.support.entities.e2ee.SignalProtocolStoreImpl;
import com.chat.support.entities.e2ee.SignedPreKeyStoreImpl;
import com.chat.support.entities.e2ee.SessionStoreImpl;
import com.chat.support.entities.e2ee.UserIdentityKey;
import com.chat.support.exception.ApisException;
import com.chat.support.repo.PreKeyRepository;
import com.chat.support.repo.SignedPreKeyRepository;
import com.chat.support.repo.SessionRepository;
import com.chat.support.repo.UserIdentityKeyRepository;
import com.chat.support.repo.UserRepository;
import com.chat.support.service.E2EEService;
import com.chat.support.util.SignalProtocolHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.signal.libsignal.protocol.IdentityKey;
import org.signal.libsignal.protocol.IdentityKeyPair;
import org.signal.libsignal.protocol.InvalidKeyException;
import org.signal.libsignal.protocol.SessionBuilder;
import org.signal.libsignal.protocol.SessionCipher;
import org.signal.libsignal.protocol.SignalProtocolAddress;
import org.signal.libsignal.protocol.ecc.Curve;
import org.signal.libsignal.protocol.ecc.ECKeyPair;
import org.signal.libsignal.protocol.ecc.ECPublicKey;
import org.signal.libsignal.protocol.message.CiphertextMessage;
import org.signal.libsignal.protocol.message.PreKeySignalMessage;
import org.signal.libsignal.protocol.message.SignalMessage;
import org.signal.libsignal.protocol.state.PreKeyBundle;
import org.signal.libsignal.protocol.state.SignalProtocolStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class E2EEServiceImp implements E2EEService {

    private final PreKeyRepository preKeyRepository;
    private final SignedPreKeyRepository signedPreKeyRepository;
    private final SessionRepository sessionRepository;
    private final UserRepository userRepository;
    private final UserIdentityKeyRepository identityKeyRepository;
    private final SignalProtocolHelper signalHelper;

    private static final int PREKEY_COUNT = 100;

    @Override
    @Transactional
    public Mono<Void> generatePreKeys(Long userId) {
        return Mono.fromCallable(() -> {
            log.info("[E2EE] Generating prekeys for userId={}", userId);

            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ApisException("User not found", ApplicationConstant.NOT_FOUND_CODE));

            SecureRandom random = new SecureRandom();

            // Generate Identity Key Pair (persisted in database)
            IdentityKeyStoreImpl identityKeyStore = new IdentityKeyStoreImpl(
                user, signalHelper, identityKeyRepository
            );
            IdentityKeyPair identityKeyPair = identityKeyStore.getIdentityKeyPair();
            log.info("[E2EE] Identity key pair generated/loaded for userId={}", userId);

            // Generate and save 100 one-time prekeys
            int generatedCount = 0;
            for (int i = 0; i < PREKEY_COUNT; i++) {
                int preKeyId = random.nextInt(1000000);
                ECKeyPair keyPair = Curve.generateKeyPair();

                PreKey preKey = PreKey.builder()
                        .user(user)
                        .preKeyId(preKeyId)
                        .publicKey(Base64.getEncoder().encodeToString(keyPair.getPublicKey().serialize()))
                        .privateKey(Base64.getEncoder().encodeToString(keyPair.getPrivateKey().serialize()))
                        .isUsed(false)
                        .build();

                preKeyRepository.save(preKey);
                generatedCount++;
            }

            // Generate signed prekey
            int signedPreKeyId = random.nextInt(1000000);
            ECKeyPair signedPreKeyPair = Curve.generateKeyPair();
            
            // Sign with identity key
            byte[] signature = Curve.calculateSignature(
                    identityKeyPair.getPrivateKey(),
                    signedPreKeyPair.getPublicKey().serialize()
            );

            SignedPreKey signedPreKey = SignedPreKey.builder()
                    .user(user)
                    .signedPreKeyId(signedPreKeyId)
                    .publicKey(Base64.getEncoder().encodeToString(signedPreKeyPair.getPublicKey().serialize()))
                    .privateKey(Base64.getEncoder().encodeToString(signedPreKeyPair.getPrivateKey().serialize()))
                    .signature(Base64.getEncoder().encodeToString(signature))
                    .isUsed(false)
                    .build();

            signedPreKeyRepository.save(signedPreKey);

            log.info("[E2EE] Generated {} prekeys + 1 signed prekey for userId={}", generatedCount, userId);
            return userId;
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    @Override
    public Mono<PreKeyBundleResponse> getPreKeyBundle(Long userId) {
        return Mono.fromCallable(() -> {
            log.info("[E2EE] Fetching prekey bundle for userId={}", userId);

            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ApisException("User not found", ApplicationConstant.NOT_FOUND_CODE));

            // Get an unused prekey
            List<PreKey> availablePreKeys = preKeyRepository.findByUserAndIsUsedFalse(user);
            if (availablePreKeys.isEmpty()) {
                throw new ApisException("No prekeys available. Please call /api/e2ee/keys/generate first.", 
                    ApplicationConstant.NOT_FOUND_CODE);
            }

            PreKey preKey = availablePreKeys.get(0);

            // Get latest signed prekey
            SignedPreKey signedPreKey = signedPreKeyRepository
                    .findFirstByUserOrderBySignedPreKeyIdDesc(user)
                    .orElseThrow(() -> new ApisException("No signed prekey found", ApplicationConstant.NOT_FOUND_CODE));

            // Get identity key from database
            IdentityKey identityKey = identityKeyRepository.findByUser(user)
                    .map(ik -> {
                        try {
                            byte[] publicKeyBytes = Base64.getDecoder().decode(ik.getPublicKey());
                            ECPublicKey publicKey = Curve.decodePoint(publicKeyBytes, 0);
                            return new IdentityKey(publicKey);
                        } catch (InvalidKeyException e) {
                            throw new RuntimeException("Failed to decode identity key", e);
                        }
                    })
                    .orElseThrow(() -> new ApisException("Identity key not found", ApplicationConstant.NOT_FOUND_CODE));

            return PreKeyBundleResponse.builder()
                    .userId(userId)
                    .preKeyId(preKey.getPreKeyId())
                    .preKeyPublic(preKey.getPublicKey())
                    .signedPreKeyId(signedPreKey.getSignedPreKeyId())
                    .signedPreKeyPublic(signedPreKey.getPublicKey())
                    .signedPreKeySignature(signedPreKey.getSignature())
                    .identityKey(Base64.getEncoder().encodeToString(identityKey.getPublicKey().serialize()))
                    .build();
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    @Transactional
    public Mono<EncryptedMessageResponse> encryptMessage(EncryptMessageRequest request) {
        return Mono.fromCallable(() -> {
            log.info("============================================================");
            log.info("[E2EE] ========== ENCRYPT SERVICE START ==========");
            log.info("[E2EE] Encrypting message for sender={} recipient={}",
                    request.getSenderId(), request.getRecipientId());
            log.info("[E2EE] Request preKeyId: {}", request.getPreKeyId());
            log.info("[E2EE] Message: {}", request.getMessage());

            User sender = userRepository.findById(request.getSenderId())
                    .orElseThrow(() -> {
                        log.error("[E2EE] Sender not found: senderId={}", request.getSenderId());
                        return new ApisException("Sender not found", ApplicationConstant.NOT_FOUND_CODE);
                    });
            log.info("[E2EE] Sender found: id={}, name={}", sender.getId(), sender.getName());

            User recipient = userRepository.findById(request.getRecipientId())
                    .orElseThrow(() -> {
                        log.error("[E2EE] Recipient not found: recipientId={}", request.getRecipientId());
                        return new ApisException("Recipient not found", ApplicationConstant.NOT_FOUND_CODE);
                    });
            log.info("[E2EE] Recipient found: id={}, name={}", recipient.getId(), recipient.getName());

            // Get recipient's prekey bundle from DB
            log.info("[E2EE] Looking up PreKey: userId={} preKeyId={}", recipient.getId(), request.getPreKeyId());
            PreKey preKey = preKeyRepository.findByUserAndPreKeyId(recipient, request.getPreKeyId())
                    .orElseThrow(() -> {
                        log.error("[E2EE] PreKey NOT FOUND: userId={} preKeyId={}", recipient.getId(), request.getPreKeyId());
                        log.error("[E2EE] Available prekeys for this user:");
                        preKeyRepository.findByUser(recipient).forEach(pk -> 
                            log.error("[E2EE]   - preKeyId={}, isUsed={}", pk.getPreKeyId(), pk.isUsed())
                        );
                        return new ApisException("PreKey not found", ApplicationConstant.NOT_FOUND_CODE);
                    });
            log.info("[E2EE] PreKey found: id={}, preKeyId={}, isUsed={}", 
                    preKey.getId(), preKey.getPreKeyId(), preKey.isUsed());

            SignedPreKey signedPreKey = signedPreKeyRepository
                    .findFirstByUserOrderBySignedPreKeyIdDesc(recipient)
                    .orElseThrow(() -> {
                        log.error("[E2EE] SignedPreKey NOT FOUND: userId={}", recipient.getId());
                        return new ApisException("SignedPreKey not found", ApplicationConstant.NOT_FOUND_CODE);
                    });
            log.info("[E2EE] SignedPreKey found: id={}, signedPreKeyId={}", 
                    signedPreKey.getId(), signedPreKey.getSignedPreKeyId());

            // Decode keys
            ECPublicKey preKeyPublic = Curve.decodePoint(Base64.getDecoder().decode(preKey.getPublicKey()), 0);
            ECPublicKey signedPreKeyPublic = Curve.decodePoint(Base64.getDecoder().decode(signedPreKey.getPublicKey()), 0);
            byte[] signature = Base64.getDecoder().decode(signedPreKey.getSignature());

            // Get recipient's identity key
            IdentityKey identityKey = identityKeyRepository.findByUser(recipient)
                    .map(ik -> {
                        try {
                            byte[] publicKeyBytes = Base64.getDecoder().decode(ik.getPublicKey());
                            ECPublicKey publicKey = Curve.decodePoint(publicKeyBytes, 0);
                            return new IdentityKey(publicKey);
                        } catch (InvalidKeyException e) {
                            throw new RuntimeException("Failed to decode identity key", e);
                        }
                    })
                    .orElseThrow(() -> new ApisException("Recipient identity key not found", ApplicationConstant.NOT_FOUND_CODE));

            // Create PreKeyBundle for X3DH key agreement
            log.info("[E2EE] Creating PreKeyBundle...");
            log.info("[E2EE]   - preKeyId (from DB): {}", preKey.getPreKeyId());
            log.info("[E2EE]   - signedPreKeyId (from DB): {}", signedPreKey.getSignedPreKeyId());
            log.info("[E2EE]   - identityKey: {}", Base64.getEncoder().encodeToString(identityKey.getPublicKey().serialize()));

            // Get recipient's identity key entity (contains registrationId)
            UserIdentityKey identityKeyEntity = identityKeyRepository.findByUser(recipient)
                    .orElseThrow(() -> new ApisException("Recipient identity key not found",
                            ApplicationConstant.NOT_FOUND_CODE));

            int registrationId = identityKeyEntity.getRegistrationId();
            log.info("[E2EE]   - registrationId: {}", registrationId);

            // For libsignal-server 0.42.0, PreKeyBundle constructor:
            // PreKeyBundle(int registrationId, int deviceId, Integer preKeyId, ECPublicKey preKeyPublic, 
            //              int signedPreKeyId, ECPublicKey signedPreKeyPublic, byte[] signature, IdentityKey identityKey)
            // Use null for preKeyId to indicate no one-time prekey (will use signed prekey only)
            // OR use actual preKeyId for one-time prekey
            PreKeyBundle preKeyBundle = new PreKeyBundle(
                    registrationId,                    // 1st: registrationId
                    1,                                 // 2nd: deviceId (1 = first device)
                    preKey.getPreKeyId(),              // 3rd: preKeyId (one-time prekey ID)
                    preKeyPublic,                      // 4th: preKeyPublic
                    signedPreKey.getSignedPreKeyId(),  // 5th: signedPreKeyId
                    signedPreKeyPublic,                // 6th: signedPreKeyPublic
                    signature,                         // 7th: signature
                    identityKey                        // 8th: identityKey
            );

            log.info("[E2EE] PreKeyBundle created:");
            log.info("[E2EE]   - bundle.getPreKeyId(): {}", preKeyBundle.getPreKeyId());
            log.info("[E2EE]   - bundle.getSignedPreKeyId(): {}", preKeyBundle.getSignedPreKeyId());
            log.info("[E2EE]   - bundle.getRegistrationId(): {}", preKeyBundle.getRegistrationId());
            log.info("[E2EE]   - bundle.getIdentityKey(): {}", preKeyBundle.getIdentityKey() != null ? "present" : "null");
            log.info("[E2EE]   - bundle.getPreKeyPublic(): {}", preKeyBundle.getPreKey() != null ? "present" : "null");
            log.info("[E2EE]   - bundle.getSignedPreKeyPublic(): {}", preKeyBundle.getSignedPreKey() != null ? "present" : "null");

            // Create SignalProtocolStore for sender
            SignalProtocolStore senderStore = createSignalProtocolStore(sender);

            // Create SessionCipher for encryption
            SignalProtocolAddress recipientAddress = new SignalProtocolAddress(recipient.getId().toString(), 1);
            SessionCipher sessionCipher = new SessionCipher(senderStore, recipientAddress);

            // Build session if it doesn't exist (X3DH key agreement)
            if (!senderStore.containsSession(recipientAddress)) {
                log.info("[E2EE] No session found for recipient={}, building session via X3DH", request.getRecipientId());
                log.info("[E2EE] SessionBuilder.process() - About to process PreKeyBundle with preKeyId={}", preKeyBundle.getPreKeyId());
                
                SessionBuilder sessionBuilder = new SessionBuilder(senderStore, recipientAddress);
                sessionBuilder.process(preKeyBundle);
                
                log.info("[E2EE] Session established successfully for recipient={}", request.getRecipientId());
                
                // Verify session was created correctly
                boolean sessionExists = senderStore.containsSession(recipientAddress);
                log.info("[E2EE] Session exists after process(): {}", sessionExists);
                log.info("[E2EE] Session established successfully with preKeyId={} and signedPreKeyId={}", 
                        preKeyBundle.getPreKeyId(), preKeyBundle.getSignedPreKeyId());
            } else {
                log.info("[E2EE] Session already exists for recipient={}", request.getRecipientId());
            }

            // Encrypt message using Signal Protocol (X3DH + Double Ratchet)
            byte[] messageBytes = request.getMessage().getBytes(StandardCharsets.UTF_8);
            CiphertextMessage ciphertext = sessionCipher.encrypt(messageBytes);

            // Determine message type
            String messageType = ciphertext.getType() == CiphertextMessage.PREKEY_TYPE
                    ? "PREKEY_MESSAGE"  // First message (uses X3DH)
                    : "NORMAL_MESSAGE"; // Subsequent messages (uses Double Ratchet)

            // Serialize and encode
            String encryptedBase64 = Base64.getEncoder().encodeToString(ciphertext.serialize());

            // Mark prekey as used if this is a prekey message
            if (ciphertext.getType() == CiphertextMessage.PREKEY_TYPE) {
                markPreKeyAsUsed(recipient.getId(), preKey.getPreKeyId()).block();
            }

            log.info("[E2EE] Message encrypted successfully with SessionCipher type={}", messageType);
            log.info("[E2EE] ========== ENCRYPT SERVICE COMPLETED ==========");
            log.info("============================================================");

            return EncryptedMessageResponse.builder()
                    .encryptedMessage(encryptedBase64)
                    .preKeyId(request.getPreKeyId())
                    .messageType(messageType)
                    .build();
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<String> decryptMessage(Long recipientId, String encryptedMessage) {
        return Mono.fromCallable(() -> {
            log.info("============================================================");
            log.info("[E2EE] ========== DECRYPT SERVICE START ==========");
            log.info("[E2EE] Decrypting message for recipientId={}", recipientId);
            log.info("[E2EE] Encrypted message (base64): {}", encryptedMessage);

            // Step 1: Fetch recipient from database
            log.info("[E2EE] Step 1: Fetching recipient user from database...");
            User recipient = userRepository.findById(recipientId)
                    .orElseThrow(() -> {
                        log.error("[E2EE] Recipient user not found in database: recipientId={}", recipientId);
                        return new ApisException("Recipient not found", ApplicationConstant.NOT_FOUND_CODE);
                    });
            log.info("[E2EE] Recipient found: id={}, name={}, phone={}", recipient.getId(), recipient.getName(), recipient.getPhone());

            // Step 2: Create SignalProtocolStore
            log.info("[E2EE] Step 2: Creating SignalProtocolStore for recipient...");
            SignalProtocolStore recipientStore = createSignalProtocolStore(recipient);
            log.info("[E2EE] SignalProtocolStore created successfully");

            // Step 3: Get/load identity key pair
            log.info("[E2EE] Step 3: Loading/generating identity key pair...");
            IdentityKeyPair identityKeyPair = recipientStore.getIdentityKeyPair();
            log.info("[E2EE] Recipient identity key pair loaded/generated");
            log.info("[E2EE] Identity public key fingerprint: {}", 
                    identityKeyPair.getPublicKey().getFingerprint());

            // Step 4: Check if signed pre-key exists
            log.info("[E2EE] Step 4: Checking for signed pre-key...");
            boolean hasSignedPreKey = signedPreKeyRepository
                    .findFirstByUserOrderBySignedPreKeyIdDesc(recipient)
                    .isPresent();

            if (!hasSignedPreKey) {
                log.warn("[E2EE] ⚠️ Recipient has NO signed pre-key. Decryption may fail!");
                log.warn("[E2EE] ⚠️ Please call /api/e2ee/keys/generate first to generate prekeys");
            } else {
                log.info("[E2EE] Signed pre-key found: OK");
            }

            // Step 5: Decode encrypted message
            log.info("[E2EE] Step 5: Decoding base64 encrypted message...");
            byte[] encryptedBytes = Base64.getDecoder().decode(encryptedMessage);
            log.info("[E2EE] Encrypted message decoded: length={} bytes", encryptedBytes.length);
            log.info("[E2EE] Encrypted bytes (hex): {}", bytesToHex(encryptedBytes, 32));

            // Step 6: Try to decrypt as PreKeySignalMessage
            log.info("[E2EE] Step 6: Attempting decryption as PreKeySignalMessage...");
            String decryptedMessage;

            try {
                log.info("[E2EE] Creating PreKeySignalMessage from encrypted bytes...");
                PreKeySignalMessage preKeyMessage = new PreKeySignalMessage(encryptedBytes);
                log.info("[E2EE] PreKeySignalMessage created successfully");
                log.info("[E2EE] PreKeySignalMessage details: version={}, preKeyId={}, registrationId={}",
                        preKeyMessage.getMessageVersion(), 
                        preKeyMessage.getPreKeyId(),
                        preKeyMessage.getRegistrationId());

                // Create session cipher - the decrypt will establish the session via X3DH
                log.info("[E2EE] Creating SessionCipher for address={}.1", recipientId);
                SessionCipher sessionCipher = new SessionCipher(
                        recipientStore,
                        new SignalProtocolAddress(recipientId.toString(), 1)
                );
                log.info("[E2EE] SessionCipher created");

                // Check if session already exists
                SignalProtocolAddress address = new SignalProtocolAddress(recipientId.toString(), 1);
                boolean hasSession = recipientStore.containsSession(address);
                log.info("[E2EE] Session exists for recipient: {}", hasSession);

                log.info("[E2EE] Decrypting PreKeySignalMessage...");
                byte[] decrypted = sessionCipher.decrypt(preKeyMessage);
                decryptedMessage = new String(decrypted, StandardCharsets.UTF_8);
                log.info("[E2EE] ✅ Decryption successful as PREKEY_MESSAGE");
                log.info("[E2EE] Decrypted message: {}", decryptedMessage);
                log.info("[E2EE] Decrypted bytes length: {}", decrypted.length);

            } catch (RuntimeException e) {
                log.error("[E2EE] ❌ PreKey decryption failed: {}", e.getMessage(), e);
                // PreKey not found - sender needs to fetch fresh prekey bundle
                if (e.getMessage() != null && e.getMessage().contains("PreKey") && e.getMessage().contains("not found")) {
                    log.error("[E2EE] ⚠️ PreKey NOT FOUND in database");
                    log.error("[E2EE] ⚠️ This means the sender used a prekey that was already consumed");
                    log.error("[E2EE] ⚠️ SOLUTION: Sender must fetch fresh prekey bundle from /api/e2ee/keys/{userId}");
                    throw new ApisException("PreKey not found. Sender must fetch fresh prekey bundle from /api/e2ee/keys/{userId}",
                        ApplicationConstant.BAD_REQUEST_CODE);
                }
                log.error("[E2EE] Re-throwing RuntimeException");
                throw e;
            } catch (InvalidKeyException e) {
                log.info("[E2EE] Not a PreKey message (InvalidKeyException): {}", e.getMessage());
                log.info("[E2EE] Trying decryption as normal SignalMessage...");
                
                // Not a prekey message, try normal SignalMessage
                log.info("[E2EE] Creating SignalMessage from encrypted bytes...");
                SignalMessage signalMessage = new SignalMessage(encryptedBytes);
                log.info("[E2EE] SignalMessage created: version={}, counter={}", 
                        signalMessage.getMessageVersion(), signalMessage.getCounter());

                SessionCipher sessionCipher = new SessionCipher(
                        recipientStore,
                        new SignalProtocolAddress(recipientId.toString(), 1)
                );

                // Check if session exists
                SignalProtocolAddress address = new SignalProtocolAddress(recipientId.toString(), 1);
                boolean hasSession = recipientStore.containsSession(address);
                log.info("[E2EE] Session exists for SignalMessage decryption: {}", hasSession);
                
                if (!hasSession) {
                    log.error("[E2EE] ❌ No session exists and this is not a PreKey message - decryption will fail!");
                }

                log.info("[E2EE] Decrypting SignalMessage...");
                byte[] decrypted = sessionCipher.decrypt(signalMessage);
                decryptedMessage = new String(decrypted, StandardCharsets.UTF_8);
                log.info("[E2EE] ✅ Decryption successful as NORMAL_MESSAGE");
                log.info("[E2EE] Decrypted message: {}", decryptedMessage);
            } catch (Exception e) {
                log.error("[E2EE] ❌ Unexpected exception during decryption: {}", e.getMessage(), e);
                throw e;
            }

            log.info("[E2EE] ========== DECRYPT SERVICE COMPLETED ==========");
            log.info("============================================================");
            return decryptedMessage;
        }).subscribeOn(Schedulers.boundedElastic());
    }



    @Override
    @Transactional
    public Mono<Void> markPreKeyAsUsed(Long userId, Integer preKeyId) {
        return Mono.fromRunnable(() -> {
            log.info("[E2EE] Marking prekey as used userId={} preKeyId={}", userId, preKeyId);

            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ApisException("User not found", ApplicationConstant.NOT_FOUND_CODE));

            preKeyRepository.markAsUsed(user, preKeyId);
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    // Helper method to create SignalProtocolStore
    private SignalProtocolStore createSignalProtocolStore(User user) {
        return new SignalProtocolStoreImpl(
                user,
                signalHelper,
                preKeyRepository,
                signedPreKeyRepository,
                sessionRepository,
                identityKeyRepository
        );
    }

    // Helper method to convert bytes to hex string (for logging)
    private String bytesToHex(byte[] bytes, int maxBytes) {
        StringBuilder sb = new StringBuilder();
        int len = Math.min(bytes.length, maxBytes);
        for (int i = 0; i < len; i++) {
            sb.append(String.format("%02x", bytes[i]));
            if (i < len - 1) sb.append(" ");
        }
        if (bytes.length > maxBytes) {
            sb.append(" ... (").append(bytes.length).append(" bytes total)");
        }
        return sb.toString();
    }
}
