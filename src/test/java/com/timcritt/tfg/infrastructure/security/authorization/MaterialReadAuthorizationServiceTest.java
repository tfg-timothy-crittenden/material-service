package com.timcritt.tfg.infrastructure.security.authorization;

import com.timcritt.tfg.application.port.outbound.MaterialNodeRepositoryPort;
import com.timcritt.tfg.application.port.outbound.MaterialAssetRepositoryPort;
import java.util.List;
import java.util.Optional;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class MaterialReadAuthorizationServiceTest {

    private final ClassroomAuthorizationPort authorizationPort = mock(ClassroomAuthorizationPort.class);
    private final ObjectProvider<ClassroomAuthorizationPort> authorizationPortProvider =
            new StaticListableBeanFactory(java.util.Map.of("authorizationPort", authorizationPort))
                    .getBeanProvider(ClassroomAuthorizationPort.class);
    private final ClassroomAuthorizationProperties properties = new ClassroomAuthorizationProperties();
    private final MaterialNodeRepositoryPort nodeRepository =
            mock(MaterialNodeRepositoryPort.class);
    private final MaterialAssetRepositoryPort assetRepository =
            mock(MaterialAssetRepositoryPort.class);

    private final MaterialReadAuthorizationService service =
            new MaterialReadAuthorizationService(
                    authorizationPortProvider,
                    properties,
                    nodeRepository,
                    assetRepository);

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void assertCanRead_usesJwtUserIdAndDelegatesToActivePort() {
        properties.setEnabled(true);
        SecurityContextHolder.getContext().setAuthentication(jwtAuthentication());
        when(authorizationPort.checkReadAccess("user-123", 15L))
                .thenReturn(new ClassroomAuthorizationPort.MaterialAccessCheckResponse(true, null, "STUDENT"));

        service.assertCanRead(15L);

        verify(authorizationPort, times(1)).checkReadAccess("user-123", 15L);
    }

    @Test
    void assertCanRead_whenAuthorizationServiceUnavailableAndFailOpen_allowsRequest() {
        properties.setEnabled(true);
        properties.setFailOpen(true);
        SecurityContextHolder.getContext().setAuthentication(authenticatedUser());
        doThrow(new ClassroomAuthorizationUnavailableException("grpc down", null))
                .when(authorizationPort).checkReadAccess("user-123", 15L);

        assertThatCode(() -> service.assertCanRead(15L)).doesNotThrowAnyException();
        verify(authorizationPort, times(1)).checkReadAccess("user-123", 15L);
    }

    @Test
    void assertCanRead_whenDenied_throwsAccessDeniedException() {
        properties.setEnabled(true);
        SecurityContextHolder.getContext().setAuthentication(authenticatedUser());
        when(authorizationPort.checkReadAccess(eq("user-123"), eq(15L)))
                .thenReturn(new ClassroomAuthorizationPort.MaterialAccessCheckResponse(false, "not assigned", "NONE"));

        assertThatThrownBy(() -> service.assertCanRead(15L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Access denied to material 15");
    }

    @Test
    void assertCanRead_whenEnabledButNoAuthorizationClientConfigured_throwsUnavailable() {
        MaterialReadAuthorizationService serviceWithoutClient = new MaterialReadAuthorizationService(
                new StaticListableBeanFactory().getBeanProvider(ClassroomAuthorizationPort.class),
                properties,
                nodeRepository,
                assetRepository);
        properties.setEnabled(true);
        SecurityContextHolder.getContext().setAuthentication(authenticatedUser());

        assertThatThrownBy(() -> serviceWithoutClient.assertCanRead(15L))
                .isInstanceOf(ClassroomAuthorizationUnavailableException.class)
                .hasMessageContaining("no authorization transport client is configured");
    }


    @Test
    void assertCanRead_adminDoesNotRequireClassroomAssignment() {
        properties.setEnabled(true);

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "3",
                        "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                )
        );

        assertThatCode(() -> service.assertCanRead(15L))
                .doesNotThrowAnyException();

        verifyNoInteractions(authorizationPort);
    }

    @Test
    void assertCanReadNode_resolvesOwningMaterialAndAuthorizes() {
        properties.setEnabled(true);
        SecurityContextHolder.getContext().setAuthentication(authenticatedUser());

        when(nodeRepository.findMaterialIdByNodeId(150L))
                .thenReturn(Optional.of(15L));

        when(authorizationPort.checkReadAccess("user-123", 15L))
                .thenReturn(new ClassroomAuthorizationPort.MaterialAccessCheckResponse(
                        true, null, "STUDENT"));

        assertThatCode(() -> service.assertCanReadNode(150L))
                .doesNotThrowAnyException();

        verify(authorizationPort).checkReadAccess("user-123", 15L);
    }

    @Test
    void assertCanReadNode_whenUnknown_deniesAccess() {
        when(nodeRepository.findMaterialIdByNodeId(999L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.assertCanReadNode(999L))
                .isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(authorizationPort);
    }

    @Test
    void assertCanReadNode_whenMaterialDenied_deniesAccess() {
        properties.setEnabled(true);
        SecurityContextHolder.getContext().setAuthentication(authenticatedUser());

        when(nodeRepository.findMaterialIdByNodeId(150L))
                .thenReturn(Optional.of(15L));

        when(authorizationPort.checkReadAccess("user-123", 15L))
                .thenReturn(new ClassroomAuthorizationPort.MaterialAccessCheckResponse(
                        false, "not assigned", "NONE"));

        assertThatThrownBy(() -> service.assertCanReadNode(150L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void assertCanReadAsset_resolvesOwningMaterialAndAuthorizes() {
        properties.setEnabled(true);
        SecurityContextHolder.getContext().setAuthentication(authenticatedUser());

        when(assetRepository.findMaterialIdsByStorageKey("audio.mp3"))
                .thenReturn(List.of(15L));

        when(authorizationPort.checkReadAccess("user-123", 15L))
                .thenReturn(new ClassroomAuthorizationPort.MaterialAccessCheckResponse(
                        true, null, "STUDENT"));

        assertThatCode(() -> service.assertCanReadAsset("audio.mp3"))
                .doesNotThrowAnyException();

        verify(authorizationPort).checkReadAccess("user-123", 15L);
    }

    @Test
    void assertCanReadAsset_whenUnknown_deniesAccess() {
        when(assetRepository.findMaterialIdsByStorageKey("unknown.mp3"))
                .thenReturn(List.of());

        assertThatThrownBy(() -> service.assertCanReadAsset("unknown.mp3"))
                .isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(authorizationPort);
    }

    @Test
    void assertCanReadAsset_whenOwnershipAmbiguous_deniesAccess() {
        when(assetRepository.findMaterialIdsByStorageKey("shared.mp3"))
                .thenReturn(List.of(15L, 16L));

        assertThatThrownBy(() -> service.assertCanReadAsset("shared.mp3"))
                .isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(authorizationPort);
    }

    @Test
    void assertCanReadAsset_whenMaterialDenied_deniesAccess() {
        properties.setEnabled(true);
        SecurityContextHolder.getContext().setAuthentication(authenticatedUser());

        when(assetRepository.findMaterialIdsByStorageKey("audio.mp3"))
                .thenReturn(List.of(15L));

        when(authorizationPort.checkReadAccess("user-123", 15L))
                .thenReturn(new ClassroomAuthorizationPort.MaterialAccessCheckResponse(
                        false, "not assigned", "NONE"));

        assertThatThrownBy(() -> service.assertCanReadAsset("audio.mp3"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void assertCanRead_whenAuthorizationUnavailableAndFailClosed_deniesAccess() {
        properties.setEnabled(true);
        properties.setFailOpen(false);
        SecurityContextHolder.getContext().setAuthentication(authenticatedUser());

        doThrow(new ClassroomAuthorizationUnavailableException("grpc down", null))
                .when(authorizationPort).checkReadAccess("user-123", 15L);

        assertThatThrownBy(() -> service.assertCanRead(15L))
                .isInstanceOf(ClassroomAuthorizationUnavailableException.class);
    }

    private static JwtAuthenticationToken jwtAuthentication() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("userId", "user-123")
                .build();
        return new JwtAuthenticationToken(jwt);
    }

    private static UsernamePasswordAuthenticationToken authenticatedUser() {
        return new UsernamePasswordAuthenticationToken("user-123", "n/a", java.util.List.of());
    }
}
