package Requests;

public record UpdateProfileRequest(
        String fullName,
        String email,
        String currentPassword,
        String newPassword
) {
}
