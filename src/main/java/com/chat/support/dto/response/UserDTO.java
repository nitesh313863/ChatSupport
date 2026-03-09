package com.chat.support.dto.response;

import com.chat.support.entities.User;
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
    private String profileImage;
    private String bio;
    private String address;
    private User.Gender gender;
    private Date dateOfBirth;
}
