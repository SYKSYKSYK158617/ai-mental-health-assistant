package com.at.study.aimentalhealthassistant.controller;

import com.at.study.aimentalhealthassistant.DTO.command.UserLoginCommandDTO;
import com.at.study.aimentalhealthassistant.DTO.command.UserRegisterCommandDTO;
import com.at.study.aimentalhealthassistant.DTO.response.UserLoginResponseDTO;
import com.at.study.aimentalhealthassistant.common.Result;
import com.at.study.aimentalhealthassistant.service.UserService;
import com.at.study.aimentalhealthassistant.util.JwtTokenUtil;
import com.auth0.jwt.interfaces.DecodedJWT;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user")
@Slf4j
public class UserController {
    @Resource
    private UserService userService;

    /**
     * 用户登录接口
     * @param commandDTO
     * @return
     */
    @PostMapping("/login")
    public Result<UserLoginResponseDTO> login(@Valid @RequestBody UserLoginCommandDTO commandDTO) {
        log.info("UserController.login: {}", commandDTO);
        UserLoginResponseDTO responseDTO = userService.login(commandDTO);
        return Result.success(responseDTO);
    }

    /**
     * 用户注册接口
     * @param commandDTO
     * @return
     */
    @PostMapping("/add")
    public Result<UserLoginResponseDTO.UserDetailResponseDTO> register(@Valid @RequestBody UserRegisterCommandDTO commandDTO) {
        log.info("UserController.register: {}", commandDTO);
        //调用service层注册方法
        UserLoginResponseDTO.UserDetailResponseDTO responseDTO = userService.register(commandDTO);
        return Result.success(responseDTO);
    }

    /**
     * 获取当前登录用户信息接口
     * @return
     */
    @GetMapping("/current")
    public Result<UserLoginResponseDTO.UserDetailResponseDTO> getCurrentUser() {
        //如何从用户中解析出当前用户的id
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT decodedJWT = JwtTokenUtil.verifyToken(token);
        Long userId = decodedJWT.getClaim("userId").asLong();
        //调用service层获取用户信息方法
        UserLoginResponseDTO.UserDetailResponseDTO responseDTO = userService.getUserById(userId);

        return Result.success(responseDTO);

    }

    @PostMapping("/logout")
    public Result<String> logout(){
        //前端只需要删除token即可，后端不需要做任何操作
        return Result.success("退出成功");
    }
}
