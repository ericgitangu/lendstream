package com.nanolend.eventprocessor.handler;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class EventHandlerRegistry {

    private final List<EventHandler> handlers;
    private final Map<String, EventHandler> handlerMap = new HashMap<>();

    @PostConstruct
    public void init() {
        for (EventHandler handler : handlers) {
            handlerMap.put(handler.supportedEventType(), handler);
            log.info("Registered event handler for type: {}", handler.supportedEventType());
        }
    }

    public EventHandler getHandler(String eventType) {
        return handlerMap.get(eventType);
    }
}
