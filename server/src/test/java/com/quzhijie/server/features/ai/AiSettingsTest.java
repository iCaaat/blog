package com.quzhijie.server.features.ai;

import com.quzhijie.server.features.learning.LearningService;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.web.server.ResponseStatusException;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AiSettingsTest {
    @Test
    void savedKeyIsEncryptedAndUpdatingSettingsKeepsTheKey() {
        var mapper = mock(AiSettingsMapper.class);
        var cipher = new AiKeyCipher(Base64.getEncoder().encodeToString(new byte[32]));
        var settings = new AiSettingsService(mapper, cipher, new MockEnvironment());
        AtomicReference<AiSettings.Stored> stored = new AtomicReference<>();
        when(mapper.find()).thenAnswer(ignored -> stored.get());
        doAnswer(call -> {
            stored.set(call.getArgument(0));
            return null;
        }).when(mapper).insert(any());
        when(mapper.update(any())).thenAnswer(call -> {
            AiSettings.Stored next = call.getArgument(0);
            stored.set(new AiSettings.Stored(next.enabled(), next.baseUrl(), next.modelName(),
                    next.apiType(), next.encryptedKey(), next.revision() + 1));
            return 1;
        });

        var view = settings.save(new AiSettings.Draft(true, "https://example.test/v1/", "first",
                AiSettings.ApiType.CHAT_COMPLETIONS, "test-api-key", false, 0));
        assertEquals("https://example.test/v1", view.baseUrl());
        assertEquals(AiSettings.KeySource.DATABASE, view.keySource());
        assertFalse(stored.get().encryptedKey().contains("test-api-key"));
        assertEquals("test-api-key", settings.resolveKey(stored.get()));
        String ciphertext = stored.get().encryptedKey();
        assertNotEquals(ciphertext, cipher.encrypt("test-api-key"));

        settings.save(new AiSettings.Draft(true, "https://example.test/v1", "second",
                AiSettings.ApiType.RESPONSES, "", false, 1));
        assertEquals(ciphertext, stored.get().encryptedKey());
        assertEquals("second", settings.view().modelName());
        assertThrows(ResponseStatusException.class, () -> settings.save(new AiSettings.Draft(
                true, "https://example.test/v1", "old", AiSettings.ApiType.RESPONSES, "", false, 1)));
        assertThrows(ResponseStatusException.class, () -> new AiKeyCipher("").encrypt("test-api-key"));
    }

    @Test
    void configuredModelsSendRequestsToTheSavedEndpoint() throws Exception {
        var mapper = mock(AiSettingsMapper.class);
        var settings = new AiSettingsService(mapper, new AiKeyCipher(""),
                new MockEnvironment().withProperty("BLOG_AI_API_KEY", "local-test-key"));
        var models = new AiModelService(settings);
        var learning = new LearningService(models);
        AtomicReference<String> requestPath = new AtomicReference<>();
        AtomicReference<String> requestBody = new AtomicReference<>();
        AtomicReference<String> authorization = new AtomicReference<>();
        HttpServer upstream = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        upstream.createContext("/", exchange -> {
            requestPath.set(exchange.getRequestURI().getPath());
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            String body = requestPath.get().endsWith("/responses") ? """
                    {"id":"resp_test","object":"response","created_at":1,"status":"completed","model":"second",
                     "output":[{"type":"message","id":"msg_test","status":"completed","role":"assistant",
                     "content":[{"type":"output_text","text":"OK","annotations":[]}]}],
                     "usage":{"input_tokens":2,"input_tokens_details":{"cached_tokens":0},"output_tokens":1,
                     "output_tokens_details":{"reasoning_tokens":0},"total_tokens":3}}
                    """ : """
                    {"id":"chat_test","object":"chat.completion","created":1,"model":"first",
                     "choices":[{"index":0,"message":{"role":"assistant","content":"OK"},"finish_reason":"stop"}],
                     "usage":{"prompt_tokens":2,"completion_tokens":1,"total_tokens":3}}
                    """;
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (var response = exchange.getResponseBody()) {
                response.write(bytes);
            }
        });
        upstream.start();
        try {
            String url = "http://127.0.0.1:" + upstream.getAddress().getPort() + "/v1";
            when(mapper.find()).thenReturn(new AiSettings.Stored(true, url, "first",
                    AiSettings.ApiType.CHAT_COMPLETIONS, null, 1));
            assertEquals("OK", learning.ask("Hi"));
            assertEquals("/v1/chat/completions", requestPath.get());
            assertTrue(requestBody.get().contains("\"model\":\"first\""));
            assertEquals("Bearer local-test-key", authorization.get());
            when(mapper.find()).thenReturn(new AiSettings.Stored(true, url, "second",
                    AiSettings.ApiType.RESPONSES, null, 2));
            assertEquals("OK", learning.askResponses("Hi").answer());
            assertEquals("/v1/responses", requestPath.get());
            assertTrue(requestBody.get().contains("\"model\":\"second\""));
            assertTrue(models.test().elapsedMs() >= 0);
            assertEquals("/v1/responses", requestPath.get());
        } finally {
            upstream.stop(0);
        }
    }
}
