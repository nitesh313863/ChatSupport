package com.chat.support.entities.e2ee;

import com.chat.support.entities.User;
import com.chat.support.util.SignalProtocolHelper;
import lombok.RequiredArgsConstructor;
import org.signal.libsignal.protocol.IdentityKey;
import org.signal.libsignal.protocol.IdentityKeyPair;
import org.signal.libsignal.protocol.SignalProtocolAddress;

import java.util.Optional;

/**
 * Identity Key Store - Stores user's identity key pair
 */
@RequiredArgsConstructor
public class IdentityKeyStore {

    private final User user;
    private final SignalProtocolHelper signalHelper;

    public IdentityKeyPair getIdentityKeyPair() {
        // In production, load from database or secure storage
        // For now, generate on-the-fly (should be persisted in real implementation)
        return signalHelper.generateIdentityKeyPairWrapper();
    }

    public int getLocalRegistrationId() {
        return 1; // Fixed for now, can be random
    }

    public boolean saveIdentity(SignalProtocolAddress address, IdentityKey identityKey) {
        // Save identity key to database for trust verification
        // Return true to always accept (can implement trust-on-first-use)
        return true;
    }

    public boolean isTrustedIdentity(
            SignalProtocolAddress address,
            IdentityKey identityKey,
            Direction direction
    ) {
        // Always trust for now (implement TOFU or manual verification in production)
        return true;
    }

    public enum Direction {
        SENDING,
        RECEIVING
    }
}
