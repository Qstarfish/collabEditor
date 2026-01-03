package com.collab.dto.user;

import lombok.Data;

@Data
public class UpdateProfileDTO {
    private String email;
    private String phone;
    private String avatar;
}
