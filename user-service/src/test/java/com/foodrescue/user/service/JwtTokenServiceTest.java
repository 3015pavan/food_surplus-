package com.foodrescue.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.foodrescue.user.model.Role;
import com.foodrescue.user.model.User;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class JwtTokenServiceTest {

    private static final String SECRET = "food-rescue-test-secret-with-at-least-32-bytes";

    @Test
    void createdTokenHasExpectedSubjectAndClaims() {
        User user = new User(
                "Asha",
                "asha@example.test",
                "encoded-password",
                Role.CUSTOMER,
                "Pune",
                null,
                null);
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(user, "id", id);
        JwtTokenService tokenService = new JwtTokenService(SECRET, 60_000);

        String token = tokenService.createToken(user);
        var claims = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .build()
                .parseSignedClaims(token)
                .getPayload();

        assertEquals(id.toString(), claims.getSubject());
        assertEquals("asha@example.test", claims.get("email", String.class));
        assertEquals("CUSTOMER", claims.get("role", String.class));
        assertEquals("Asha", claims.get("name", String.class));
        assertEquals(60, tokenService.getExpirationSeconds());
    }
}
