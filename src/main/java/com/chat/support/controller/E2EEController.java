package com.chat.support.controller;

import com.chat.support.dto.request.EncryptMessageRequest;
import com.chat.support.dto.response.EncryptedMessageResponse;
import com.chat.support.dto.response.PreKeyBundleResponse;
import com.chat.support.dto.response.ResponseModel;
import com.chat.support.service.E2EEService;
import com.chat.support.util.AuthUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Map;

@RestController
@RequestMapping("/api/e2ee")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "End-to-End Encryption", description = "APIs for E2EE using Signal Protocol")
public class E2EEController {

    private final E2EEService e2eeService;

    @PostMapping("/keys/generate")
    @Operation(summary = "Generate prekeys for user", description = "Generates 100 prekeys + 1 signed prekey for E2EE")
    public Mono<ResponseModel<Object>> generateKeys(ServerWebExchange exchange) {
        return AuthUtil.currentUser(exchange)
                .flatMap(user -> {
                    log.info("[E2EE-API] Generating keys for userId={}", user.getId());
                    return e2eeService.generatePreKeys(user.getId())
                            .thenReturn(ResponseModel.success("Keys generated successfully", null));
                });
    }

    @GetMapping("/keys/{userId}")
    @Operation(summary = "Get prekey bundle", description = "Fetch prekey bundle for encrypting messages to a user")
    public Mono<ResponseModel<PreKeyBundleResponse>> getPreKeyBundle(
            @PathVariable Long userId) {
        log.info("[E2EE-API] Fetching prekey bundle for userId={}", userId);
        return e2eeService.getPreKeyBundle(userId)
                .map(bundle -> ResponseModel.success("Prekey bundle fetched", bundle));
    }

    @PostMapping("/encrypt")
    @Operation(summary = "Encrypt message", description = "Encrypt a message before sending")
    public Mono<ResponseModel<EncryptedMessageResponse>> encryptMessage(
            @RequestBody EncryptMessageRequest request,
            ServerWebExchange exchange) {
        return AuthUtil.currentUser(exchange)
                .flatMap(user -> {
                    log.info("============================================================");
                    log.info("[E2EE-API] ========== ENCRYPT REQUEST START ==========");
                    log.info("[E2EE-API] Encrypting message sender={} recipient={}",
                            user.getId(), request.getRecipientId());
                    log.info("[E2EE-API] Request preKeyId: {}", request.getPreKeyId());
                    log.info("[E2EE-API] Message: {}", request.getMessage());
                    log.info("[E2EE-API] ========== ENCRYPT REQUEST END ==========");
                    log.info("============================================================");
                    
                    request.setSenderId(user.getId());
                    return e2eeService.encryptMessage(request)
                            .map(response -> ResponseModel.success("Message encrypted", response));
                });
    }

    @PostMapping("/decrypt")
    @Operation(summary = "Decrypt message", description = "Decrypt a received message")
    public Mono<ResponseModel<Map<String, String>>> decryptMessage(
            @RequestBody Map<String, Object> request,
            ServerWebExchange exchange) {
        return AuthUtil.currentUser(exchange)
                .flatMap(user -> {
                    Long recipientId = Long.valueOf(request.get("recipientId").toString());
                    String encryptedMessage = (String) request.get("encryptedMessage");

                    log.info("============================================================");
                    log.info("[E2EE-API] ========== DECRYPT REQUEST START ==========");
                    log.info("[E2EE-API] Decrypting message for recipientId={}", recipientId);
                    log.info("[E2EE-API] Current user (from token): id={}, name={}", user.getId(), user.getName());
                    log.info("[E2EE-API] Encrypted message length: {} chars", encryptedMessage != null ? encryptedMessage.length() : 0);
                    log.info("[E2EE-API] Encrypted message (base64): {}", encryptedMessage != null ? encryptedMessage.substring(0, Math.min(50, encryptedMessage.length())) + "..." : "null");
                    log.info("[E2EE-API] ========== DECRYPT REQUEST END ==========");
                    log.info("============================================================");

                    return e2eeService.decryptMessage(recipientId, encryptedMessage)
                            .doOnSuccess(decrypted -> {
                                log.info("[E2EE-API] Decryption successful: {}", decrypted);
                            })
                            .doOnError(error -> {
                                log.error("[E2EE-API] Decryption failed: {}", error.getMessage(), error);
                            })
                            .map(decrypted -> {
                                Map<String, String> response = Map.of(
                                        "decryptedMessage", decrypted
                                );
                                return ResponseModel.success("Message decrypted", response);
                            });
                })
                .doOnError(error -> {
                    log.error("[E2EE-API] Decrypt API error: {}", error.getMessage(), error);
                });
    }

    @PostMapping("/keys/{preKeyId}/use")
    @Operation(summary = "Mark prekey as used", description = "Mark a one-time prekey as consumed")
    public Mono<ResponseModel<Object>> markPreKeyUsed(
            @PathVariable Integer preKeyId,
            ServerWebExchange exchange) {
        return AuthUtil.currentUser(exchange)
                .flatMap(user -> {
                    log.info("[E2EE-API] Marking prekey as used userId={} preKeyId={}",
                            user.getId(), preKeyId);
                    return e2eeService.markPreKeyAsUsed(user.getId(), preKeyId)
                            .thenReturn(ResponseModel.success("Prekey marked as used", null));
                });
    }
}
