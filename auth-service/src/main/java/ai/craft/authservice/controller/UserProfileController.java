package ai.craft.authservice.controller;

import ai.craft.authservice.dto.UserRequest;
import ai.craft.authservice.dto.UserResponse;
import ai.craft.authservice.service.UserProfileService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/api/v1/auth/profile")
public class UserProfileController {

    private final UserProfileService userProfileService;

    public UserProfileController(UserProfileService userProfileService) {
        this.userProfileService = userProfileService;
    }

    @GetMapping
    public ResponseEntity<UserResponse> getProfile(@RequestHeader("Authorization") String token)
            throws Exception {
        token = token.replace("Bearer ", "");
        return ResponseEntity.ok(userProfileService.getProfile(token));
    }

    @PutMapping
    public ResponseEntity<UserResponse> updateProfile(
            @RequestHeader("Authorization") String token,
            @RequestBody UserRequest request
    ) throws Exception {
        token = token.replace("Bearer ", "");
        return ResponseEntity.ok(userProfileService.updateUserProfile(token, request));
    }
}

