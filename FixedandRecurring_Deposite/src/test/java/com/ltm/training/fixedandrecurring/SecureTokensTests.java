package com.ltm.training.fixedandrecurring;

import com.bank.fd.auth.util.SecureTokens;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SecureTokensTests {
    @Test
    void generatesUrlSafeTokensAndDeterministicHashes() {
        String first = SecureTokens.generate();
        String second = SecureTokens.generate();
        assertTrue(first.matches("[A-Za-z0-9_-]{43}"));
        assertNotEquals(first, second);
        assertEquals(SecureTokens.hash(first), SecureTokens.hash(first));
        assertTrue(SecureTokens.hash(first).matches("[a-f0-9]{64}"));
        assertNotEquals(SecureTokens.hash(first), SecureTokens.hash(second));
    }
}
