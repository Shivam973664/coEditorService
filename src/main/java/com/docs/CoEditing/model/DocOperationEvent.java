package com.docs.CoEditing.model;

import java.time.Instant;

public record DocOperationEvent(
        String docId,
        String userId,
        OperationType type,
        int position,
        String text,
        Integer deleteCount,
        long resultingVersion,
        Instant timestamp
) {
}
