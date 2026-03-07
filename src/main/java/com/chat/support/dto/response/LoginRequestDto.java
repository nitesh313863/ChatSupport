package com.chat.support.dto.response;

import lombok.Data;

@Data
public class LoginRequestDto {
    private String phone;
    private String password;
}

