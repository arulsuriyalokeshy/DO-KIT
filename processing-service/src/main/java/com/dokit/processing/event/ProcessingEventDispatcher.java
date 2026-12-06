package com.dokit.processing.event;

import com.dokit.common.event.DocumentFailedEvent;
import com.dokit.common.event.DocumentProcessedEvent;
import com.dokit.common.event.DocumentProcessingStartedEvent;

public interface ProcessingEventDispatcher {

    void dispatchProcessingStarted(DocumentProcessingStartedEvent event);

    void dispatchProcessed(DocumentProcessedEvent event);

    void dispatchFailed(DocumentFailedEvent event);
}
