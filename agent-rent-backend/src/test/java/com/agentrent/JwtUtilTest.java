package com.agentrent;

import com.agentrent.common.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;

class JwtUtilTest {

    @Test
    void generateAndParseTokenAndVerifyPasswordHash() {
        JwtUtil jwtUtil = new JwtUtil("AgentRentMvpSecretKeyForJwtAuthentication2026LongEnough", 24);
        String token = jwtUtil.generateToken(42L, "seller_lin", "USER");
        JwtUtil.AuthUser parsed = jwtUtil.parseToken(token);

        assertEquals(42L, parsed.userId());
        assertEquals("seller_lin", parsed.username());
        assertEquals("USER", parsed.role());

        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        String encoded = encoder.encode("123456");
        assertTrue(encoder.matches("123456", encoded));
    }
}
