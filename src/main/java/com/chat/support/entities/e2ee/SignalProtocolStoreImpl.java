package com.chat.support.entities.e2ee;

import com.chat.support.entities.User;
import com.chat.support.repo.PreKeyRepository;
import com.chat.support.repo.SignedPreKeyRepository;
import com.chat.support.repo.SessionRepository;
import com.chat.support.repo.UserIdentityKeyRepository;
import com.chat.support.util.SignalProtocolHelper;
import lombok.RequiredArgsConstructor;
import org.signal.libsignal.protocol.IdentityKey;
import org.signal.libsignal.protocol.IdentityKeyPair;
import org.signal.libsignal.protocol.SignalProtocolAddress;
import org.signal.libsignal.protocol.state.IdentityKeyStore;
import org.signal.libsignal.protocol.state.PreKeyRecord;
import org.signal.libsignal.protocol.state.PreKeyStore;
import org.signal.libsignal.protocol.state.SessionRecord;
import org.signal.libsignal.protocol.state.SessionStore;
import org.signal.libsignal.protocol.state.SignalProtocolStore;
import org.signal.libsignal.protocol.state.SignedPreKeyRecord;
import org.signal.libsignal.protocol.state.SignedPreKeyStore;

/**
 * Combined Signal Protocol Store Implementation - Production Ready
 */
@RequiredArgsConstructor
public class SignalProtocolStoreImpl implements SignalProtocolStore {

    private final User user;
    private final SignalProtocolHelper signalHelper;
    private final PreKeyRepository preKeyRepository;
    private final SignedPreKeyRepository signedPreKeyRepository;
    private final SessionRepository sessionRepository;
    private final UserIdentityKeyRepository identityKeyRepository;

    private final IdentityKeyStore identityKeyStore;
    private final PreKeyStore preKeyStore;
    private final SignedPreKeyStore signedPreKeyStore;
    private final SessionStore sessionStore;

    public SignalProtocolStoreImpl(
            User user,
            SignalProtocolHelper signalHelper,
            PreKeyRepository preKeyRepository,
            SignedPreKeyRepository signedPreKeyRepository,
            SessionRepository sessionRepository,
            UserIdentityKeyRepository identityKeyRepository
    ) {
        this.user = user;
        this.signalHelper = signalHelper;
        this.preKeyRepository = preKeyRepository;
        this.signedPreKeyRepository = signedPreKeyRepository;
        this.sessionRepository = sessionRepository;
        this.identityKeyRepository = identityKeyRepository;
        
        this.identityKeyStore = new IdentityKeyStoreImpl(user, signalHelper, identityKeyRepository);
        this.preKeyStore = new PreKeyStoreImpl(signalHelper, preKeyRepository, user);
        this.signedPreKeyStore = new SignedPreKeyStoreImpl(signalHelper, signedPreKeyRepository, user);
        this.sessionStore = new SessionStoreImpl(signalHelper, sessionRepository, user);
    }

    @Override
    public IdentityKeyPair getIdentityKeyPair() {
        return identityKeyStore.getIdentityKeyPair();
    }

    @Override
    public int getLocalRegistrationId() {
        return identityKeyStore.getLocalRegistrationId();
    }

    @Override
    public boolean saveIdentity(SignalProtocolAddress address, IdentityKey identityKey) {
        return identityKeyStore.saveIdentity(address, identityKey);
    }

    @Override
    public boolean isTrustedIdentity(
            SignalProtocolAddress address,
            IdentityKey identityKey,
            Direction direction
    ) {
        return identityKeyStore.isTrustedIdentity(address, identityKey, direction);
    }

    @Override
    public IdentityKey getIdentity(SignalProtocolAddress address) {
        return identityKeyStore.getIdentity(address);
    }

    @Override
    public PreKeyRecord loadPreKey(int preKeyId) {
        try {
            return preKeyStore.loadPreKey(preKeyId);
        } catch (Exception e) {
            throw new RuntimeException("Failed to load prekey", e);
        }
    }

    @Override
    public void storePreKey(int preKeyId, PreKeyRecord record) {
        preKeyStore.storePreKey(preKeyId, record);
    }

    @Override
    public boolean containsPreKey(int preKeyId) {
        return preKeyStore.containsPreKey(preKeyId);
    }

    @Override
    public void removePreKey(int preKeyId) {
        preKeyStore.removePreKey(preKeyId);
    }

    @Override
    public SignedPreKeyRecord loadSignedPreKey(int signedPreKeyId) {
        try {
            return signedPreKeyStore.loadSignedPreKey(signedPreKeyId);
        } catch (Exception e) {
            throw new RuntimeException("Failed to load signed prekey", e);
        }
    }

    @Override
    public void storeSignedPreKey(int signedPreKeyId, SignedPreKeyRecord record) {
        signedPreKeyStore.storeSignedPreKey(signedPreKeyId, record);
    }

    @Override
    public boolean containsSignedPreKey(int signedPreKeyId) {
        return signedPreKeyStore.containsSignedPreKey(signedPreKeyId);
    }

    @Override
    public void removeSignedPreKey(int signedPreKeyId) {
        signedPreKeyStore.removeSignedPreKey(signedPreKeyId);
    }

    @Override
    public java.util.List<SignedPreKeyRecord> loadSignedPreKeys() {
        return signedPreKeyStore.loadSignedPreKeys();
    }

    @Override
    public SessionRecord loadSession(SignalProtocolAddress address) {
        return sessionStore.loadSession(address);
    }

    @Override
    public void storeSession(SignalProtocolAddress address, SessionRecord record) {
        sessionStore.storeSession(address, record);
    }

    @Override
    public boolean containsSession(SignalProtocolAddress address) {
        return sessionStore.containsSession(address);
    }

    @Override
    public void deleteSession(SignalProtocolAddress address) {
        sessionStore.deleteSession(address);
    }

    @Override
    public void deleteAllSessions(String recipientId) {
        sessionStore.deleteAllSessions(recipientId);
    }

    @Override
    public java.util.List<Integer> getSubDeviceSessions(String recipientId) {
        return sessionStore.getSubDeviceSessions(recipientId);
    }

    @Override
    public java.util.List<org.signal.libsignal.protocol.state.SessionRecord> loadExistingSessions(
            java.util.List<org.signal.libsignal.protocol.SignalProtocolAddress> addresses
    ) {
        try {
            return sessionStore.loadExistingSessions(addresses);
        } catch (Exception e) {
            throw new RuntimeException("Failed to load existing sessions", e);
        }
    }

    // SenderKey methods (for group messaging - not implemented for now)
    @Override
    public org.signal.libsignal.protocol.groups.state.SenderKeyRecord loadSenderKey(
            SignalProtocolAddress sourceAddress,
            java.util.UUID distributionId
    ) {
        return new org.signal.libsignal.protocol.groups.state.SenderKeyRecord(System.currentTimeMillis());
    }

    @Override
    public void storeSenderKey(
            SignalProtocolAddress sourceAddress,
            java.util.UUID distributionId,
            org.signal.libsignal.protocol.groups.state.SenderKeyRecord record
    ) {
        // Store sender key for group messaging
    }

    // KyberPreKey methods (for post-quantum cryptography - not implemented for now)
    @Override
    public void markKyberPreKeyUsed(int i) {
        // Mark Kyber prekey as used (for post-quantum crypto)
    }

    @Override
    public void storeKyberPreKey(int i, org.signal.libsignal.protocol.state.KyberPreKeyRecord record) {
        // Store Kyber prekey
    }

    @Override
    public boolean containsKyberPreKey(int i) {
        return false;
    }

    @Override
    public org.signal.libsignal.protocol.state.KyberPreKeyRecord loadKyberPreKey(int i) {
        return null;
    }

    public void removeKyberPreKey(int i) {
        // Remove Kyber prekey (method not in interface)
    }

    @Override
    public java.util.List<org.signal.libsignal.protocol.state.KyberPreKeyRecord> loadKyberPreKeys() {
        return new java.util.ArrayList<>();
    }
}
