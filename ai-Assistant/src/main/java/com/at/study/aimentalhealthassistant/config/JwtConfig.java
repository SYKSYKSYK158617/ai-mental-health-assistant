package com.at.study.aimentalhealthassistant.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component   //？Bean
@ConfigurationProperties(prefix = "jwt")
public class JwtConfig {
    private String secret;     //签名密钥
    private long expiration;   //Token过期时间
    private long refreshExpiration;  //Token刷新过期时间
    private String header;         //请求头名称
    private String tokenPrefix;    //Token前缀
}
