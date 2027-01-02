package com.docs.CoEditing.messaging;

import com.docs.CoEditing.model.DocOperationEvent;
import com.docs.CoEditing.service.SnapshotSchedulerService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "false", matchIfMissing = true)
public class DirectWebSocketDispatcher implements OperationDispatcher{
    private final SimpMessagingTemplate messagingTemplate;
    private final SnapshotSchedulerService snapshotScheduler;

    public DirectWebSocketDispatcher(
            SimpMessagingTemplate messagingTemplate,
            SnapshotSchedulerService snapshotScheduler
    ) {
        this.messagingTemplate = messagingTemplate;
        this.snapshotScheduler = snapshotScheduler;
    }

    @Override
    public void dispatch(DocOperationEvent event) {
        messagingTemplate.convertAndSend("/topic/doc/" + event.docId(), event);
        snapshotScheduler.scheduleSnapshot(event.docId());
    }
}
