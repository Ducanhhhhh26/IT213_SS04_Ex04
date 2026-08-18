package org.example.ex_04;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.List;

@Configuration
@ConditionalOnProperty(name = "spring.ai.openai.api-key", havingValue = "demo-openai-key-for-test-purposes-only", matchIfMissing = true)
public class MockChatModelConfig {

    @Bean
    @Primary
    public ChatModel mockChatModel() {
        return new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                return new ChatResponse(List.of(new Generation("Mock response for: " + prompt.getInstructions())));
            }

            @Override
            public org.springframework.ai.chat.prompt.ChatOptions getDefaultOptions() {
                return OpenAiChatOptions.builder().build();
            }

            @Override
            public Flux<ChatResponse> stream(Prompt prompt) {
                OpenAiChatOptions options = null;
                if (prompt.getOptions() instanceof OpenAiChatOptions) {
                    options = (OpenAiChatOptions) prompt.getOptions();
                }

                String tempStr = (options != null && options.getTemperature() != null) ? options.getTemperature().toString() : "0.5";
                String maxTokensStr = (options != null && options.getMaxTokens() != null) ? options.getMaxTokens().toString() : "1000";

                String fullResponse = "[LOGISTICS INCIDENT ANALYSIS REPORT]\n" +
                        "• Incident Request: " + prompt.getInstructions() + "\n" +
                        "• Severity Level: CRITICAL (Logistics Delay)\n" +
                        "• Configured Temperature: " + tempStr + "\n" +
                        "• Max Tokens Limit: " + maxTokensStr + "\n" +
                        "• Analysis Status: Fetching telemetry...\n" +
                        "• Root Cause identified: Network congestion on database gateway (DB_GW_04).\n" +
                        "• Proposed Mitigation: Automatically rerouting queue traffic to Secondary API region.\n" +
                        "• System Status: All services restored to healthy parameters.\n" +
                        "• Report completed.";

                // Split response into individual words/tokens to simulate a stream
                String[] tokens = fullResponse.split("(?<=\\s)|(?=\\s)");
                
                return Flux.fromArray(tokens)
                        .delayElements(Duration.ofMillis(80)) // simulate network delay
                        .map(token -> new ChatResponse(List.of(new Generation(token))));
            }
        };
    }
}
