package com.docs.CoEditing.model;

import java.time.Instant;

public record DocumentSummary(
        String id,
        String title,
        Instant updatedAt
) {
}
