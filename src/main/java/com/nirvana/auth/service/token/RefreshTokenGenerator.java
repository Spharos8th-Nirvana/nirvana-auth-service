package com.nirvana.auth.service.token;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/**
 * Refresh Token은 서명 없는 랜덤 값이다. 형식은 {sid}.{32바이트 Base64URL}이고,
 * Redis에는 원문 대신 SHA-256 해시만 저장한다. sid는 Redis 키를 찾는 데만 쓰며,
 * 토큰이 유효한지는 해시가 저장돼 있는지로 판단한다.
 */
@Component
public class RefreshTokenGenerator {

    private static final int SECRET_BYTES = 32;
    private static final Pattern FORMAT = Pattern.compile(
            "([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})\\.[A-Za-z0-9_-]{43}");

    private final SecureRandom random = new SecureRandom();

    public String generate(String sid) {
        byte[] secret = new byte[SECRET_BYTES];
        random.nextBytes(secret);
        return sid + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
    }

    /** 형식이 맞으면 sid를 돌려준다. 형식만 보며 유효성은 Redis에서 확인한다. */
    public Optional<String> sidOf(String token) {
        if (token == null) {
            return Optional.empty();
        }
        var matcher = FORMAT.matcher(token);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        return Optional.of(UUID.fromString(matcher.group(1)).toString());
    }

    public String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
