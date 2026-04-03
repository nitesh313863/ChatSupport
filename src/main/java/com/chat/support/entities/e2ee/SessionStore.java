package com.chat.support.entities.e2ee;

import com.chat.support.entities.Session;
import com.chat.support.entities.User;
import com.chat.support.repo.SessionRepository;
import com.chat.support.util.SignalProtocolHelper;
import lombok.RequiredArgsConstructor;
import org.signal.libsignal.protocol.SignalProtocolAddress;
import org.signal.libsignal.protocol.state.SessionRecord;

import java.util.Optional;

/**
 * Session Store - Manages E2EE sessions between users
 */
@RequiredArgsConstructor
public class SessionStore {

    private final SignalProtocolHelper signalHelper;
    private final SessionRepository sessionRepository;

    public SessionRecord loadSession(SignalProtocolAddress address) {
        // Load session from database
        // For demo, return new session
        return new SessionRecord();
    }

    public void storeSession(SignalProtocolAddress address, SessionRecord record) {
        // Store session to database
        // Session data should be serialized and saved
    }

    public boolean containsSession(SignalProtocolAddress address) {
        // Check if session exists in database
        return false; // Simplified for demo
    }

    public void deleteSession(SignalProtocolAddress address) {
        // Delete session from database
    }

    public void deleteAllSessions(SignalProtocolAddress address) {
        // Delete all sessions for this address
    }
}
