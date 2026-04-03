package com.chat.support.entities.e2ee;

import com.chat.support.entities.PreKey;
import com.chat.support.entities.User;
import com.chat.support.repo.PreKeyRepository;
import com.chat.support.util.SignalProtocolHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.signal.libsignal.protocol.ecc.Curve;
import org.signal.libsignal.protocol.ecc.ECKeyPair;
import org.signal.libsignal.protocol.state.PreKeyRecord;
import org.signal.libsignal.protocol.state.PreKeyStore;

import java.util.Base64;
import java.util.Optional;

/**
 * PreKey Store Implementation
 */
@Slf4j
@RequiredArgsConstructor
public class PreKeyStoreImpl implements PreKeyStore {

    private final SignalProtocolHelper signalHelper;
    private final PreKeyRepository preKeyRepository;
    private final User user;

    @Override
    public PreKeyRecord loadPreKey(int preKeyId) {
        log.info("------------------------------------------------------------");
        log.info("[PreKeyStore] ========== LOAD PREKEY START ==========");
        log.info("[PreKeyStore] Loading prekey {} for user={}", preKeyId, user.getId());
        log.info("[PreKeyStore] Searching in database for user={} and preKeyId={}", user.getId(), preKeyId);
        
        try {
            // Load from database for this specific user
            Optional<PreKey> preKeyOpt = preKeyRepository.findByUserAndPreKeyId(user, preKeyId);

            if (preKeyOpt.isPresent()) {
                PreKey preKey = preKeyOpt.get();
                log.info("[PreKeyStore] ✅ Found prekey {} in database for user={}", preKeyId, user.getId());
                log.info("[PreKeyStore] PreKey details: id={}, isUsed={}, publicKey (first 20 chars)={}", 
                        preKey.getId(), preKey.isUsed(), 
                        preKey.getPublicKey() != null ? preKey.getPublicKey().substring(0, Math.min(20, preKey.getPublicKey().length())) : "null");

                // For one-time prekeys used in encryption (recipient's side),
                // we only need the private key to decrypt
                byte[] privateKeyBytes = Base64.getDecoder().decode(preKey.getPrivateKey());
                org.signal.libsignal.protocol.ecc.ECPrivateKey privateKey =
                    Curve.decodePrivatePoint(privateKeyBytes);

                // Generate public key from private key (or load from DB if stored)
                byte[] publicKeyBytes = Base64.getDecoder().decode(preKey.getPublicKey());
                org.signal.libsignal.protocol.ecc.ECPublicKey publicKey =
                    Curve.decodePoint(publicKeyBytes, 0);

                ECKeyPair keyPair = new ECKeyPair(publicKey, privateKey);
                PreKeyRecord record = new PreKeyRecord(preKey.getPreKeyId(), keyPair);
                log.info("[PreKeyStore] ✅ Loaded prekey {} from database successfully", preKeyId);
                log.info("[PreKeyStore] ========== LOAD PREKEY COMPLETED ==========");
                log.info("------------------------------------------------------------");
                return record;
            } else {
                // Do NOT generate new keypair - the message was encrypted with a specific prekey
                // that must exist. If missing, sender needs to fetch fresh prekey bundle.
                log.error("[PreKeyStore] ❌ PreKey {} NOT FOUND for user={}", preKeyId, user.getId());
                log.error("[PreKeyStore] ⚠️ This prekey was used to encrypt the message but is not in database");
                log.error("[PreKeyStore] ⚠️ Possible causes:");
                log.error("[PreKeyStore]    1. Prekey was already consumed (one-time use)");
                log.error("[PreKeyStore]    2. Prekey was never generated (sender should fetch fresh bundle)");
                log.error("[PreKeyStore]    3. Database issue");
                log.error("[PreKeyStore] ⚠️ SOLUTION: Sender must fetch fresh prekey bundle from /api/e2ee/keys/{userId}");
                log.error("[PreKeyStore] ========== LOAD PREKEY FAILED ==========");
                log.error("------------------------------------------------------------");
                throw new RuntimeException("PreKey " + preKeyId + " not found for user " + user.getId());
            }
        } catch (Exception e) {
            log.error("[PreKeyStore] ❌ Exception loading prekey {}: {}", preKeyId, e.getMessage(), e);
            log.error("[PreKeyStore] ========== LOAD PREKEY FAILED (EXCEPTION) ==========");
            log.error("------------------------------------------------------------");
            throw new RuntimeException("Failed to load prekey: " + e.getMessage(), e);
        }
    }

    @Override
    public void storePreKey(int preKeyId, PreKeyRecord record) {
        // Store to database (already done in service layer)
        log.debug("Storing prekey {} for user={}", preKeyId, user.getId());
    }

    @Override
    public boolean containsPreKey(int preKeyId) {
        return preKeyRepository.findByUserAndPreKeyId(user, preKeyId).isPresent();
    }

    @Override
    public void removePreKey(int preKeyId) {
        // Mark as used in database
        log.debug("Removing prekey {} for user={}", preKeyId, user.getId());
    }
}
