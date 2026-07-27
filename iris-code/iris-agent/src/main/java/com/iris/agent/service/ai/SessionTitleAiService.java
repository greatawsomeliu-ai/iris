package com.iris.agent.service.ai;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.spring.AiService;
import dev.langchain4j.service.spring.AiServiceWiringMode;

@AiService(
        wiringMode = AiServiceWiringMode.EXPLICIT,
        chatModel = "qwenChatModel"
)
public interface SessionTitleAiService {

    @SystemMessage("你是会话标题助手。根据用户与助手的首轮对话，生成不超过16个汉字的中文标题。"
            + "只输出标题本身，不要引号、标点装饰或解释。")
    String summarize(@UserMessage String dialogue);
}
