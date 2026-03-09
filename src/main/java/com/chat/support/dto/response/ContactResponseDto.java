package com.chat.support.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ContactResponseDto {
    private Long id;
    private Long contactId;
    private String contactName;
    private String contactPhone;
    private Date addedDate;
    private boolean online;
    private Long lastSeen;
    private String profileImage;

}