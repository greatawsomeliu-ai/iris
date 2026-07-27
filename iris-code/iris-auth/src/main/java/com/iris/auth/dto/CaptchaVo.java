package com.iris.auth.dto;

import lombok.Data;

@Data
public class CaptchaVo {
    private String captchaId;
    /** data:image/png;base64,... */
    private String imageBase64;
}