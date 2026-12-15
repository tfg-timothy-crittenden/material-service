package com.timcritt.tfg.infrastructure.web.contoller;

import com.timcritt.tfg.application.port.outbound.StorageRepositoryPort;
import com.timcritt.tfg.infrastructure.security.authorization.MaterialReadAuthorizationService;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class StorageControllerTest {

    private final StorageRepositoryPort storageRepository =
            mock(StorageRepositoryPort.class);

    private final MaterialReadAuthorizationService authorizationService =
            mock(MaterialReadAuthorizationService.class);

    private final StorageController controller =
            new StorageController(storageRepository, authorizationService);

    @Test
    void generatePresignedUrl_authorizesBeforeSigning() {
        when(storageRepository.generatePresignedUrl(
                "toefl", "audio.mp3", 3600L))
                .thenReturn("http://localhost:9000/signed-url");

        var response = controller.generatePresignedUrl(
                "toefl", "audio.mp3");

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody())
                .isEqualTo("http://localhost:9000/signed-url");

        InOrder order = inOrder(authorizationService, storageRepository);

        order.verify(authorizationService).assertCanReadAsset("audio.mp3");
        order.verify(storageRepository)
                .generatePresignedUrl("toefl", "audio.mp3", 3600L);
    }

    @Test
    void generatePresignedUrl_whenAccessDenied_neverSigns() {
        doThrow(new AccessDeniedException("Denied"))
                .when(authorizationService)
                .assertCanReadAsset("audio.mp3");

        assertThatThrownBy(() ->
                controller.generatePresignedUrl("toefl", "audio.mp3"))
                .isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(storageRepository);
    }

    @Test
    void generatePresignedUrl_whenBucketInvalid_neverSigns() {
        assertThatThrownBy(() ->
                controller.generatePresignedUrl("other-bucket", "audio.mp3"))
                .isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(authorizationService, storageRepository);
    }
}
