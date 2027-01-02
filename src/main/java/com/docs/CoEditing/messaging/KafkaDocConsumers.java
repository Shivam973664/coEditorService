package com.docs.CoEditing.messaging;

import com.docs.CoEditing.model.DocOperationEvent;
import com.docs.CoEditing.service.SnapshotSchedulerService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")
public class KafkaDocConsumers {

    private final SimpMessagingTemplate messagingTemplate;
    private final SnapshotSchedulerService snapshotScheduler;
    private final JsonMapper jsonMapper;

    public KafkaDocConsumers(
            SimpMessagingTemplate messagingTemplate,
            SnapshotSchedulerService snapshotScheduler,
            JsonMapper jsonMapper
    ) {
        this.messagingTemplate = messagingTemplate;
        this.snapshotScheduler = snapshotScheduler;
        this.jsonMapper = jsonMapper;
    }

    // Consumer Group 1: Real-time WebSocket fan-out
    @KafkaListener(topics = "${app.kafka.topic}", groupId = "ws-broadcast-group")
    public void broadcastToWebSockets(String message) {
        DocOperationEvent event = jsonMapper.readValue(message, DocOperationEvent.class);
        messagingTemplate.convertAndSend("/topic/doc/" + event.docId(), event);
    }

    // Consumer Group 2: Independent 30-second debounced S3 persistence
    @KafkaListener(topics = "${app.kafka.topic}", groupId = "s3-snapshot-group")
    public void triggerS3Snapshot(String message) {
        DocOperationEvent event = jsonMapper.readValue(message, DocOperationEvent.class);
        log.debug("Kafka s3-snapshot-group received v{} for doc={}", event.resultingVersion(), event.docId());
        snapshotScheduler.scheduleSnapshot(event.docId());
    }
}
