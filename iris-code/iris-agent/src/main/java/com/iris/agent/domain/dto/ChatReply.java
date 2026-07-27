package com.iris.agent.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatReply {
    private String sessionId;
    private String reply;
    /** Session title (preview). */
    private String title;
}
