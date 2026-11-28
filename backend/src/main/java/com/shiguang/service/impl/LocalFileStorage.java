package com.shiguang.service.impl;

import com.shiguang.common.BizException;
import com.shiguang.common.ErrorCode;
import com.shiguang.config.AppProperties;
import com.shiguang.service.FileStorage;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 本地磁盘实现：图片落在配置的上传目录下，按类别分子目录。
 */
@Service
public class LocalFileStorage implements FileStorage {

    private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "webp");

    private final Path root;

    public LocalFileStorage(AppProperties properties) {
        this.root = Path.of(properties.getUploadDir()).toAbsolutePath().normalize();
    }

    @Override
    public String storeImage(MultipartFile file, String category) {
        if (file == null || file.isEmpty()) {
            throw new BizException("请选择图片");
        }
        String contentType = file.getContentType() == null ? "" : file.getContentType();
        if (!contentType.startsWith("image/")) {
            throw new BizException("只能上传图片");
        }
        String ext = extensionOf(file.getOriginalFilename());
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BizException("仅支持 jpg、png、webp 图片");
        }
        String safeCategory = category.replaceAll("[^a-zA-Z0-9_-]", "");
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path dir = root.resolve(safeCategory);
        try {
            Files.createDirectories(dir);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, dir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "图片保存失败，请稍后再试");
        }
        return "/uploads/" + safeCategory + "/" + filename;
    }

    private String extensionOf(String original) {
        if (original == null || !original.contains(".")) {
            return "";
        }
        return original.substring(original.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }
}
