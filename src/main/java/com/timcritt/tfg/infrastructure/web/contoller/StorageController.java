package com.timcritt.tfg.infrastructure.web.contoller;

import com.timcritt.tfg.application.port.outbound.StorageRepositoryPort;
import com.timcritt.tfg.infrastructure.security.authorization.MaterialReadAuthorizationService;
import com.timcritt.tfg.infrastructure.web.openapi.StandardApiErrorResponses;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/storage")
public class StorageController {

    private static final long DEFAULT_EXPIRATION_SECONDS = 3600L;
    private static final String MATERIAL_BUCKET = "toefl";

    private final StorageRepositoryPort storageRepositoryPort;
    private final MaterialReadAuthorizationService authorizationService;

    public StorageController(
            StorageRepositoryPort storageRepositoryPort,
            MaterialReadAuthorizationService authorizationService) {
        this.storageRepositoryPort = storageRepositoryPort;
        this.authorizationService = authorizationService;
    }

    @GetMapping("/presigned-url")
    @StandardApiErrorResponses
    public ResponseEntity<String> generatePresignedUrl(
            @RequestParam String bucket,
            @RequestParam String objectKey) {

        if (!MATERIAL_BUCKET.equals(bucket)) {
            throw new AccessDeniedException("Storage bucket access denied");
        }

        authorizationService.assertCanReadAsset(objectKey);

        String url = storageRepositoryPort.generatePresignedUrl(
                MATERIAL_BUCKET,
                objectKey,
                DEFAULT_EXPIRATION_SECONDS
        );

        return ResponseEntity.ok(url);
    }
}
