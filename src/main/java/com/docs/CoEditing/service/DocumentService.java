package com.docs.CoEditing.service;

import com.docs.CoEditing.model.DocumentDetail;
import com.docs.CoEditing.model.DocumentState;
import com.docs.CoEditing.model.DocumentSummary;
import com.docs.CoEditing.model.DocumentVersion;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class DocumentService {
    private final S3StorageService s3Storage;
    private final Map<String, DocumentState> cache = new ConcurrentHashMap<>();

    @Value("${app.max-documents:50}")
    private static final int MAX_DOCUMENTS = 50;

    public DocumentService(S3StorageService s3Storage) {
        this.s3Storage = s3Storage;
    }

    @PostConstruct
    public void loadExistingFromS3() {
        for (DocumentDetail detail : s3Storage.loadAllDocuments()) {
            cache.put(detail.id(), DocumentState.fromDetail(detail));
        }
    }

    public List<DocumentSummary> listDocuments() {
        return cache.values().stream()
                .map(DocumentState::toSummary)
                .sorted(Comparator.comparing(DocumentSummary::updatedAt).reversed())
                .toList();
    }

    public DocumentDetail getDocument(String docId) {
        return getStateOrThrow(docId).toDetail();
    }

    public DocumentDetail createDocument(String rawTitle) {

        if (cache.size() >= MAX_DOCUMENTS) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Demo limit reached (max " + MAX_DOCUMENTS + " documents). Please delete an existing document first."
            );
        }

        String title = (rawTitle == null || rawTitle.isBlank()) ? "Untitled Document" : rawTitle.trim();
        String id = UUID.randomUUID().toString();
        DocumentState state = new DocumentState(id, title);

        DocumentDetail detail = state.toDetail();
        s3Storage.saveDocument(detail);
        cache.put(id, state);
        return detail;
    }

    public DocumentDetail updateTitle(String docId, String rawTitle) {
        DocumentState state = getStateOrThrow(docId);
        String title = (rawTitle == null || rawTitle.isBlank()) ? "Untitled Document" : rawTitle.trim();
        state.setTitle(title);

        DocumentDetail detail = state.toDetail();
        s3Storage.saveDocument(detail);
        return detail;
    }

    public void deleteDocument(String docId) {
        if (cache.remove(docId) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found: " + docId);
        }
        s3Storage.deleteDocument(docId);
    }

    public void persistSnapshot(DocumentState state) {
        s3Storage.saveDocument(state.toDetail());
    }

    // Used by OtEngineService in Step 4
    public DocumentState getStateOrThrow(String docId) {
        DocumentState state = cache.get(docId);
        if (state != null) {
            return state;
        }

        // Fallback to S3 in case it wasn't cached yet
        return s3Storage.loadDocument(docId)
                .map(detail -> {
                    DocumentState loaded = DocumentState.fromDetail(detail);
                    cache.put(docId, loaded);
                    return loaded;
                })
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found: " + docId));
    }


    public List<DocumentVersion> listVersions(String docId) {
        getStateOrThrow(docId); // Ensures 404 if document doesn't exist
        return s3Storage.listVersions(docId);
    }

    public DocumentDetail restoreVersion(String docId, String versionId) {
        DocumentState state = getStateOrThrow(docId);

        DocumentDetail historical = s3Storage.loadDocumentVersion(docId, versionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Version not found: " + versionId
                ));

        state.restoreFrom(historical);

        // Save restored state as the new current S3 version (non-destructive, like Google Docs)
        DocumentDetail updated = state.toDetail();
        s3Storage.saveDocument(updated);
        return updated;
    }
}
