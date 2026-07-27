package com.iris.agent.config;

import com.iris.agent.rag.DocCaseIndexProperties;
import com.iris.agent.rag.DocumentCaseEmbeddingSupport;
import dev.langchain4j.community.model.dashscope.QwenEmbeddingModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

@Slf4j
@Configuration
@EnableConfigurationProperties(DocCaseIndexProperties.class)
public class DocCaseIndexConfiguration {

    @Bean
    public DocumentCaseEmbeddingSupport documentCaseEmbeddingSupport(
            DocCaseIndexProperties properties,
            @Value("${langchain4j.community.dashscope.embedding-model.api-key:${langchain4j.community.dashscope.chat-model.api-key:}}")
            String apiKey,
            @Value("${langchain4j.community.dashscope.embedding-model.model-name:text-embedding-v3}")
            String modelName) {
        if (!properties.isEnabled()) {
            log.info("document case index disabled by config");
            return DocumentCaseEmbeddingSupport.disabled();
        }
        if (!StringUtils.hasText(apiKey)) {
            log.warn("document case index enabled but DashScope api-key missing; indexing will skip");
            return DocumentCaseEmbeddingSupport.disabled();
        }
        var model = QwenEmbeddingModel.builder()
                .apiKey(apiKey.trim())
                .modelName(StringUtils.hasText(modelName) ? modelName.trim() : "text-embedding-v3")
                .build();
        log.info("document case embedding ready, model={}", modelName);
        return DocumentCaseEmbeddingSupport.of(model);
    }
}