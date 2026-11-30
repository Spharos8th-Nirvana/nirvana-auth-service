package com.nirvana.auth.support;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;

import org.springframework.test.context.DynamicPropertyRegistry;

/**
 * 테스트 실행마다 만드는 RSA 키 쌍. 레포에 키 파일을 두지 않는다.
 */
public final class TestJwtKeys {

    public static final String KEY_ID = "auth-test";
    private static final KeyPair KEY_PAIR = generate(2048);

    private TestJwtKeys() {
    }

    public static String privateKeyPem() {
        return toPem(KEY_PAIR);
    }

    public static RSAPublicKey publicKey() {
        return (RSAPublicKey) KEY_PAIR.getPublic();
    }

    public static String toPem(KeyPair keyPair) {
        String body = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(keyPair.getPrivate().getEncoded());
        return "-----BEGIN PRIVATE KEY-----\n" + body + "\n-----END PRIVATE KEY-----\n";
    }

    public static KeyPair generate(int bits) {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(bits);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /** @SpringBootTest의 @DynamicPropertySource에서 호출한다. */
    public static void register(DynamicPropertyRegistry registry) {
        registry.add("auth.jwt.key-id", () -> KEY_ID);
        registry.add("auth.jwt.private-key", TestJwtKeys::privateKeyPem);
    }
}
