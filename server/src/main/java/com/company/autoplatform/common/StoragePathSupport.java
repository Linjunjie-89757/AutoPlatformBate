package com.company.autoplatform.common;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;

public final class StoragePathSupport {

    private StoragePathSupport() {
    }

    public static Path resolveUnderRoot(Path storageRoot, String storedPath) {
        if (storedPath == null || storedPath.isBlank()) {
            throw new BadRequestException("文件存储路径无效");
        }
        // Records written on Windows must also work when deployed on Linux.
        String relativePath = storedPath.replace('\\', '/');
        boolean windowsDrivePath = relativePath.length() >= 2
                && Character.isLetter(relativePath.charAt(0))
                && relativePath.charAt(1) == ':';
        if (relativePath.startsWith("/") || windowsDrivePath) {
            throw new BadRequestException("文件存储路径无效");
        }
        Path root = storageRoot.toAbsolutePath().normalize();
        try {
            Path target = root.resolve(relativePath).normalize();
            if (!target.startsWith(root) || target.equals(root)) {
                throw new BadRequestException("文件存储路径无效");
            }
            if (Files.exists(root, LinkOption.NOFOLLOW_LINKS)) {
                Path existingParent = target;
                while (!Files.exists(existingParent, LinkOption.NOFOLLOW_LINKS)) {
                    existingParent = existingParent.getParent();
                }
                // Check existing ancestors as uploads may create the final directories.
                if (!existingParent.toRealPath().startsWith(root.toRealPath())) {
                    throw new BadRequestException("文件存储路径无效");
                }
            }
            return target;
        } catch (InvalidPathException | IOException exception) {
            throw new BadRequestException("文件存储路径无效");
        }
    }
}
