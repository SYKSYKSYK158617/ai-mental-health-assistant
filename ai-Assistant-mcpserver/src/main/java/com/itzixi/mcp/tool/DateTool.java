package com.itzixi.mcp.tool;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

@Component
@Slf4j
public class DateTool {
    @Tool(description = "根据所在时区获取当前日期和时间。返回格式：yyyy-MM-dd HH:mm:ss")
    public String getCurrentDateByTimeZone(String cityName,String zoneId){
        log.info("调用MCP工具方法：getCurrentDateByTimeZone，参数：{}", cityName,zoneId);
        ZoneId zone = ZoneId.of(zoneId);

        // 获取当前时间
        ZonedDateTime zonedDateTime = ZonedDateTime.now(zone);
        String currentDate = String.format("当前的时间是：%s", zonedDateTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));

        log.info( "当前的时间是：{}", currentDate);
        return currentDate;
    }
    @Tool(description = "获取当前日期和时间。")
    public LocalDate getCurrentDate(){
        log.info("调用MCP工具方法：getCurrentDate");
        LocalDate currentDate = LocalDate.now();
        log.info( "当前的时间是：{}", currentDate);
        return currentDate;
    }



}

