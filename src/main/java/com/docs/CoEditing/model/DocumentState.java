package com.docs.CoEditing.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class DocumentState {
    private final String id;
    private String title;
    private final StringBuilder content = new StringBuilder();
    private final List<DocOperationEvent> history = new ArrayList<>();
    private long baseVersion;
    private Instant updatedAt;

    public DocumentState(String id, String title) {
        this.id = id;
        this.title = title;
        this.baseVersion = 0;
        this.updatedAt = Instant.now();
    }

    private DocumentState(DocumentDetail detail) {
        this.id = detail.id();
        this.title = detail.title();
        if (detail.content() != null) {
            this.content.append(detail.content());
        }
        this.baseVersion = detail.version();
        this.updatedAt = detail.updatedAt() != null ? detail.updatedAt() : Instant.now();
    }

    public static DocumentState fromDetail(DocumentDetail detail) {
        return new DocumentState(detail);
    }

    public String getId() {
        return id;
    }

    public synchronized String getTitle() {
        return title;
    }

    public synchronized void setTitle(String title) {
        this.title = title;
        this.updatedAt = Instant.now();
    }

    public synchronized String getContent() {
        return content.toString();
    }

    public synchronized StringBuilder getContentBuilder() {
        return content;
    }

    public synchronized List<DocOperationEvent> getHistory() {
        return history;
    }

    public synchronized long getBaseVersion() {
        return baseVersion;
    }

    public synchronized long getVersion() {
        return baseVersion + history.size();
    }

    public synchronized Instant getUpdatedAt() {
        return updatedAt;
    }

    public synchronized void touch() {
        this.updatedAt = Instant.now();
    }

    public synchronized DocumentSummary toSummary() {
        return new DocumentSummary(id, title, updatedAt);
    }

    public synchronized DocumentDetail toDetail() {
        return new DocumentDetail(id, title, content.toString(), getVersion(), updatedAt);
    }

    public synchronized void restoreFrom(DocumentDetail restored) {
        long nextVersion = getVersion() + 1;
        this.title = restored.title();
        this.content.setLength(0);
        if (restored.content() != null) {
            this.content.append(restored.content());
        }
        this.history.clear();
        this.baseVersion = nextVersion;
        this.updatedAt = Instant.now();
    }
}