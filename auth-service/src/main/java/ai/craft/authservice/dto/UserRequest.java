package ai.craft.authservice.dto;

/**
 * DTO для обновления пользовательского профиля.
 * Используется при изменении имени, телефона, почты и статуса двухфакторной аутентификации.
 */
public class UserRequest {
    private String name;
    private String phoneNumber;
    private String email;
    private Boolean twoFactorEnabled;

    public UserRequest() {
    }

    public UserRequest(String name, String phoneNumber, String email, Boolean twoFactorEnabled) {
        this.name = name;
        this.phoneNumber = phoneNumber;
        this.email = email;
        this.twoFactorEnabled = twoFactorEnabled;
    }

    public String getName() {
        return name;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getEmail() {
        return email;
    }

    public Boolean getTwoFactorEnabled() {
        return twoFactorEnabled;
    }
}
