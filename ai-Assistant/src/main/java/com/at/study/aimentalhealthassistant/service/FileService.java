package com.at.study.aimentalhealthassistant.service;

import com.at.study.aimentalhealthassistant.DTO.response.FileUploadResponseDTO;
import com.at.study.aimentalhealthassistant.common.ResultCode;
import com.at.study.aimentalhealthassistant.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 文件上传服务：本地磁盘存储。
 * <p>存储结构：{upload-dir}/yyyy/MM/dd/{uuid}.{ext}，通过 /uploads/** 静态资源映射回访。</p>
 */
@Service
@Slf4j
public class FileService {

    @Value("${app.file.upload-dir:./uploads}")
    private String uploadDir;

    @Value("${app.file.allowed-extensions:jpg,jpeg,png,gif,webp,bmp}")
    private String allowedExtensions;

    @Value("${app.file.max-size-mb:10}")
    private long maxSizeMb;

    public FileUploadResponseDTO upload(MultipartFile file) {
        // 1. 基础校验
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.FILE_UPLOAD_FAILED.getCode(), "上传文件不能为空");
        }

        // 2. 大小校验（multipart 全局限制之上的业务兜底）
        if (file.getSize() > maxSizeMb * 1024L * 1024L) {
            throw new BusinessException(ResultCode.FILE_SIZE_EXCEEDED.getCode(),
                    "文件大小超过 " + maxSizeMb + "MB 限制");
        }

        // 3. 扩展名白名单校验（同时拦截路径穿越：只取最后一个点之后的纯字母数字后缀）
        String originalName = file.getOriginalFilename();
        String extension = extractExtension(originalName);
        Set<String> allowed = Arrays.stream(allowedExtensions.split(","))
                .map(String::trim)
                .map(s -> s.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        if (!allowed.contains(extension)) {
            throw new BusinessException(ResultCode.FILE_TYPE_NOT_SUPPORTED.getCode(),
                    "不支持的文件类型 ." + extension + "，允许：" + allowedExtensions);
        }

        // 4. 按日期分目录存储，UUID 重命名防止覆盖和中文路径问题
        String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        String newFileName = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        Path target;
        try {
            Path dir = Paths.get(uploadDir, datePath.split("/"));
            Files.createDirectories(dir);
            target = dir.resolve(newFileName);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log.error("文件保存失败: {}", originalName, e);
            throw new BusinessException(ResultCode.FILE_SAVE_FAILED.getCode(), "文件保存失败");
        }

        // 5. 构建完整访问 URL（自动带 scheme://host:port，本地/部署环境通用）
        String url = ServletUriComponentsBuilder.fromCurrentContextPath().toUriString()
                + "/uploads/" + datePath + "/" + newFileName;

        log.info("文件上传成功: {} -> {} ({} bytes)", originalName, target, file.getSize());

        FileUploadResponseDTO dto = new FileUploadResponseDTO();
        dto.setUrl(url);
        dto.setFileName(newFileName);
        dto.setOriginalName(originalName);
        dto.setSize(file.getSize());
        return dto;
    }

    /** 提取并校验扩展名：只允许 1-10 位字母数字，防止 ".." / "jsp%00" 之类注入 */
    private String extractExtension(String originalName) {
        if (originalName == null || originalName.isBlank()) {
            throw new BusinessException(ResultCode.FILE_NAME_INVALID.getCode(), "文件名不能为空");
        }
        int dotIndex = originalName.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == originalName.length() - 1) {
            throw new BusinessException(ResultCode.FILE_TYPE_NOT_SUPPORTED.getCode(), "文件缺少扩展名");
        }
        String ext = originalName.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
        if (!ext.matches("[a-z0-9]{1,10}")) {
            throw new BusinessException(ResultCode.FILE_NAME_INVALID.getCode(), "文件扩展名不合法");
        }
        return ext;
    }
}
