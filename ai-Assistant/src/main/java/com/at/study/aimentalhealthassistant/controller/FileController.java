package com.at.study.aimentalhealthassistant.controller;

import com.at.study.aimentalhealthassistant.DTO.response.FileUploadResponseDTO;
import com.at.study.aimentalhealthassistant.common.Result;
import com.at.study.aimentalhealthassistant.service.FileService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件接口
 */
@RestController
@RequestMapping("/api/file")
@Slf4j
public class FileController {

    @Autowired
    private FileService fileService;

    /**
     * 文件上传（multipart/form-data，参数名 file）
     * @param file 上传的文件
     * @return 文件访问地址等信息
     */
    @PostMapping("/upload")
    public Result<FileUploadResponseDTO> upload(@RequestParam("file") MultipartFile file) {
        log.info("文件上传: {} ({} bytes)", file.getOriginalFilename(), file.getSize());
        return Result.success(fileService.upload(file));
    }
}
