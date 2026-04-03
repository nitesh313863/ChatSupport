package com.chat.support.entities.e2ee;

import com.chat.support.entities.PreKey;
import com.chat.support.entities.User;
import com.chat.support.repo.PreKeyRepository;
import com.chat.support.util.SignalProtocolHelper;
import lombok.RequiredArgsConstructor;
import org.signal.libsignal.protocol.InvalidKeyException;
import org.signal.libsignal.protocol.ecc.ECKeyPair;
import org.signal.libsignal.protocol.ecc.ECPublicKey;
import org.signal.libsignal.protocol.state.PreKeyRecord;

import java.util.Optional;

/**
 * PreKey Store - Manages one-time prekeys
 */
@RequiredArgsConstructor
public class PreKeyStore {

    private final SignalProtocolHelper signalHelper;
    private final PreKeyRepository preKeyRepository;

    public PreKeyRecord loadPreKey(int preKeyId) {
        // Load from database
        // For demo, create a new one
        try {
            ECPublicKey publicKey = signalHelper.generatePreKeyPair();
            ECKeyPair keyPair = signalHelper.generateIdentityKeyPair();
            return new PreKeyRecord(preKeyId, keyPair);
        } catch (Exception e) {
            throw new RuntimeException("Failed to load prekey", e);
        }
    }

    public void storePreKey(int preKeyId, PreKeyRecord record) {
        // Store to database (already done in service)
    }

    public boolean containsPreKey(int preKeyId) {
        return true; // Simplified
    }

    public void removePreKey(int preKeyId) {
        // Mark as used in database
    }
}
