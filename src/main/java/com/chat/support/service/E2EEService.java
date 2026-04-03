package com.chat.support.service;

import com.chat.support.dto.request.EncryptMessageRequest;
import com.chat.support.dto.response.EncryptedMessageResponse;
import com.chat.support.dto.response.PreKeyBundleResponse;
import reactor.core.publisher.Mono;

public interface E2EEService {

    Mono<Void> generatePreKeys(Long userId);

    Mono<PreKeyBundleResponse> getPreKeyBundle(Long userId);

    Mono<EncryptedMessageResponse> encryptMessage(EncryptMessageRequest request);

    Mono<String> decryptMessage(Long recipientId, String encryptedMessage);

    Mono<Void> markPreKeyAsUsed(Long userId, Integer preKeyId);
}
