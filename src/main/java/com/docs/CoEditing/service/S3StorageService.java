package com.docs.CoEditing.service;

import com.docs.CoEditing.model.DocumentDetail;
import com.docs.CoEditing.model.DocumentVersion;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
public class S3StorageService {
    private static final String PREFIX = "docs/";

    private final S3Client s3Client;
//    Spring Boot 4 uses Jackson 3's JsonMapper (tools.jackson.databind.json.JsonMapper) by default:
    private final JsonMapper jsonMapper;
    private final String bucketName;

    public S3StorageService(
            S3Client s3Client,
            JsonMapper jsonMapper,
            @Value("${app.s3.bucket}") String bucketName
    ) {
        this.s3Client = s3Client;
        this.jsonMapper = jsonMapper;
        this.bucketName = bucketName;
    }

    public void saveDocument(DocumentDetail detail) {
        byte[] jsonBytes = jsonMapper.writeValueAsBytes(detail);

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(keyFor(detail.id()))
                .contentType("application/json")
                .build();

        s3Client.putObject(request, RequestBody.fromBytes(jsonBytes));
    }

    public Optional<DocumentDetail> loadDocument(String docId) {
        return loadByKey(keyFor(docId));
    }

    public List<DocumentDetail> loadAllDocuments() {
        ListObjectsV2Request listRequest = ListObjectsV2Request.builder()
                .bucket(bucketName)
                .prefix(PREFIX)
                .build();

        ListObjectsV2Response response = s3Client.listObjectsV2(listRequest);
        List<DocumentDetail> docs = new ArrayList<>();

        for (S3Object obj : response.contents()) {
            if (obj.key().endsWith(".json")) {
                loadByKey(obj.key()).ifPresent(docs::add);
            }
        }
        return docs;
    }

    public void deleteDocument(String docId) {
        DeleteObjectRequest request = DeleteObjectRequest.builder()
                .bucket(bucketName)
                .key(keyFor(docId))
                .build();

        s3Client.deleteObject(request);
    }

    private Optional<DocumentDetail> loadByKey(String key) {
        try {
            GetObjectRequest request = GetObjectRequest.builder()
                    .bucket(bucketName)
                    .key(key)
                    .build();

            byte[] bytes = s3Client.getObjectAsBytes(request).asByteArray();
            return Optional.of(jsonMapper.readValue(bytes, DocumentDetail.class));
        } catch (NoSuchKeyException e) {
            return Optional.empty();
        }
    }

    private String keyFor(String docId) {
        return PREFIX + docId + ".json";
    }

    public List<DocumentVersion> listVersions(String docId) {
        String key = keyFor(docId);

        ListObjectVersionsRequest request = ListObjectVersionsRequest.builder()
                .bucket(bucketName)
                .prefix(key)
                .build();

        ListObjectVersionsResponse response = s3Client.listObjectVersions(request);

        return response.versions().stream()
                .filter(v -> v.key().equals(key))
                .map(v -> new DocumentVersion(
                        v.versionId(),
                        v.lastModified(),
                        v.size() != null ? v.size() : 0L,
                        Boolean.TRUE.equals(v.isLatest())
                ))
                .sorted(Comparator.comparing(DocumentVersion::lastModified).reversed())
                .toList();
    }

    public Optional<DocumentDetail> loadDocumentVersion(String docId, String versionId) {
        try {
            GetObjectRequest request = GetObjectRequest.builder()
                    .bucket(bucketName)
                    .key(keyFor(docId))
                    .versionId(versionId)
                    .build();

            byte[] bytes = s3Client.getObjectAsBytes(request).asByteArray();
            return Optional.of(jsonMapper.readValue(bytes, DocumentDetail.class));
        } catch ( S3Exception e) {
            return Optional.empty();
        }
    }
}
