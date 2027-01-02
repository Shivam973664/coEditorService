package com.docs.CoEditing.controller;

import com.docs.CoEditing.model.CreateDocumentRequest;
import com.docs.CoEditing.model.DocumentDetail;
import com.docs.CoEditing.model.DocumentSummary;
import com.docs.CoEditing.model.UpdateTitleRequest;
import com.docs.CoEditing.service.DocumentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/docs")
public class DocumentRestController {
    private final DocumentService documentService;

    public DocumentRestController(DocumentService documentService) {
        this.documentService = documentService;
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
}
