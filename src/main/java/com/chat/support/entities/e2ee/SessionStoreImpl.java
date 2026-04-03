package com.chat.support.entities.e2ee;

import com.chat.support.entities.Session;
import com.chat.support.entities.User;
import com.chat.support.repo.SessionRepository;
import com.chat.support.util.SignalProtocolHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.signal.libsignal.protocol.SignalProtocolAddress;
import org.signal.libsignal.protocol.state.SessionRecord;
import org.signal.libsignal.protocol.state.SessionStore;

import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Session Store Implementation
 */
@Slf4j
@RequiredArgsConstructor
public class SessionStoreImpl implements SessionStore {

    private final SignalProtocolHelper signalHelper;
    private final SessionRepository sessionRepository;
    private final User user;

    @Override
    public SessionRecord loadSession(SignalProtocolAddress address) {
        log.debug("[SessionStore] Loading session for user={} recipient={}", user.getId(), address.getName());
        
        Optional<Session> sessionOpt = sessionRepository.findByUserAndRecipientId(user, Long.parseLong(address.getName()));
        
        if (sessionOpt.isPresent()) {
            Session session = sessionOpt.get();
            try {
                byte[] sessionData = Base64.getDecoder().decode(session.getSessionData());
                SessionRecord record = new SessionRecord(sessionData);
                log.debug("[SessionStore] Session loaded successfully for recipient={}", address.getName());
                return record;
            } catch (Exception e) {
                log.error("[SessionStore] Failed to deserialize session for recipient={}", address.getName(), e);
                return new SessionRecord();
            }
        }
        
        log.debug("[SessionStore] No session found for recipient={}, creating new", address.getName());
        return new SessionRecord();
    }

    @Override
    public void storeSession(SignalProtocolAddress address, SessionRecord record) {
        log.debug("[SessionStore] Storing session for user={} recipient={}", user.getId(), address.getName());
        
        try {
            byte[] serialized = record.serialize();
            String sessionData = Base64.getEncoder().encodeToString(serialized);
            
            Session session = sessionRepository.findByUserAndRecipientId(user, Long.parseLong(address.getName()))
                    .orElse(null);
            
            if (session == null) {
                session = Session.builder()
                        .user(user)
                        .recipientId(Long.parseLong(address.getName()))
                        .sessionData(sessionData)
                        .currentPreKeyId(address.getDeviceId())
                        .currentSignedPreKeyId(0)
                        .build();
            } else {
                session.setSessionData(sessionData);
                session.setCurrentPreKeyId(address.getDeviceId());
            }
            
            sessionRepository.save(session);
            log.debug("[SessionStore] Session persisted for recipient={}", address.getName());
            
        } catch (Exception e) {
            log.error("[SessionStore] Failed to store session for recipient={}", address.getName(), e);
        }
    }

    @Override
    public boolean containsSession(SignalProtocolAddress address) {
        Optional<Session> sessionOpt = sessionRepository.findByUserAndRecipientId(user, Long.parseLong(address.getName()));
        
        if (sessionOpt.isPresent()) {
            try {
                Session session = sessionOpt.get();
                // If session data exists and is not empty, we have a session
                boolean hasSession = session.getSessionData() != null && !session.getSessionData().isBlank();
                log.debug("[SessionStore] containsSession={} for recipient={}", hasSession, address.getName());
                return hasSession;
            } catch (Exception e) {
                log.error("[SessionStore] Error checking session for recipient={}", address.getName(), e);
                return false;
            }
        }
        
        log.debug("[SessionStore] No session record found for recipient={}", address.getName());
        return false;
    }

    @Override
    public void deleteSession(SignalProtocolAddress address) {
        log.info("[SessionStore] Deleting session for user={} recipient={}", user.getId(), address.getName());
        sessionRepository.deleteByUserAndRecipientId(user, Long.parseLong(address.getName()));
    }

    @Override
    public void deleteAllSessions(String recipientId) {
        log.info("[SessionStore] Deleting all sessions for recipient={}", recipientId);
        User userEntity = new User();
        userEntity.setId(Long.parseLong(recipientId));
        List<Session> sessions = sessionRepository.findByUser(userEntity);
        sessionRepository.deleteAll(sessions);
    }

    @Override
    public List<Integer> getSubDeviceSessions(String recipientId) {
        log.debug("[SessionStore] Getting sub-device sessions for recipient={}", recipientId);
        User userEntity = new User();
        userEntity.setId(Long.parseLong(recipientId));
        return sessionRepository.findByUser(userEntity).stream()
                .map(Session::getCurrentPreKeyId)
                .collect(Collectors.toList());
    }

    @Override
    public List<SessionRecord> loadExistingSessions(List<SignalProtocolAddress> addresses) {
        log.debug("[SessionStore] Loading existing sessions for {} addresses", addresses.size());
        return addresses.stream()
                .map(this::loadSession)
                .filter(record -> {
                    try {
                        byte[] serialized = record.serialize();
                        return serialized != null && serialized.length > 0;
                    } catch (Exception e) {
                        return false;
                    }
                })
                .collect(Collectors.toList());
    }
}
