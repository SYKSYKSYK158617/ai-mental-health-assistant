package com.at.study.aimentalhealthassistant.config;

import cn.hutool.core.text.AntPathMatcher;
import com.at.study.aimentalhealthassistant.util.JwtAuthticationFilter;
import jakarta.servlet.DispatcherType;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {
    private static final AntPathMatcher pathMatcher = new AntPathMatcher();
    private static final String[] PUBLIC_PATHS = {
            "/",
            "/api/test", //测试接口
            "/api/user/login", //登录接口
            "/api/user/add", //注册接口
            "/api/user/logout", //退出登录接口
            "/uploads/**", //上传文件的静态访问（GET 回访）
    };

    /**
     * 判断请求路径是否为公共路径
     * @param requestURI 请求路径
     * @return 如果是公共路径返回true，否则返回false
     */
    public static boolean isPublicPATH(String requestURI){
        for (String path : PUBLIC_PATHS) {
            if (pathMatcher.match(path, requestURI)){
                return true;
            }
        }
        return false;
    }
    //添加JWT认证过滤器
    @Bean
    public JwtAuthticationFilter jwtAuthticationFilter(){
        return new JwtAuthticationFilter();
    }

    /**
     * 关闭 JwtAuthticationFilter 的 Servlet 自动注册：
     * 它已通过 addFilterBefore 手动加入安全过滤链，若再被 Spring Boot 自动注册成 Servlet 过滤器，
     * 会重复执行（每次请求多查一次库），并可能因 SecurityContextHolderFilter 覆盖上下文导致状态异常。
     */
//    @Bean
//    public FilterRegistrationBean<JwtAuthticationFilter> jwtFilterRegistration(JwtAuthticationFilter jwtAuthticationFilter) {
//        FilterRegistrationBean<JwtAuthticationFilter> registration = new FilterRegistrationBean<>(jwtAuthticationFilter);
//        registration.setEnabled(false);
//        return registration;
//    }

    /**
     * 配置Spring Security的过滤链
     * @param http HttpSecurity对象，用于配置Spring Security的过滤链
     * @return SecurityFilterChain对象，用于在Spring Boot应用中使用
     * @throws Exception
     */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                //关闭csrf保护（API服务通常不需要csrf保护）
                .csrf(AbstractHttpConfigurer::disable)
                //配置会话管理为无状态（API服务通常使用JWT或其他方式进行认证，而不是依赖会话）
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                //配置请求授权规则
                .authorizeHttpRequests(auth -> auth
                        //放行异步/错误派发：SSE 流式接口在异步派发时安全过滤链会再跑一次，
                        //AuthorizationFilter 此时已无认证上下文，会误判为 Access Denied
                        .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                        //允许所有用户访问登录接口
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        //其他请求需要认证
                        .anyRequest().authenticated()
                )
                //添加JWT认证过滤器
                .addFilterBefore(jwtAuthticationFilter(), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

}
