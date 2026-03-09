package com.chat.support.dto.request;

import com.chat.support.entities.User;
import lombok.*;

import java.util.Date;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UpdateProfileRequestDto {

    private String name;

    private String email;

    private String bio;

    private String address;

    private User.Gender gender;

    private Date dateOfBirth;
}
