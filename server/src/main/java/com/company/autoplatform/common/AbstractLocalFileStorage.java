package com.company.autoplatform.common;

import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Shared local-disk storage helpers for the attachment / artifact storage services.
 * Subclasses keep their own validation rules and path layout.
 */
public abstract class AbstractLocalFileStorage {

    protected final Path storageRoot;

    protected AbstractLocalFileStorage(String storageRoot) {
        this.storageRoot = Paths.get(storageRoot).toAbsolutePath().normalize();
    }

    protected Path resolveTarget(String relativePath) {
        return StoragePathSupport.resolveUnderRoot(storageRoot, relativePath);
    }

    protected void deleteStoredFile(String storedPath, boolean cleanEmptyParents) {
        if (storedPath == null || storedPath.isBlank()) {
            return;
        }
        Path target = StoragePathSupport.resolveUnderRoot(storageRoot, storedPath);
        try {
            Files.deleteIfExists(target);
            if (cleanEmptyParents) {
                deleteEmptyParents(target.getParent());
            }
        } catch (IOException ignored) {
        }
    }

    protected void deleteEmptyParents(Path directory) throws IOException {
        Path current = directory;
        while (current != null && current.startsWith(storageRoot) && !current.equals(storageRoot)) {
            if (!Files.exists(current)) {
                current = current.getParent();
                continue;
            }
            try (var stream = Files.list(current)) {
                if (stream.findAny().isPresent()) {
                    return;
                }
            }
            Files.deleteIfExists(current);
            current = current.getParent();
        }
    }

    protected Resource requireExistingResource(String storedPath, String notFoundMessage, String invalidPathMessage) {
        Path target = StoragePathSupport.resolveUnderRoot(storageRoot, storedPath);
        try {
            Resource resource = new UrlResource(target.toUri());
            if (!resource.exists()) {
                throw new BadRequestException(notFoundMessage);
            }
            return resource;
        } catch (MalformedURLException exception) {
            throw new BadRequestException(invalidPathMessage);
        }
    }

    protected static String normalizeContentType(String contentType) {
        return (contentType == null || contentType.isBlank()) ? "application/octet-stream" : contentType;
    }

    protected static String cleanFileName(MultipartFile file, String fallback) {
        String original = file.getOriginalFilename();
        return StringUtils.cleanPath(original == null ? fallback : original);
    }

    protected static String cleanFileName(String fileName) {
        return StringUtils.cleanPath(fileName);
    }

    /**
     * Returns the lower-case extension without the dot. Throws when the file name has no extension.
     */
    protected static String resolveExtension(String fileName, String missingExtensionMessage) {
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == fileName.length() - 1) {
            throw new BadRequestException(missingExtensionMessage);
        }
        return fileName.substring(dotIndex + 1).toLowerCase(java.util.Locale.ROOT);
    }

    protected static String toStoredPath(Path relativePath) {
        return relativePath.toString().replace('\\', '/');
    }
}
