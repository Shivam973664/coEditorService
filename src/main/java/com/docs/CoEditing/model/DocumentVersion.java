package com.docs.CoEditing.model;

import java.time.Instant;

public record DocumentVersion(
        String versionId,
        Instant lastModified,
        long size,
        boolean latest
) {
}
