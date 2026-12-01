package com.at.study.aimentalhealthassistant.service.convert;

import com.at.study.aimentalhealthassistant.DTO.command.UserRegisterCommandDTO;
import com.at.study.aimentalhealthassistant.DTO.response.UserLoginResponseDTO;
import com.at.study.aimentalhealthassistant.entity.User;
import com.at.study.aimentalhealthassistant.enumClass.UserStatus;

import java.time.LocalDateTime;

public class UserConvert {
    /**
     * 将User实体转换为UserDetailResponseDTO
     * @param user
     * @return
     */
    public static UserLoginResponseDTO.UserDetailResponseDTO entityToDetailResponse(User user){
        return UserLoginResponseDTO.UserDetailResponseDTO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .nickname(user.getNickname())
                .avatar(user.getAvatar())
                .phone(user.getPhone())
                .gender(user.getGender())
                .genderDisplayName(getGenderDisplayName(user.getGender()))
                .birthday(user.getBirthday())
                .userType(user.getUserType())
                .userTypeDisplayName(user.getUserTypeDisplayName())
                .status(user.getStatus())
                .statusDisplayName(user.getStatusDisplayName())
                .displayName(user.getDisplayName())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }

    /**
     * 将UserDetailResponseDTO和token转换为UserLoginResponseDTO
     * @param userinfo
     * @param token
     * @return
     */
    public static UserLoginResponseDTO entityToLoginResponse(UserLoginResponseDTO.UserDetailResponseDTO userinfo, String token){
        return UserLoginResponseDTO.builder()
                .token(token)
                .roleType(userinfo.getUserType().toString())
                .userInfo(userinfo)
                .build();
    }

    public static  User registerCommandToEntity(UserRegisterCommandDTO commandDTO, String encodedPassword){
        return User.builder()
                .username(commandDTO.getUsername())
                .email(commandDTO.getEmail())
                .password(encodedPassword)
                .nickname(commandDTO.getNickname())
                .phone(commandDTO.getPhone())
                .gender(commandDTO.getGender())
                .birthday(commandDTO.getBirthday())
                .userType(commandDTO.getUserType())
                .status(UserStatus.NORMAL.getCode())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }
    /**
     * 获取性别显示名称
     * @param gender 性别代码
     * @return 性别显示名称
     */
    private static String getGenderDisplayName(Integer gender) {
        if (gender == null) {
            return "未知";
        }
        switch (gender) {
            case 1:
                return "男";
            case 2:
                return "女";
            default:
                return "未知";
        }
    }
}
