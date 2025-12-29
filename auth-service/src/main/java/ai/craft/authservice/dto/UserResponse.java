package ai.craft.authservice.dto;

import ai.craft.authservice.enums.AuthProvider;

public class UserResponse {
    private Long id;
    private String email;
    private String phoneNumber;
    private String name;
    private AuthProvider authProvider;
    private boolean twoFactorEnabled;

    public UserResponse(Long id, String email, String phoneNumber, String name,
                        AuthProvider authProvider, boolean twoFactorEnabled) {
        this.id = id;
        this.email = email;
        this.phoneNumber = phoneNumber;
        this.name = name;
        this.authProvider = authProvider;
        this.twoFactorEnabled = twoFactorEnabled;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getName() {
        return name;
    }

    public AuthProvider getAuthProvider() {
        return authProvider;
    }

    public boolean isTwoFactorEnabled() {
        return twoFactorEnabled;
    }
}
