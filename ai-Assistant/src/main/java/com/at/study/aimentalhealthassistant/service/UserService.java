package com.at.study.aimentalhealthassistant.service;

import com.at.study.aimentalhealthassistant.DTO.command.UserLoginCommandDTO;
import com.at.study.aimentalhealthassistant.DTO.command.UserRegisterCommandDTO;
import com.at.study.aimentalhealthassistant.DTO.response.UserLoginResponseDTO;
import com.at.study.aimentalhealthassistant.entity.User;
import com.at.study.aimentalhealthassistant.enumClass.UserType;
import com.at.study.aimentalhealthassistant.exception.BusinessException;
import com.at.study.aimentalhealthassistant.mapper.UserMapper;
import com.at.study.aimentalhealthassistant.service.convert.UserConvert;
import com.at.study.aimentalhealthassistant.util.JwtTokenUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.annotation.Resource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {
    @Resource
    private UserMapper userMapper;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    /**
     * 用户登录方法
     * @param commandDTO
     * @return
     */
    public UserLoginResponseDTO login(UserLoginCommandDTO commandDTO) {
        //构建查询条件   查询数据库
        LambdaQueryWrapper<User> QueryWrapper = new LambdaQueryWrapper<>();
        QueryWrapper.eq(User::getUsername, commandDTO.getUsername())
                .or().eq(User::getEmail, commandDTO.getUsername());

        //调用MyBatis-Plus的API查询方法
        User user = userMapper.selectOne(QueryWrapper);

        //1、判断用户是否存在
        if(user == null){
            throw new BusinessException("用户不存在");
        }
        //2、验证密码
        String inputPassword = commandDTO.getPassword().trim();
        if(!passwordEncoder.matches(inputPassword, user.getPassword())){
            throw new BusinessException("密码错误");
        }
        //3、验证用户状态
        if(!user.isActive()){
            throw new BusinessException("用户状态异常，请联系管理员");
        }

        //生成JWT token
        String token = JwtTokenUtil.generateToken(user.getId(), user.getUsername(), user.getUserType());

        //构建响应DTO
        UserLoginResponseDTO.UserDetailResponseDTO userInfo = UserConvert.entityToDetailResponse(user);

        return UserConvert.entityToLoginResponse(userInfo, token);
    }

    /**
     * 用户注册方法
     * @param commandDTO
     * @return
     */
    public UserLoginResponseDTO.UserDetailResponseDTO register(UserRegisterCommandDTO commandDTO){
        //判断密码是否一致
        if(!commandDTO.getPassword().equals(commandDTO.getConfirmPassword())){
            throw new BusinessException("两次输入密码不一致");
        }
        //判断用户名是否存在
        LambdaQueryWrapper<User> userNameQueryWrapper = new LambdaQueryWrapper<>();
        userNameQueryWrapper.eq(User::getUsername, commandDTO.getUsername());
        Long count = userMapper.selectCount(userNameQueryWrapper);
        if(count > 0){
            throw new BusinessException("用户名已存在");
        }
        //判断邮箱是否存在
        LambdaQueryWrapper<User> EmailQueryWrapper = new LambdaQueryWrapper<>();
        EmailQueryWrapper.eq(User::getEmail, commandDTO.getEmail());
        Long countEmail = userMapper.selectCount(EmailQueryWrapper);
        if(countEmail > 0){
            throw new BusinessException("邮箱已存在");
        }
        //判断用户类型
        if(!UserType.isValidCode(commandDTO.getUserType())){
            throw new BusinessException("用户类型不合法");
        }

        //创建用户
        String password = commandDTO.getPassword().trim();
        String encodedPassword = passwordEncoder.encode(password);
        User user = UserConvert.registerCommandToEntity(commandDTO, encodedPassword);
        //插入数据库
        userMapper.insert(user);

        return UserConvert.entityToDetailResponse(user);
    }

    /**
     * 根据用户ID获取用户信息方法
     * @param userId
     * @return
     */
    public UserLoginResponseDTO.UserDetailResponseDTO getUserById(Long userId){
        User user = userMapper.selectById(userId);
        if(user != null){
            return UserConvert.entityToDetailResponse(user);
        }else{
            throw new BusinessException("用户不存在");
        }
    }
}
