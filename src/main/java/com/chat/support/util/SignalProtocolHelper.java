package com.chat.support.util;

import lombok.extern.slf4j.Slf4j;
import org.signal.libsignal.protocol.IdentityKey;
import org.signal.libsignal.protocol.IdentityKeyPair;
import org.signal.libsignal.protocol.InvalidKeyException;
import org.signal.libsignal.protocol.SignalProtocolAddress;
import org.signal.libsignal.protocol.ecc.Curve;
import org.signal.libsignal.protocol.ecc.ECKeyPair;
import org.signal.libsignal.protocol.ecc.ECPrivateKey;
import org.signal.libsignal.protocol.ecc.ECPublicKey;
import org.signal.libsignal.protocol.state.PreKeyRecord;
import org.signal.libsignal.protocol.state.SignedPreKeyRecord;
import org.signal.libsignal.protocol.util.KeyHelper;
import org.springframework.stereotype.Component;

import java.security.NoSuchAlgorithmException;
import java.util.Base64;

@Slf4j
@Component
public class SignalProtocolHelper {

    public ECKeyPair generateIdentityKeyPair() {
        try {
            return Curve.generateKeyPair();
        } catch (Exception e) {
            log.error("Failed to generate identity key pair", e);
            throw new RuntimeException("Failed to generate identity key pair", e);
        }
    }

    public ECPublicKey generatePreKeyPair() {
        try {
            return Curve.generateKeyPair().getPublicKey();
        } catch (Exception e) {
            log.error("Failed to generate prekey pair", e);
            throw new RuntimeException("Failed to generate prekey pair", e);
        }
    }

    public ECKeyPair generateSignedPreKeyPair() {
        try {
            return Curve.generateKeyPair();
        } catch (Exception e) {
            log.error("Failed to generate signed prekey pair", e);
            throw new RuntimeException("Failed to generate signed prekey pair", e);
        }
    }

    public byte[] sign(ECPrivateKey privateKey, ECPublicKey publicKey) {
        try {
            return Curve.calculateSignature(privateKey, publicKey.serialize());
        } catch (Exception e) {
            log.error("Failed to sign", e);
            throw new RuntimeException("Failed to sign", e);
        }
    }

    public String encodeBase64(byte[] data) {
        return Base64.getEncoder().encodeToString(data);
    }

    public byte[] decodeBase64(String data) {
        return Base64.getDecoder().decode(data);
    }

    public String encodeBase64(ECPublicKey key) {
        return encodeBase64(key.serialize());
    }

    public ECPublicKey decodePublicKey(String encoded) {
        try {
            return Curve.decodePoint(decodeBase64(encoded), 0);
        } catch (InvalidKeyException e) {
            log.error("Failed to decode public key", e);
            throw new RuntimeException("Failed to decode public key", e);
        }
    }

    public String encodeBase64(ECPrivateKey key) {
        return encodeBase64(key.serialize());
    }

    public ECPrivateKey decodePrivateKey(String encoded) {
        try {
            return Curve.decodePrivatePoint(decodeBase64(encoded));
        } catch (Exception e) {
            log.error("Failed to decode private key", e);
            throw new RuntimeException("Failed to decode private key", e);
        }
    }

    public IdentityKeyPair generateIdentityKeyPairWrapper() {
        try {
            ECKeyPair identityKeyPair = generateIdentityKeyPair();
            IdentityKey identityKey = new IdentityKey(identityKeyPair.getPublicKey());
            return new IdentityKeyPair(identityKey, (ECPrivateKey) identityKeyPair.getPrivateKey());
        } catch (Exception e) {
            log.error("Failed to generate identity key pair wrapper", e);
            throw new RuntimeException("Failed to generate identity key pair wrapper", e);
        }
    }

    public PreKeyRecord generatePreKeyRecord(int preKeyId, ECPublicKey publicKey) {
        try {
            ECKeyPair keyPair = Curve.generateKeyPair();
            return new PreKeyRecord(preKeyId, keyPair);
        } catch (Exception e) {
            log.error("Failed to generate prekey record", e);
            throw new RuntimeException("Failed to generate prekey record", e);
        }
    }

    public SignedPreKeyRecord generateSignedPreKeyRecord(
            int signedPreKeyId,
            long timestamp,
            ECKeyPair keyPair,
            byte[] signature
    ) {
        return new SignedPreKeyRecord(signedPreKeyId, timestamp, keyPair, signature);
    }
}
