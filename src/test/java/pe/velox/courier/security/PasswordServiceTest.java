package pe.velox.courier.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PasswordServiceTest {
    private static final String NODE_CURRENT = "pbkdf2$210000$00112233445566778899aabbccddeeff$"
            + "5c9bd3e168d1ba1e5e01ecddce2356300de1c4f60ddb02ad2f06f7bbdecb5f9d"
            + "2f15faee65a3a6f93348828520a7d625c6d35783c05a0de3b732c798f203f0a1";
    private static final String NODE_LEGACY = "00112233445566778899aabbccddeeff:"
            + "10d972583df2b0ecade080d22635df7909f44403e1aeb90e5b9fba4cc4488582c"
            + "663d3ffa7555e880084aa49568039d6c904f559ba1b4bb4359ce4ed37ffecf3";
    private final PasswordService passwords = new PasswordService();

    @Test
    void enforcesTheEightToFifteenCharacterPolicy() {
        assertTrue(passwords.isStrong("Aa1!aaaa"));
        assertTrue(passwords.isStrong("Aa1!abcdefghijk"));
        assertFalse(passwords.isStrong("Aa1!aaa"));
        assertFalse(passwords.isStrong("Aa1!abcdefghijkl"));
        assertFalse(passwords.isStrong("solo-minusculas1!"));
        assertFalse(passwords.isStrong("SIN-MINUSCULAS1!"));
        assertFalse(passwords.isStrong("SinNumero!"));
        assertFalse(passwords.isStrong("SinSimbolo1"));
    }

    @Test
    void verifiesHashesCreatedByTheNodeApplication() {
        assertTrue(passwords.verify("Clave1!x", NODE_CURRENT));
        assertTrue(passwords.verify("Clave1!x", NODE_LEGACY));
        assertFalse(passwords.verify("Clave1!y", NODE_CURRENT));
    }

    @Test
    void createsAndVerifiesNewHashes() {
        String hash = passwords.hash("Segura1!");
        assertTrue(hash.startsWith("pbkdf2$210000$"));
        assertTrue(passwords.verify("Segura1!", hash));
        assertFalse(passwords.verify("Otra1!x", hash));
    }
}
