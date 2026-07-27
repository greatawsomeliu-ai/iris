package com.iris.agent.service.agent;

import com.iris.agent.domain.enums.AgentIntent;
import com.iris.agent.prompt.AgentPromptKey;
import com.iris.agent.prompt.AgentPromptStore;
import com.iris.agent.service.ai.QaAssistant;
import dev.langchain4j.service.TokenStream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class QaAgentHandler implements AgentHandler {

    private final QaAssistant qaAssistant;
    private final AgentPromptStore agentPromptStore;

    @Override
    public AgentIntent support() {
        return AgentIntent.QA;
    }

    @Override
    public String chat(String memoryId, String userMessage) {
        logPrompt(memoryId);
        return qaAssistant.chat(memoryId, userMessage);
    }

    @Override
    public TokenStream chatStream(String memoryId, String userMessage) {
        logPrompt(memoryId);
        return qaAssistant.chatStream(memoryId, userMessage);
    }

    private void logPrompt(String memoryId) {
        String prompt = agentPromptStore.get(AgentPromptKey.QA);
        String head = prompt.length() <= 48 ? prompt : prompt.substring(0, 48);
        log.info("QaAgent systemPrompt chars={} memoryId={} head={}",
                prompt.length(), memoryId, head.replace('\n', ' '));
    }
}