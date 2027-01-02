package com.docs.CoEditing.service;

import com.docs.CoEditing.model.DocOperationEvent;
import com.docs.CoEditing.model.DocumentState;
import com.docs.CoEditing.model.OperationType;
import com.docs.CoEditing.model.TextOperation;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

@Service
@Slf4j
public class OtEngineService {
    private static final long SNAPSHOT_DEBOUNCE_SECONDS = 30;

    private final DocumentService documentService;
    private final ScheduledExecutorService snapshotScheduler = Executors.newSingleThreadScheduledExecutor();
    private final Map<String, ScheduledFuture<?>> pendingSnapshots = new ConcurrentHashMap<>();

    public OtEngineService(DocumentService documentService) {
        this.documentService = documentService;
    }

    public DocOperationEvent processEdit(String docId, TextOperation incomingOp) {
        DocumentState state = documentService.getStateOrThrow(docId);
        DocOperationEvent event;

        synchronized (state) {
            int pos = incomingOp.position();
            int delCount = incomingOp.resolvedDeleteCount();

            // 1. Transform incoming op against any concurrent ops applied since client's baseVersion
            List<DocOperationEvent> history = state.getHistory();
            int startIndex = (int) Math.max(0, incomingOp.baseVersion() - state.getBaseVersion());

            for (int i = startIndex; i < history.size(); i++) {
                DocOperationEvent past = history.get(i);
                int[] transformed = transform(
                        incomingOp.type(), pos, delCount, incomingOp.userId(), past
                );
                pos = transformed[0];
                delCount = transformed[1];
            }

            // 2. Apply the transformed operation to the authoritative in-memory content
            StringBuilder content = state.getContentBuilder();
            pos = Math.max(0, Math.min(pos, content.length()));

            if (incomingOp.type() == OperationType.INSERT) {
                String textToInsert = incomingOp.text() != null ? incomingOp.text() : "";
                content.insert(pos, textToInsert);
            } else {
                int safeEnd = Math.min(pos + delCount, content.length());
                delCount = Math.max(0, safeEnd - pos);
                if (delCount > 0) {
                    content.delete(pos, safeEnd);
                }
            }

            // 3. Record in history & bump version
            long resultingVersion = state.getVersion() + 1;
            event = new DocOperationEvent(
                    docId,
                    incomingOp.userId(),
                    incomingOp.type(),
                    pos,
                    incomingOp.type() == OperationType.INSERT ? incomingOp.text() : "",
                    incomingOp.type() == OperationType.DELETE ? delCount : null,
                    resultingVersion,
                    Instant.now()
            );

            history.add(event);
            state.touch();
        }

        // 4. Schedule a debounced S3 snapshot so we don't call S3 on every keystroke
        scheduleSnapshot(docId, state);

        return event;
    }

    /**
     * Core OT transformation rules: adjusts incoming (position, deleteCount) against a past op.
     */
    private int[] transform(
            OperationType incomingType,
            int pos,
            int delCount,
            String incomingUserId,
            DocOperationEvent past
    ) {
        if (incomingType == OperationType.INSERT) {
            if (past.type() == OperationType.INSERT) {
                int pastLen = past.text() != null ? past.text().length() : 0;
                // Deterministic tie-breaker when two users insert at the exact same index
                boolean pastWins = past.position() < pos
                        || (past.position() == pos && past.userId().compareTo(incomingUserId) < 0);
                if (pastWins) {
                    pos += pastLen;
                }
            } else {
                int pastDel = past.deleteCount() != null ? past.deleteCount() : 1;
                if (past.position() < pos) {
                    pos = Math.max(past.position(), pos - pastDel);
                }
            }
        } else {
            // Incoming is DELETE
            if (past.type() == OperationType.INSERT) {
                int pastLen = past.text() != null ? past.text().length() : 0;
                if (past.position() <= pos) {
                    pos += pastLen;
                }
            } else {
                int pastDel = past.deleteCount() != null ? past.deleteCount() : 1;
                int pastEnd = past.position() + pastDel;
                int incEnd = pos + delCount;

                if (pastEnd <= pos) {
                    pos -= pastDel;
                } else if (past.position() < incEnd) {
                    // Overlapping delete: shrink incoming delete by the already-deleted overlap
                    int overlapStart = Math.max(pos, past.position());
                    int overlapEnd = Math.min(incEnd, pastEnd);
                    int overlap = Math.max(0, overlapEnd - overlapStart);
                    delCount = Math.max(0, delCount - overlap);
                    if (past.position() < pos) {
                        pos = past.position();
                    }
                }
            }
        }

        return new int[]{pos, delCount};
    }

    private void scheduleSnapshot(String docId, DocumentState state) {
        ScheduledFuture<?> existing = pendingSnapshots.get(docId);
        if (existing != null && !existing.isDone()) {
            existing.cancel(false);
        }

        ScheduledFuture<?> next = snapshotScheduler.schedule(() -> {
            try {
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
        snapshotScheduler.shutdown();
    }
}
