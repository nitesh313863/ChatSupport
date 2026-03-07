package com.chat.support.dto.response;

import com.chat.support.enumerated.UserStatus;
import lombok.*;

import java.util.Date;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UserDTO {

    private Long id;
    private String name;
    private String phone;
    private String email;
    private UserStatus status;
    private Date lastSeen;
}
