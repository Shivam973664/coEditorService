package com.docs.CoEditing.model;

public record TextOperation(
        OperationType type,
        int position,
        String text,
        Integer deleteCount,
        long baseVersion,
        String userId
) {
    public int resolvedDeleteCount() {
        return deleteCount != null ? deleteCount : 1;
    }
}
