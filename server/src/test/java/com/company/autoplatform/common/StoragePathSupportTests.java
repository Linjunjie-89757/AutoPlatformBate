package com.company.autoplatform.common;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class StoragePathSupportTests {

    @TempDir
    Path directory;

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", ".", "nested/..", "../outside.txt", "../root-sibling/file.txt",
            "..\\outside.txt", "/tmp/outside.txt", "C:/outside.txt", "C:outside.txt",
            "\\\\server\\share\\file.txt", "invalid\0path"})
    void rejectsInvalidOrEscapingPaths(String path) {
        Path root = directory.resolve("root");

        assertThatThrownBy(() -> StoragePathSupport.resolveUnderRoot(root, path))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("文件存储路径无效");
    }

    @Test
    void supportsNewDirectoriesAndLegacyWindowsSeparators() throws IOException {
        Path root = directory.resolve("root");
        Path expected = root.resolve("workspace-1/report-2/file.txt");

        assertThat(StoragePathSupport.resolveUnderRoot(root, "workspace-1/report-2/file.txt")).isEqualTo(expected);
        Files.createDirectories(expected.getParent());
        Files.writeString(expected, "existing file");
        assertThat(StoragePathSupport.resolveUnderRoot(root, "workspace-1\\report-2\\file.txt")).isEqualTo(expected);
    }

    @Test
    void rejectsAbsolutePathsEvenWhenTheyPointInsideRoot() throws IOException {
        Path root = Files.createDirectory(directory.resolve("root"));

        assertThatThrownBy(() -> StoragePathSupport.resolveUnderRoot(root, root.resolve("file.txt").toString()))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void rejectsSymbolicLinksToOutsideFilesAndDirectories() throws IOException {
        Path root = Files.createDirectory(directory.resolve("root"));
        Path outside = Files.createDirectory(directory.resolve("outside"));
        Files.writeString(outside.resolve("file.txt"), "outside");
        createSymbolicLink(root.resolve("linked"), outside);
        createSymbolicLink(root.resolve("file.txt"), outside.resolve("file.txt"));

        assertThatThrownBy(() -> StoragePathSupport.resolveUnderRoot(root, "linked/file.txt"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> StoragePathSupport.resolveUnderRoot(root, "linked/new/subdirectory/file.txt"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> StoragePathSupport.resolveUnderRoot(root, "file.txt"))
                .isInstanceOf(BadRequestException.class);
        assertThat(Files.readString(outside.resolve("file.txt"))).isEqualTo("outside");
    }

    @Test
    void rejectsDanglingSymbolicLinks() throws IOException {
        Path root = Files.createDirectory(directory.resolve("root"));
        createSymbolicLink(root.resolve("linked"), directory.resolve("missing"));

        assertThatThrownBy(() -> StoragePathSupport.resolveUnderRoot(root, "linked/new.txt"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void acceptsConfiguredSymbolicRootAndLinksWithinRoot() throws IOException {
        Path realRoot = Files.createDirectory(directory.resolve("real-root"));
        Path inside = Files.createDirectory(realRoot.resolve("inside"));
        Path root = directory.resolve("root");
        createSymbolicLink(root, realRoot);
        createSymbolicLink(realRoot.resolve("linked"), inside);

        assertThat(StoragePathSupport.resolveUnderRoot(root, "linked/file.txt"))
                .isEqualTo(root.resolve("linked/file.txt"));
    }

    private void createSymbolicLink(Path link, Path target) throws IOException {
        try {
            Files.createSymbolicLink(link, target);
        } catch (UnsupportedOperationException | IOException exception) {
            assumeTrue(false, "Symbolic link creation unavailable: " + exception.getClass().getSimpleName());
        }
    }
}
