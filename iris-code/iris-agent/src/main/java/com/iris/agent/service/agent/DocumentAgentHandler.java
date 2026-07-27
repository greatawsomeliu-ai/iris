package com.iris.agent.service.agent;

import com.iris.agent.domain.enums.AgentIntent;
import com.iris.agent.service.ai.DocumentCopilotAssistant;
import dev.langchain4j.service.TokenStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DocumentAgentHandler implements AgentHandler {

    private final DocumentCopilotAssistant documentCopilotAssistant;

    @Override
    public AgentIntent support() {
        return AgentIntent.DOCUMENT;
    }

    @Override
    public String chat(String memoryId, String userMessage) {
        return documentCopilotAssistant.chat(memoryId, userMessage);
    }

    @Override
    public TokenStream chatStream(String memoryId, String userMessage) {
        return documentCopilotAssistant.chatStream(memoryId, userMessage);
    }
}
