package com.chat.support.entities.e2ee;

import com.chat.support.entities.User;
import com.chat.support.repo.UserIdentityKeyRepository;
import com.chat.support.util.SignalProtocolHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.signal.libsignal.protocol.IdentityKey;
import org.signal.libsignal.protocol.IdentityKeyPair;
import org.signal.libsignal.protocol.SignalProtocolAddress;
import org.signal.libsignal.protocol.ecc.Curve;
import org.signal.libsignal.protocol.ecc.ECKeyPair;
import org.signal.libsignal.protocol.ecc.ECPrivateKey;
import org.signal.libsignal.protocol.state.IdentityKeyStore;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Identity Key Store Implementation - Production Ready
 * Stores identity keys in database for persistence
 */
@Slf4j
@RequiredArgsConstructor
public class IdentityKeyStoreImpl implements IdentityKeyStore {

    private final User user;
    private final SignalProtocolHelper signalHelper;
    private final UserIdentityKeyRepository identityKeyRepository;
    
    // Cache known identities for trust verification
    private final Map<String, IdentityKey> knownIdentities = new ConcurrentHashMap<>();
    
    private IdentityKeyPair cachedIdentityKeyPair;

    @Override
    public IdentityKeyPair getIdentityKeyPair() {
        if (cachedIdentityKeyPair != null) {
            return cachedIdentityKeyPair;
        }

        // Try to load from database
        Optional<UserIdentityKey> existingOpt = identityKeyRepository.findByUser(user);
        
        if (existingOpt.isPresent()) {
            UserIdentityKey existing = existingOpt.get();
            try {
                // Decode from database
                byte[] publicKeyBytes = Base64.getDecoder().decode(existing.getPublicKey());
                byte[] privateKeyBytes = Base64.getDecoder().decode(existing.getPrivateKey());
                
                org.signal.libsignal.protocol.ecc.ECPublicKey publicKey = Curve.decodePoint(publicKeyBytes, 0);
                ECPrivateKey privateKey = Curve.decodePrivatePoint(privateKeyBytes);
                
                IdentityKey identityKey = new IdentityKey(publicKey);
                cachedIdentityKeyPair = new IdentityKeyPair(identityKey, privateKey);
                log.debug("Loaded identity key pair from database for userId={}", user.getId());
                
            } catch (Exception e) {
                log.error("Failed to decode identity keys from database", e);
                throw new RuntimeException("Failed to load identity keys", e);
            }
        } else {
            // Generate new identity key pair
            ECKeyPair keyPair = Curve.generateKeyPair();
            int registrationId = generateRegistrationId();
            
            IdentityKey identityKey = new IdentityKey(keyPair.getPublicKey());
            cachedIdentityKeyPair = new IdentityKeyPair(identityKey, (ECPrivateKey) keyPair.getPrivateKey());
            
            // Save to database
            UserIdentityKey identityKeyEntity = UserIdentityKey.builder()
                .user(user)
                .publicKey(Base64.getEncoder().encodeToString(keyPair.getPublicKey().serialize()))
                .privateKey(Base64.getEncoder().encodeToString(keyPair.getPrivateKey().serialize()))
                .registrationId(registrationId)
                .build();
            
            identityKeyRepository.save(identityKeyEntity);
            log.info("Generated and saved new identity key pair for userId={}", user.getId());
        }

        return cachedIdentityKeyPair;
    }

    @Override
    public int getLocalRegistrationId() {
        return identityKeyRepository.findByUser(user)
            .map(UserIdentityKey::getRegistrationId)
            .orElseGet(this::generateRegistrationId);
    }

    @Override
    public boolean saveIdentity(SignalProtocolAddress address, IdentityKey identityKey) {
        log.debug("Saving identity for address={}", address);
        knownIdentities.put(address.toString(), identityKey);
        return true;
    }

    @Override
    public IdentityKey getIdentity(SignalProtocolAddress address) {
        return knownIdentities.get(address.toString());
    }

    @Override
    public boolean isTrustedIdentity(
            SignalProtocolAddress address,
            IdentityKey identityKey,
            Direction direction
    ) {
        IdentityKey stored = knownIdentities.get(address.toString());
        
        if (stored == null) {
            // First time - Trust On First Use (TOFU)
            log.info("New identity trusted (TOFU) for address={}", address);
            knownIdentities.put(address.toString(), identityKey);
            return true;
        }
        
        // Verify it matches stored identity
        boolean trusted = stored.equals(identityKey);
        if (!trusted) {
            log.warn("Identity mismatch for address={} - Possible MITM attack!", address);
        }
        
        return trusted;
    }
    
    private int generateRegistrationId() {
        SecureRandom random = new SecureRandom();
        return random.nextInt(0x3FFF) + 1; // 14-bit registration ID
    }
}
