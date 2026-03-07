package com.chat.support.dto.request;

import lombok.Data;

@Data
public class RegisterRequestDto {
    private String name;
    private String phone;
    private String password;
}
