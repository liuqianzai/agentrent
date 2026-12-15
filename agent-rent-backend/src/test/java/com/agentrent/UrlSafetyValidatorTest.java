package com.agentrent;

import com.agentrent.common.BusinessException;
import com.agentrent.common.UrlSafetyValidator;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;

import static org.junit.jupiter.api.Assertions.*;

class UrlSafetyValidatorTest {

    @Test
    void blocksPrivateAndLoopbackTargetsAllowsMockAndPublicIp() throws Exception {
        UrlSafetyValidator validator = new UrlSafetyValidator();

        assertDoesNotThrow(() -> validator.validateExternalUrl(""));
        assertDoesNotThrow(() -> validator.validateExternalUrl("mock://external-demo"));

        assertThrows(BusinessException.class, () -> validator.validateExternalUrl("ftp://example.com/agent"));
        assertThrows(BusinessException.class, () -> validator.validateExternalUrl("http://localhost:8080/test"));
        assertThrows(BusinessException.class, () -> validator.validateExternalUrl("http://127.0.0.1:8080/test"));
        assertThrows(BusinessException.class, () -> validator.validateExternalUrl("http://192.168.1.10/api"));
        assertThrows(BusinessException.class, () -> validator.validateExternalUrl("http://169.254.169.254/latest/meta-data"));

        assertTrue(validator.isBlockedAddress(InetAddress.getByName("10.0.0.1")));
        assertTrue(validator.isBlockedAddress(InetAddress.getByName("100.64.0.1")));
        assertTrue(validator.isBlockedAddress(InetAddress.getByName("172.16.0.5")));
        assertFalse(validator.isBlockedAddress(InetAddress.getByName("8.8.8.8")));
    }
}
