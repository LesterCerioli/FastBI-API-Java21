package com.fastbi.api.fastbiapi.service.implementations.streaming;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
public class SSEManagerImpl {

    @Autowired
    private EventBusImpl eventBus;

    @Autowired
    private ObjectMapper objectMapper;

    private final Map<String, SseEmitter> clientEmitters = new ConcurrentHashMap<>();
    private final int DEFAULT_TIMEOUT = 60 * 1000; // 1 minute

    public SseEmitter createStream(String topics) {
        SseEmitter emitter = new SseEmitter(DEFAULT_TIMEOUT);
        String clientId = UUID.random().toString();

        clientEmitters.put(clientId, emitter);
        eventBus.subscribe(topics, emitter);

        // Handle completion
        emitter.onCompletion(() -> {
            clientEmitters.remove(clientId);
            eventBus.unsubscribe(topics, emitter);
        });

        emitter.onTimeout(() -> {
            clientEmitters.remove(clientId);
            eventBus.unsubscribe(topics, emitter);
            try {
                emitter.completeWithError(new IOException("SSE timeout"));
            } catch (IOException e) {
                e.printStackTrace();
            }
        });

        // Send connection event
        Map<String, Object> connectionEvent = new HashMap<>();
        connectionEvent.put("connected", true);
        connectionEvent.put("client_id", clientId);
        connectionEvent.put("topics", topics.split(","));

        try {
            emitter.send(objectMapper.writeValueAsString(connectionEvent));
        } catch (IOException e) {
            e.printStackTrace();
        }

        return emitter;
    }

    public void sendToClient(String clientId, Map<String, Object> data) {
        SseEmitter emitter = clientEmitters.get(clientId);
        if (emitter != null) {
            try {
                emitter.send(objectMapper.writeValueAsString(data));
            } catch (IOException e) {
                emitter.complete();
                clientEmitters.remove(clientId);
            }
        }
    }

    public int activeConnections() {
        return clientEmitters.size();
    }
}