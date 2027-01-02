package com.docs.CoEditing.model;

import java.time.Instant;

public record DocumentDetail(String id,
                             String title,
                             String content,
                             long version,
                             Instant updatedAt) {
}
