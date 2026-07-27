package com.iris.agent.memory;

/** Hard limits for document-assistant chat memory. */
public final class AgentChatLimits {
    /** Max historical sessions retained per user in Redis. */
    public static final int MAX_SESSIONS = 15;
    /** Max messages retained per session (includes tool turns; trim snaps to user boundary). */
    public static final int MAX_MESSAGES = 100;
    /** Idle TTL for memory and session index. */
    public static final java.time.Duration TTL = java.time.Duration.ofDays(30);

    private AgentChatLimits() {
    }
}
