package com.company.autoplatform.ai;

import com.company.autoplatform.common.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class AiRequirementAssetStorageServiceTests {

    @TempDir
    Path directory;

    private Path root;
    private AiRequirementAssetStorageService service;

    @BeforeEach
    void setUp() {
        root = directory.resolve("storage");
        service = new AiRequirementAssetStorageService(root.toString());
    }

    @Test
    void uploadsLoadsAndDeletesUsingLegacyRelativePath() throws IOException {
        MockMultipartFile file = new MockMultipartFile("file", "证据.png", "image/png", new byte[] {1, 2, 3});
        String path = service.storeUploaded(1L, file).storedPath();
        String legacyPath = path.replace('/', '\\');

        assertThat(service.loadResource(attachment(legacyPath)).getContentAsByteArray()).containsExactly(1, 2, 3);
        service.delete(legacyPath);
        assertThat(root.resolve(path)).doesNotExist();
        service.delete(null);
        service.delete(" ");
    }

    @ParameterizedTest
    @ValueSource(strings = {"../outside.png", "..\\outside.png", ".", "nested/..", "/outside.png", "C:/outside.png"})
    void refusesUnsafeReadsAndDeletesWithoutChangingOutsideFile(String path) throws IOException {
        Path outside = directory.resolve("outside.png");
        Files.write(outside, new byte[] {4, 5, 6});

        assertThatThrownBy(() -> service.loadResource(attachment(path))).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.delete(path)).isInstanceOf(BadRequestException.class);
        assertThat(Files.readAllBytes(outside)).containsExactly(4, 5, 6);
    }

    @Test
    void refusesUploadsThroughSymbolicLinkOutsideRoot() throws IOException {
        Files.createDirectories(root);
        Path outside = Files.createDirectory(directory.resolve("outside"));
        try {
            Files.createSymbolicLink(root.resolve("user-1"), outside);
        } catch (UnsupportedOperationException | IOException exception) {
            assumeTrue(false, "Symbolic link creation unavailable: " + exception.getClass().getSimpleName());
        }
        MockMultipartFile file = new MockMultipartFile("file", "证据.png", "image/png", new byte[] {1, 2, 3});

        assertThatThrownBy(() -> service.storeUploaded(1L, file).storedPath()).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.storeExtracted(1L, "提取.png", new byte[] {1}, "image/png"))
                .isInstanceOf(BadRequestException.class);
        try (var files = Files.list(outside)) {
            assertThat(files).isEmpty();
        }
    }

    @Test
    void extractedImagesUseSameBoundaryForSavingAndByteReads() throws IOException {
        String path = service.storeExtracted(1L, "提取.png", new byte[] {7, 8}, "image/png").storedPath();

        assertThat(service.loadBytes(path)).containsExactly(7, 8);
        Files.write(directory.resolve("outside.png"), new byte[] {9});
        assertThatThrownBy(() -> service.loadBytes("../outside.png")).isInstanceOf(BadRequestException.class);
        assertThat(Files.readAllBytes(directory.resolve("outside.png"))).containsExactly(9);
    }

    private AiRequirementAssetEntity attachment(String path) {
        AiRequirementAssetEntity entity = new AiRequirementAssetEntity();
        entity.setStoredPath(path);
        entity.setFileName("证据.png");
        return entity;
    }
}
