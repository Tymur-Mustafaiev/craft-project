package ai.craft.authservice.exception;

public class InvalidJwtRolesException extends Exception {

    public InvalidJwtRolesException(String message) {
        super(message);
    }
}