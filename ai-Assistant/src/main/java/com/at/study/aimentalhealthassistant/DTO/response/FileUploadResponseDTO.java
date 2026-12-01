package com.at.study.aimentalhealthassistant.DTO.response;

import lombok.Data;

/**
 * 文件上传结果
 */
@Data
public class FileUploadResponseDTO {
    /** 文件访问地址（完整 URL） */
    private String url;
    /** 存储文件名（UUID 重命名后） */
    private String fileName;
    /** 原始文件名 */
    private String originalName;
    /** 文件大小（字节） */
    private long size;
}
