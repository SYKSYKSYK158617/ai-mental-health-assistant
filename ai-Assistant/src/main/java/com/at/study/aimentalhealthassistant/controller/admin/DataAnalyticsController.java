package com.at.study.aimentalhealthassistant.controller.admin;

import com.at.study.aimentalhealthassistant.DTO.response.DataAnalyticsOverviewResponseDTO;
import com.at.study.aimentalhealthassistant.common.Result;
import com.at.study.aimentalhealthassistant.service.DataAnalyticsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端数据看板
 */
@RestController
@RequestMapping("/api/data-analytics")
@Slf4j
public class DataAnalyticsController {

    @Autowired
    private DataAnalyticsService dataAnalyticsService;

    /**
     * 数据看板总览（系统概览 + 情绪趋势 + 咨询统计 + 用户活跃度）
     * @return
     */
    @GetMapping("/overview")
    public Result<DataAnalyticsOverviewResponseDTO> getAnalyticsOverview() {
        log.info("获取数据看板统计");
        return Result.success(dataAnalyticsService.getOverview());
    }
}
