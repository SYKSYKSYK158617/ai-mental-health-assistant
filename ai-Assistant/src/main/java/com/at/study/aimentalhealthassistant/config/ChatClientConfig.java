package com.at.study.aimentalhealthassistant.config;

import com.at.study.aimentalhealthassistant.tools.AnalyzeEmotionTool;
import com.at.study.aimentalhealthassistant.tools.EmotionDiaryTool;
import io.modelcontextprotocol.client.McpClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Arrays;
import java.util.List;

@Configuration
@Slf4j
public class ChatClientConfig {

    @Bean
    public ChatMemory chatMemory() {
        return MessageWindowChatMemory.builder().maxMessages(30).build();
    }

    @Bean("open-ai")
    public ChatClient openAIChatClient(OpenAiChatModel openAiChatModel,
                                       List<ToolCallbackProvider> toolCallbackProviders, EmotionDiaryTool emotionDiaryTool, AnalyzeEmotionTool analyzeEmotionTool) {

        // 打印调试信息
        log.info("📦 获取到 {} 个 ToolCallbackProvider", toolCallbackProviders.size());

        // 汇总所有 MCP 服务器
        ToolCallback[] toolCallbacks = toolCallbackProviders.stream()
                .flatMap(provider -> {
                    ToolCallback[] callbacks = provider.getToolCallbacks();
                    log.info("🔧 Provider {} 提供了 {} 个工具",
                            provider.getClass().getSimpleName(),
                            callbacks.length);
                    return Arrays.stream(callbacks);
                })
                .peek(tool -> log.info("✅ MCP 工具已注册: {}", tool))
                .toArray(ToolCallback[]::new);

        log.info("📊 总共注册了 {} 个 MCP 工具", toolCallbacks.length);

        return ChatClient.builder(openAiChatModel)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory()).build())
                .defaultSystem("你是一名专业的心理疏导师，温和耐心，善于倾听，能够理解用户的情绪和心理状态，提供有针对性的心理疏导和建议。")
                .defaultTools(emotionDiaryTool) // 注册本地工具
                .defaultTools(analyzeEmotionTool) // 注册本地工具
                .defaultToolCallbacks(toolCallbacks)
                .build();
    }
}
