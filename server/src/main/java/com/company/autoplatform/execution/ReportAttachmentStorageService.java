package com.company.autoplatform.execution;

import com.company.autoplatform.common.AbstractLocalFileStorage;
import com.company.autoplatform.common.BadRequestException;
import com.company.autoplatform.common.StoragePathSupport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class ReportAttachmentStorageService extends AbstractLocalFileStorage {

    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024L;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "txt", "log", "json", "csv", "xml", "yaml", "yml", "png", "jpg", "jpeg", "webp", "pdf", "zip"
    );

    public ReportAttachmentStorageService(@Value("${app.report.storage-root:./data/report-files}") String storageRoot) {
        super(storageRoot);
    }

    public List<StoredReportFile> storeAll(Long workspaceId, Long reportId, List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            throw new BadRequestException("请先选择要上传的附件");
        }
        files.forEach(this::validateFile);

        List<StoredReportFile> storedFiles = new ArrayList<>();
        try {
            for (MultipartFile file : files) {
                storedFiles.add(storeSingle(workspaceId, reportId, file));
            }
            return storedFiles;
        } catch (RuntimeException exception) {
            for (StoredReportFile storedFile : storedFiles) {
                delete(storedFile.storedPath());
            }
            throw exception;
        }
    }

    public void delete(String storedPath) {
        deleteStoredFile(storedPath, true);
    }

    public ReportFileDownload load(ReportAttachmentEntity attachment) {
        Resource resource = requireExistingResource(
                attachment.getStoredPath(), "附件文件不存在或已被清理", "附件下载路径无效");
        return new ReportFileDownload(
                resource,
                attachment.getFileName(),
                normalizeContentType(attachment.getContentType()),
                attachment.getFileSize() == null ? 0L : attachment.getFileSize()
        );
    }

    private StoredReportFile storeSingle(Long workspaceId, Long reportId, MultipartFile file) {
        String originalName = cleanFileName(file);
        String extension = resolveExtension(originalName);
        String storedName = UUID.randomUUID() + "." + extension;
        Path relativePath = Paths.get("workspace-" + workspaceId, "report-" + reportId, storedName);
        Path target = StoragePathSupport.resolveUnderRoot(storageRoot, relativePath.toString());
        try {
            Files.createDirectories(target.getParent());
            file.transferTo(target);
        } catch (IOException exception) {
            throw new BadRequestException("附件保存失败");
        }
        return new StoredReportFile(relativePath.toString().replace('\\', '/'), normalizeContentType(file.getContentType()), file.getSize());
    }

    private void validateFile(MultipartFile file) {
        if (file == null || !StringUtils.hasText(file.getOriginalFilename())) {
            throw new BadRequestException("请先选择要上传的附件");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BadRequestException("附件大小不能超过 5MB");
        }
        String extension = resolveExtension(cleanFileName(file));
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BadRequestException("当前附件类型暂不支持上传");
        }
    }

    private String cleanFileName(MultipartFile file) {
        return cleanFileName(file, "attachment");
    }

    private String resolveExtension(String fileName) {
        return resolveExtension(fileName, "附件文件名缺少扩展名");
    }
}
