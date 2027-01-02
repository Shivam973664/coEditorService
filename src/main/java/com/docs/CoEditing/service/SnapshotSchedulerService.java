package com.docs.CoEditing.service;

import com.docs.CoEditing.model.DocumentState;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.*;

@Service
@Slf4j
public class SnapshotSchedulerService {
    private static final long SNAPSHOT_DEBOUNCE_SECONDS = 30;

    private final DocumentService documentService;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final Map<String, ScheduledFuture<?>> pendingSnapshots = new ConcurrentHashMap<>();

    public SnapshotSchedulerService(DocumentService documentService) {
        this.documentService = documentService;
    }

    public void scheduleSnapshot(String docId) {
        ScheduledFuture<?> existing = pendingSnapshots.get(docId);
        if (existing != null && !existing.isDone()) {
            existing.cancel(false);
        }

        ScheduledFuture<?> next = scheduler.schedule(() -> {
            try {
                DocumentState state = documentService.getStateOrThrow(docId);
                documentService.persistSnapshot(state);
                log.info("Saved S3 snapshot for doc={} at version={}", docId, state.getVersion());
            } catch (Exception e) {
                log.error("Failed to save S3 snapshot for doc={}", docId, e);
            }
        }, SNAPSHOT_DEBOUNCE_SECONDS, TimeUnit.SECONDS);

        pendingSnapshots.put(docId, next);
    }

    @PreDestroy
    public void shutdown() {
        scheduler.shutdown();
    }
}