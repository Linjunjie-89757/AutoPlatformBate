package com.company.autoplatform.webuiautomation;

import com.company.autoplatform.common.AbstractLocalFileStorage;
import com.company.autoplatform.common.BadRequestException;
import com.company.autoplatform.common.StoragePathSupport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class WebUiArtifactStorageService extends AbstractLocalFileStorage {

    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024L;
    private static final String CONTENT_TYPE = "image/png";

    public WebUiArtifactStorageService(@Value("${app.web-ui.storage-root:./data/web-ui-artifacts}") String storageRoot) {
        super(storageRoot);
    }

    StoredArtifact storeScreenshot(Long workspaceId, Long runId, Long stepId, byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new BadRequestException("Screenshot content cannot be empty");
        }
        if (bytes.length > MAX_FILE_SIZE) {
            throw new BadRequestException("Screenshot size cannot exceed 5MB");
        }
        String fileName = "screenshot-" + UUID.randomUUID() + ".png";
        Path relativePath = Paths.get("workspace-" + workspaceId, "run-" + runId, fileName);
        Path target = StoragePathSupport.resolveUnderRoot(storageRoot, relativePath.toString());
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, bytes);
        } catch (IOException exception) {
            throw new BadRequestException("Screenshot save failed");
        }
        return new StoredArtifact(
                fileName,
                CONTENT_TYPE,
                (long) bytes.length,
                relativePath.toString().replace('\\', '/')
        );
    }

    WebUiArtifactFileDownload load(WebUiRunArtifactEntity artifact) {
        Resource resource = requireExistingResource(
                artifact.getStoragePath(), "Screenshot file does not exist or has been cleaned up", "Screenshot download path is invalid");
        return new WebUiArtifactFileDownload(
                resource,
                artifact.getFileName(),
                artifact.getContentType() == null ? CONTENT_TYPE : artifact.getContentType(),
                artifact.getFileSize() == null ? 0L : artifact.getFileSize()
        );
    }

    void delete(String storagePath) {
        deleteStoredFile(storagePath, true);
    }

    record StoredArtifact(
            String fileName,
            String contentType,
            long fileSize,
            String storagePath
    ) {
    }
}
