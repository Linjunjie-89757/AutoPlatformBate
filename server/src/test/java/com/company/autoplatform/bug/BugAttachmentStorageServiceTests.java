package com.company.autoplatform.bug;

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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class BugAttachmentStorageServiceTests {

    @TempDir
    Path directory;

    private Path root;
    private BugAttachmentStorageService service;

    @BeforeEach
    void setUp() {
        root = directory.resolve("storage");
        service = new BugAttachmentStorageService(root.toString());
    }

    @Test
    void uploadsLoadsAndDeletesUsingLegacyRelativePath() throws IOException {
        MockMultipartFile file = new MockMultipartFile("file", "证据.png", "image/png", new byte[] {1, 2, 3});
        String path = service.storeAll(1L, 2L, List.of(file)).getFirst().storedPath();
        String legacyPath = path.replace('/', '\\');

        assertThat(service.load(attachment(legacyPath)).resource().getContentAsByteArray()).containsExactly(1, 2, 3);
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

        assertThatThrownBy(() -> service.load(attachment(path)).resource()).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.delete(path)).isInstanceOf(BadRequestException.class);
        assertThat(Files.readAllBytes(outside)).containsExactly(4, 5, 6);
    }

    @Test
    void refusesUploadsThroughSymbolicLinkOutsideRoot() throws IOException {
        Files.createDirectories(root);
        Path outside = Files.createDirectory(directory.resolve("outside"));
        try {
            Files.createSymbolicLink(root.resolve("workspace-1"), outside);
        } catch (UnsupportedOperationException | IOException exception) {
            assumeTrue(false, "Symbolic link creation unavailable: " + exception.getClass().getSimpleName());
        }
        MockMultipartFile file = new MockMultipartFile("file", "证据.png", "image/png", new byte[] {1, 2, 3});

        assertThatThrownBy(() -> service.storeAll(1L, 2L, List.of(file)).getFirst().storedPath()).isInstanceOf(BadRequestException.class);
        try (var files = Files.list(outside)) {
            assertThat(files).isEmpty();
        }
    }

    @Test
    void removesOnlyRequestedBugDirectory() throws IOException {
        MockMultipartFile file = new MockMultipartFile("file", "证据.png", "image/png", new byte[] {1});
        String removed = service.storeAll(1L, 2L, List.of(file)).getFirst().storedPath();
        String retained = service.storeAll(1L, 3L, List.of(file)).getFirst().storedPath();

        service.deleteBugDirectory(1L, 2L);

        assertThat(root.resolve(removed)).doesNotExist();
        assertThat(root.resolve(retained)).exists();
    }

    @Test
    void refusesDeletingBugDirectoryThroughExternalSymbolicLink() throws IOException {
        Files.createDirectories(root);
        Path outside = Files.createDirectory(directory.resolve("outside"));
        Path evidence = Files.createDirectories(outside.resolve("bug-2")).resolve("evidence.png");
        Files.write(evidence, new byte[] {7});
        try {
            Files.createSymbolicLink(root.resolve("workspace-1"), outside);
        } catch (UnsupportedOperationException | IOException exception) {
            assumeTrue(false, "Symbolic link creation unavailable: " + exception.getClass().getSimpleName());
        }

        assertThatThrownBy(() -> service.deleteBugDirectory(1L, 2L)).isInstanceOf(BadRequestException.class);
        assertThat(Files.readAllBytes(evidence)).containsExactly(7);
    }

    private BugAttachmentEntity attachment(String path) {
        BugAttachmentEntity entity = new BugAttachmentEntity();
        entity.setStoredPath(path);
        entity.setFileName("证据.png");
        return entity;
    }
}
