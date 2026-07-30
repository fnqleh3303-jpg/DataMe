package com.b204.datame._util.crypto;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
@Configuration
public class RsaPublicKeyConfig {@Bean
public PublicKey dataEncryptionPublicKey(
        @Value("${crypto.rsa.public-key-location}")
        Resource publicKeyResource
) {
    try {
        String pem = new String(
                publicKeyResource.getInputStream().readAllBytes(),
                StandardCharsets.UTF_8
        );

        String base64Key = pem
                .replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replaceAll("\\s", "");

        byte[] derKey = Base64.getDecoder().decode(base64Key);

        X509EncodedKeySpec keySpec =
                new X509EncodedKeySpec(derKey);

        return KeyFactory
                .getInstance("RSA")
                .generatePublic(keySpec);

    } catch (IOException | GeneralSecurityException exception) {
        throw new IllegalStateException(
                "RSA 공개키를 불러오지 못했습니다.",
                exception
        );
    }
}

}
