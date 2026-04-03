package com.chat.support.entities.e2ee;

import com.chat.support.entities.SignedPreKey;
import com.chat.support.entities.User;
import com.chat.support.repo.SignedPreKeyRepository;
import com.chat.support.util.SignalProtocolHelper;
import lombok.RequiredArgsConstructor;
import org.signal.libsignal.protocol.InvalidKeyException;
import org.signal.libsignal.protocol.ecc.ECKeyPair;
import org.signal.libsignal.protocol.ecc.ECPublicKey;
import org.signal.libsignal.protocol.state.SignedPreKeyRecord;

import java.util.Date;

/**
 * Signed PreKey Store - Manages signed prekeys
 */
@RequiredArgsConstructor
public class SignedPreKeyStore {

    private final SignalProtocolHelper signalHelper;
    private final SignedPreKeyRepository signedPreKeyRepository;

    public SignedPreKeyRecord loadSignedPreKey(int signedPreKeyId) {
        try {
            // Generate new signed prekey record
            ECKeyPair keyPair = signalHelper.generateIdentityKeyPair();
            long timestamp = System.currentTimeMillis();
            byte[] signature = new byte[64]; // Dummy signature for demo
            
            return new SignedPreKeyRecord(signedPreKeyId, timestamp, keyPair, signature);
        } catch (Exception e) {
            throw new RuntimeException("Failed to load signed prekey", e);
        }
    }

    public void storeSignedPreKey(int signedPreKeyId, SignedPreKeyRecord record) {
        // Store to database (already done in service)
    }

    public boolean containsSignedPreKey(int signedPreKeyId) {
        return true; // Simplified
    }
}
