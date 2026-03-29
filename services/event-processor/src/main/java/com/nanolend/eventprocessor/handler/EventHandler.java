package com.nanolend.eventprocessor.handler;

import com.nanolend.eventprocessor.domain.LoanEvent;

public interface EventHandler {

    void handle(LoanEvent event);

    String supportedEventType();
}
