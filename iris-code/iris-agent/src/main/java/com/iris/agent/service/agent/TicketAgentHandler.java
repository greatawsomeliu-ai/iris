package com.iris.agent.service.agent;

import com.iris.agent.domain.enums.AgentIntent;
import com.iris.agent.service.ai.TicketCopilotAssistant;
import dev.langchain4j.service.TokenStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TicketAgentHandler implements AgentHandler {

    private final TicketCopilotAssistant ticketCopilotAssistant;

    @Override
    public AgentIntent support() {
        return AgentIntent.TICKET;
    }

    @Override
    public String chat(String memoryId, String userMessage) {
        return ticketCopilotAssistant.chat(memoryId, userMessage);
    }

    @Override
    public TokenStream chatStream(String memoryId, String userMessage) {
        return ticketCopilotAssistant.chatStream(memoryId, userMessage);
    }
}