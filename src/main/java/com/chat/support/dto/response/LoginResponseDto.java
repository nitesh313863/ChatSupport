package com.chat.support.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@Data
@Builder
@NoArgsConstructor
public class LoginResponseDto {
    private String token;
    private String phone;
    private Long userId;
    private String name;
}
