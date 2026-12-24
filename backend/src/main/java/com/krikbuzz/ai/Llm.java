package com.krikbuzz.ai;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

/** Any OpenAI-compatible chat API (Groq by default). Every failure returns empty, never throws. */
@Component
public class Llm {
    private static final Logger log = LoggerFactory.getLogger(Llm.class);
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final ObjectMapper json = new ObjectMapper();
    private final String key, url, model;

    public Llm(@Value("${app.llm.key}") String key, @Value("${app.llm.url}") String url,
               @Value("${app.llm.model}") String model) {
        this.key = key;
        this.url = url;
        this.model = model;
    }

    public Optional<String> ask(String system, String user) {
        if (key.isBlank()) return Optional.empty();
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("model", model);
            body.put("max_tokens", 500);
            body.put("messages", List.of(Map.of("role", "system", "content", system),
                    Map.of("role", "user", "content", user)));
            if (model.contains("gpt-oss")) body.put("reasoning_effort", "low");
            var request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(4))
                    .header("Authorization", "Bearer " + key).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
            var response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("LLM returned {}", response.statusCode());
                return Optional.empty();
            }
            String text = json.readTree(response.body()).path("choices").path(0).path("message")
                    .path("content").asText("").trim();
            return text.isEmpty() ? Optional.empty() : Optional.of(text);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (Exception e) {
            log.warn("LLM call failed: {}", e.toString());
            return Optional.empty();
        }
    }
}
