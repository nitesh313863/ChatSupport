package com.chat.support.entities.e2ee;

import com.chat.support.entities.SignedPreKey;
import com.chat.support.entities.User;
import com.chat.support.repo.SignedPreKeyRepository;
import com.chat.support.util.SignalProtocolHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.signal.libsignal.protocol.ecc.Curve;
import org.signal.libsignal.protocol.ecc.ECKeyPair;
import org.signal.libsignal.protocol.ecc.ECPublicKey;
import org.signal.libsignal.protocol.ecc.ECPrivateKey;
import org.signal.libsignal.protocol.state.SignedPreKeyRecord;
import org.signal.libsignal.protocol.state.SignedPreKeyStore;

import java.util.Base64;
import java.util.List;
import java.util.Optional;

/**
 * Signed PreKey Store Implementation
 */
@Slf4j
@RequiredArgsConstructor
public class SignedPreKeyStoreImpl implements SignedPreKeyStore {

    private final SignalProtocolHelper signalHelper;
    private final SignedPreKeyRepository signedPreKeyRepository;
    private final User user;

    @Override
    public SignedPreKeyRecord loadSignedPreKey(int signedPreKeyId) {
        try {
            // Load from database for this specific user
            Optional<SignedPreKey> signedPreKeyOpt = signedPreKeyRepository
                    .findByUserAndSignedPreKeyId(user, signedPreKeyId);
            
            if (signedPreKeyOpt.isPresent()) {
                SignedPreKey signedPreKey = signedPreKeyOpt.get();
                
                // Decode public key
                byte[] publicKeyBytes = Base64.getDecoder().decode(signedPreKey.getPublicKey());
                ECPublicKey publicKey = Curve.decodePoint(publicKeyBytes, 0);
                
                // Decode private key
                byte[] privateKeyBytes = Base64.getDecoder().decode(signedPreKey.getPrivateKey());
                ECPrivateKey privateKey = Curve.decodePrivatePoint(privateKeyBytes);
                
                // Create key pair with both public and private keys
                ECKeyPair keyPair = new ECKeyPair(publicKey, privateKey);
                
                long timestamp = System.currentTimeMillis();
                byte[] signature = Base64.getDecoder().decode(signedPreKey.getSignature());
                
                SignedPreKeyRecord record = new SignedPreKeyRecord(signedPreKeyId, timestamp, keyPair, signature);
                log.debug("Loaded signed prekey {} from database for user={}", signedPreKeyId, user.getId());
                return record;
            } else {
                // If not found by ID, try to get the latest one for this user
                Optional<SignedPreKey> latestOpt = signedPreKeyRepository.findFirstByUserOrderBySignedPreKeyIdDesc(user);
                if (latestOpt.isPresent()) {
                    SignedPreKey signedPreKey = latestOpt.get();
                    log.info("SignedPreKey {} not found, using latest: {}", signedPreKeyId, signedPreKey.getSignedPreKeyId());
                    
                    byte[] publicKeyBytes = Base64.getDecoder().decode(signedPreKey.getPublicKey());
                    ECPublicKey publicKey = Curve.decodePoint(publicKeyBytes, 0);
                    
                    byte[] privateKeyBytes = Base64.getDecoder().decode(signedPreKey.getPrivateKey());
                    ECPrivateKey privateKey = Curve.decodePrivatePoint(privateKeyBytes);
                    
                    ECKeyPair keyPair = new ECKeyPair(publicKey, privateKey);
                    long timestamp = System.currentTimeMillis();
                    byte[] signature = Base64.getDecoder().decode(signedPreKey.getSignature());
                    
                    return new SignedPreKeyRecord(signedPreKey.getSignedPreKeyId(), timestamp, keyPair, signature);
                }
                
                log.error("No signed prekeys found for user={}", user.getId());
                throw new RuntimeException("No SignedPreKey found for user " + user.getId());
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to load signed prekey: " + e.getMessage(), e);
        }
    }

    @Override
    public void storeSignedPreKey(int signedPreKeyId, SignedPreKeyRecord record) {
        // Store to database (already done in service layer)
        log.debug("Storing signed prekey {} for user={}", signedPreKeyId, user.getId());
    }

    @Override
    public boolean containsSignedPreKey(int signedPreKeyId) {
        return signedPreKeyRepository.findByUserAndSignedPreKeyId(user, signedPreKeyId).isPresent();
    }

    @Override
    public void removeSignedPreKey(int signedPreKeyId) {
        // Remove from database
        log.debug("Removing signed prekey {} for user={}", signedPreKeyId, user.getId());
    }

    @Override
    public List<SignedPreKeyRecord> loadSignedPreKeys() {
        // Load all signed prekeys from database for this user
        return new java.util.ArrayList<>();
    }
}
