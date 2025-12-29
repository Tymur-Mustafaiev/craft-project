package ai.craft.authservice.service;

import ai.craft.authservice.dto.UpdateTwoFactorRequest;
import ai.craft.authservice.dto.UserRequest;
import ai.craft.authservice.dto.UserResponse;
import ai.craft.authservice.entity.User;
import ai.craft.authservice.exception.UserNotFoundException;
import ai.craft.authservice.mapper.UserMapper;
import ai.craft.authservice.repository.UserRepository;
import ai.craft.authservice.security.JwtTokenProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;

@Service
public class UserProfileService {

    private final UserRepository userRepository;
    private final JwtTokenProvider jwtTokenProvider;

    public UserProfileService(
            UserRepository userRepository,
            JwtTokenProvider jwtTokenProvider
    ) {
        this.userRepository = userRepository;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    /**
     * Получение профиля по токену
     */
    @Transactional(readOnly = true)
    public UserResponse getProfile(String token)
            throws IOException, NoSuchAlgorithmException, InvalidKeySpecException {

        Long userId = jwtTokenProvider.getUserIdFromJWT(token);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found with id: " + userId));

        return UserMapper.toUserResponse(user);
    }

    /**
     * Обновление статуса двухфакторной аутентификации
     */
    @Transactional
    public UserResponse updateTwoFactorStatus(String token, UpdateTwoFactorRequest request)
            throws IOException, NoSuchAlgorithmException, InvalidKeySpecException {

        Long userId = jwtTokenProvider.getUserIdFromJWT(token);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found with id: " + userId));

        user.setTwoFactorEnabled(request.isEnabled());
        userRepository.save(user);

        return UserMapper.toUserResponse(user);
    }

    /**
     * Обновление данных пользователя (по ID из токена)
     */
    @Transactional
    public UserResponse updateUserProfile(String token, UserRequest request)
            throws IOException, NoSuchAlgorithmException, InvalidKeySpecException {

        Long userId = jwtTokenProvider.getUserIdFromJWT(token);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with id: " + userId));

        if (request.getName() != null) {
            user.setName(request.getName());
        }

        if (request.getPhoneNumber() != null) {
            user.setPhoneNumber(request.getPhoneNumber());
        }

        if (request.getEmail() != null) {
            user.setEmail(request.getEmail());
        }

        if (request.getTwoFactorEnabled() != null) {
            user.setTwoFactorEnabled(request.getTwoFactorEnabled());
        }

        userRepository.save(user);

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
