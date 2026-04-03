package com.chat.support.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class PreKeyBundleResponse {
    private Long userId;
    private Integer preKeyId;
    private String preKeyPublic;
    private Integer signedPreKeyId;
    private String signedPreKeyPublic;
    private String signedPreKeySignature;
    private String identityKey;
}
