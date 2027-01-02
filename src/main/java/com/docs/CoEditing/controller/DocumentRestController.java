package com.docs.CoEditing.controller;

import com.docs.CoEditing.model.*;
import com.docs.CoEditing.service.DocumentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/docs")
public class DocumentRestController {
    private final DocumentService documentService;

//    might be changed
   private final SimpMessagingTemplate messagingTemplate;


    public DocumentRestController(DocumentService documentService, SimpMessagingTemplate messagingTemplate) {
        this.documentService = documentService;
        this.messagingTemplate = messagingTemplate;
    }

    @GetMapping
    public List<DocumentSummary> listDocuments() {
        return documentService.listDocuments();
    }

    @GetMapping("/{docId}")
    public DocumentDetail getDocument(@PathVariable String docId) {
        return documentService.getDocument(docId);
    }

    @PostMapping
    public ResponseEntity<DocumentDetail> createDocument(@RequestBody CreateDocumentRequest request) {
        DocumentDetail created = documentService.createDocument(request.title());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/{docId}")
    public DocumentDetail updateTitle(@PathVariable String docId, @RequestBody UpdateTitleRequest request) {
        return documentService.updateTitle(docId, request.title());
    }

    @DeleteMapping("/{docId}")
    public ResponseEntity<Void> deleteDocument(@PathVariable String docId) {
        documentService.deleteDocument(docId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{docId}/versions")
    public List<DocumentVersion> listVersions(@PathVariable String docId) {
        return documentService.listVersions(docId);
    }

    @PostMapping("/{docId}/versions/{versionId}/restore")
    public DocumentDetail restoreVersion(
            @PathVariable String docId,
            @PathVariable String versionId
    ) {
        DocumentDetail restored = documentService.restoreVersion(docId, versionId);
        // Notify every open browser tab to snap to the restored content
        messagingTemplate.convertAndSend("/topic/doc/" + docId + "/sync", restored);
        return restored;
    }
}
