package com.fastbi.api.fastbiapi.service.implementations.streaming;

import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;

@Service
public class EventBusImpl {

    private final Map<String, ConcurrentLinkedQueue<SseEmitter>> topicSubscribers = new ConcurrentHashMap<>();
    private final Map<String, Set<SseEmitter>> clientTopics = new ConcurrentHashMap<>();

    public void subscribe(String topic, SseEmitter emitter) {
        topicSubscribers.computeIfAbsent(topic, k -> new ConcurrentLinkedQueue<>()).add(emitter);
        clientTopics.computeIfAbsent(emitter.toString(), k -> new HashSet<>()).add(emitter);
    }

    public void unsubscribe(String topic, SseEmitter emitter) {
        topicSubscribers.get(topic).remove(emitter);
        clientTopics.get(emitter.toString()).remove(emitter);
    }

    public void publish(String topic, Map<String, Object> event) {
        ConcurrentLinkedQueue<SseEmitter> emitters = topicSubscribers.get(topic);
        if (emitters == null) {
            return;
        }

        // Copy emitters to avoid ConcurrentModificationException
        List<SseEmitter> emitterList = new ArrayList<>(emitters);

        for (SseEmitter emitter : emitterList) {
            try {
                emitter.send(event);
            } catch (IOException e) {
                emitter.complete();
                unsubscribe(topic, emitter);
            }
        }
    }

    public Set<String> getTopics() {
        return topicSubscribers.keySet();
    }
}