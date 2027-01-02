package com.docs.CoEditing.controller;

import com.docs.CoEditing.model.DocOperationEvent;
import com.docs.CoEditing.model.TextOperation;
import com.docs.CoEditing.service.OtEngineService;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

@Controller
public class CollaborationController {
    private final OtEngineService otEngineService;
    private final SimpMessagingTemplate messagingTemplate;

    public CollaborationController(
            OtEngineService otEngineService,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.otEngineService = otEngineService;
        this.messagingTemplate = messagingTemplate;
    }

    // Receives deltas from Angular: /app/doc/{docId}/edit
    @MessageMapping("/doc/{docId}/edit")
    public void handleEdit(
            @DestinationVariable String docId,
            @Payload TextOperation incomingOp
    ) {
        DocOperationEvent transformedEvent = otEngineService.processEdit(docId, incomingOp);

        // Broadcast directly to all clients subscribed to /topic/doc/{docId}
        messagingTemplate.convertAndSend("/topic/doc/" + docId, transformedEvent);
    }
}
