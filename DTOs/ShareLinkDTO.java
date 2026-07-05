package DTOs;

public record ShareLinkDTO(
        String token,
        String downloadPath,
        String createdAt
) {
}
