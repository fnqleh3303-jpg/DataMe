package com.b204.datame._util.crypto;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.spec.MGF1ParameterSpec;
import java.util.Base64;

@Component
@RequiredArgsConstructor
public class UserDataKeyGenerator {
    private static final int AES_KEY_SIZE = 256;

    private static final String RSA_TRANSFORMATION =
            "RSA/ECB/OAEPWithSHA-256AndMGF1Padding";

    private static final OAEPParameterSpec OAEP_SHA256 =
            new OAEPParameterSpec(
                    "SHA-256",
                    "MGF1",
                    MGF1ParameterSpec.SHA256,
                    PSource.PSpecified.DEFAULT
            );

    private final PublicKey dataEncryptionPublicKey;

    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * 원본 AES 키를 사용할 필요가 없고,
     * 암호화된 AES 키만 저장할 때 사용합니다.
     */
    public byte[] generateWrappedAesKey() {
        try {
            SecretKey aesKey = generateAesKey();

            Cipher rsaCipher =
                    Cipher.getInstance(RSA_TRANSFORMATION);

            rsaCipher.init(
                    Cipher.WRAP_MODE,
                    dataEncryptionPublicKey,
                    OAEP_SHA256,
                    secureRandom
            );

            return rsaCipher.wrap(aesKey);

        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException(
                    "사용자 AES 키 생성 또는 RSA 래핑에 실패했습니다.",
                    exception
            );
        }
    }

    /**
     * Base64 문자열 변수가 필요한 경우 사용합니다.
     */
    public String generateWrappedAesKeyBase64() {
        byte[] wrappedKey = generateWrappedAesKey();

        return Base64.getEncoder()
                .encodeToString(wrappedKey);
    }

    private SecretKey generateAesKey()
            throws GeneralSecurityException {

        KeyGenerator keyGenerator =
                KeyGenerator.getInstance("AES");

        keyGenerator.init(
                AES_KEY_SIZE,
                secureRandom
        );

        return keyGenerator.generateKey();
    }
}
