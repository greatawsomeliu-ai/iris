package com.iris.system.domain.dto;

import lombok.Data;

@Data
public class ProfileUpdateRequest {
    private String nickname;
    private String phone;
    private String email;
    /** avatar file id; with updateAvatar=true, null clears */
    private Long avatarFileId;
    /** true means apply avatarFileId (including clear) */
    private Boolean updateAvatar;
}
