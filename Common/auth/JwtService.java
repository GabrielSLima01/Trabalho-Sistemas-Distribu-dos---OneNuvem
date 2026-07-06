package Common.auth;

import Common.config.AppConfig;
import Common.http.JsonUtil;
import DTOs.UserDTO;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public class JwtService {

    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

    public JwtService() {
    }

    public String generateToken(UserDTO user) {
        Instant now = Instant.now();
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", "HS256");
        header.put("typ", "JWT");

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("iss", AppConfig.jwtIssuer());
        payload.put("sub", user.id());
        payload.put("email", user.email());
        payload.put("name", user.fullName());
        payload.put("iat", now.getEpochSecond());
        payload.put("exp", now.plus(Duration.ofHours(12)).getEpochSecond());

        String headerPart = encodeJson(header);
        String payloadPart = encodeJson(payload);
        String signingInput = headerPart + "." + payloadPart;
        return signingInput + "." + sign(signingInput);
    }

    public String verify(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                throw new IllegalArgumentException("Token invalido");
            }

            String signingInput = parts[0] + "." + parts[1];
            if (!constantTimeEquals(sign(signingInput), parts[2])) {
                throw new IllegalArgumentException("Token invalido");
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> payload = JsonUtil.fromJson(
                    new String(URL_DECODER.decode(parts[1]), StandardCharsets.UTF_8),
                    Map.class
            );
            if (!AppConfig.jwtIssuer().equals(payload.get("iss"))) {
                throw new IllegalArgumentException("Token invalido");
            }
            Object expiresAt = payload.get("exp");
            if (!(expiresAt instanceof Number number) || Instant.now().getEpochSecond() > number.longValue()) {
                throw new IllegalArgumentException("Token expirado");
            }
            Object subject = payload.get("sub");
            if (!(subject instanceof String userId) || userId.isBlank()) {
                throw new IllegalArgumentException("Token invalido");
            }
            return userId;
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Token invalido", exception);
        }
    }

    private static String encodeJson(Object value) {
        return URL_ENCODER.encodeToString(JsonUtil.toJsonBytes(value));
    }

    private static String sign(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(AppConfig.jwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return URL_ENCODER.encodeToString(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("Falha ao assinar token", exception);
        }
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        byte[] expectedBytes = expected.getBytes(StandardCharsets.UTF_8);
        byte[] actualBytes = actual.getBytes(StandardCharsets.UTF_8);
        if (expectedBytes.length != actualBytes.length) {
            return false;
        }
        int result = 0;
        for (int i = 0; i < expectedBytes.length; i++) {
            result |= expectedBytes[i] ^ actualBytes[i];
        }
        return result == 0;
    }
}
