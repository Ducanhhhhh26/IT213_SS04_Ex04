package org.example.ex_04;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
public class IncidentStreamController {

    private final ChatModel chatModel;

    public IncidentStreamController(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @GetMapping(value = "/api/v1/incident/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<Flux<String>> streamIncident(
            @RequestParam("rawMessage") String rawMessage,
            @RequestParam(value = "temp", defaultValue = "0.5") Float temp,
            @RequestParam(value = "maxTokens", defaultValue = "1000") Integer maxTokens
    ) {
        // Build OpenAiChatOptions dynamically based on request parameters
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .withTemperature(temp)
                .withMaxTokens(maxTokens)
                .build();

        Prompt prompt = new Prompt(rawMessage, options);

        // Map ChatResponse stream to a String stream of tokens
        Flux<String> tokenStream = chatModel.stream(prompt)
                .map(chatResponse -> {
                    if (chatResponse != null && chatResponse.getResult() != null 
                            && chatResponse.getResult().getOutput() != null) {
                        String content = chatResponse.getResult().getOutput().getContent();
                        return content != null ? content : "";
                    }
                    return "";
                })
                .filter(content -> !content.isEmpty());

        return ResponseEntity.ok()
                .header("X-Accel-Buffering", "no") // Set header explicitly at endpoint level too
                .body(tokenStream);
    }
}
