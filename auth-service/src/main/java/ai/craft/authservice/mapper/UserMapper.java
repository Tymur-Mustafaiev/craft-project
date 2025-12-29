package ai.craft.authservice.mapper;

import ai.craft.authservice.dto.UserResponse;
import ai.craft.authservice.entity.User;

public class UserMapper {

    public static UserResponse toUserResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getPhoneNumber(),
                user.getName(),
                user.getAuthProvider(),
                user.isTwoFactorEnabled()
        );
    }
}
