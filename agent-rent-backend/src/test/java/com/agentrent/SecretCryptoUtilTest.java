package com.agentrent;

import com.agentrent.common.SecretCryptoUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SecretCryptoUtilTest {

    @Test
    void encryptDecryptMaskAndLegacyPlaintext() {
        SecretCryptoUtil util = new SecretCryptoUtil("UnitTestSecretKeyForAesGcm2026!!");
        String plain = "sk-test-1234567890abcdef";

        String encrypted = util.encrypt(plain);
        assertTrue(encrypted.startsWith("ENC:"));
        assertNotEquals(plain, encrypted);
        assertEquals(plain, util.decrypt(encrypted));
        assertEquals(encrypted, util.encrypt(encrypted));

        String masked = util.mask(encrypted);
        assertEquals("sk-t****cdef", masked);
        assertTrue(util.isMasked(masked));

        assertEquals("legacy-plain-key", util.decrypt("legacy-plain-key"));
        assertEquals("", util.encrypt(""));
        assertEquals("", util.mask(""));
    }
}
