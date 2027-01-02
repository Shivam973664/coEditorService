package com.docs.CoEditing.messaging;

import com.docs.CoEditing.model.DocOperationEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")
public class KafkaOperationDispatcher implements OperationDispatcher{
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;
    private final String topic;

    public KafkaOperationDispatcher(
            KafkaTemplate<String, String> kafkaTemplate,
            JsonMapper jsonMapper,
            @Value("${app.kafka.topic}") String topic
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.jsonMapper = jsonMapper;
        this.topic = topic;
    }

    @Override
    public void dispatch(DocOperationEvent event) {
        String payload = jsonMapper.writeValueAsString(event);
        // Partition key = docId guarantees strict edit ordering per document
        kafkaTemplate.send(topic, event.docId(), payload);
    }
}
