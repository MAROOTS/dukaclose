package com.dukaclose.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dukaclose.api.common.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** The password rules on their own: no database, every boundary checked. */
class PasswordPolicyTest {

    static final String NAME = "Wanjiku Kamau";
    static final String PHONE = "+254712345678";

    final PasswordPolicy policy = new PasswordPolicy();

    private void accepted(String password) {
        assertThatCode(() -> policy.check(password, NAME, PHONE)).as(password).doesNotThrowAnyException();
    }

    private void refused(String password, String messageFragment) {
        refused(password, NAME, PHONE, messageFragment);
    }

    private void refused(String password, String name, String phone, String messageFragment) {
        assertThatThrownBy(() -> policy.check(password, name, phone))
                .as(String.valueOf(password))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(e.getCode()).isEqualTo("WEAK_PASSWORD");
                    assertThat(e.getMessage()).contains(messageFragment);
                });
    }

    @Test
    void reasonablePasswordsAreAccepted() {
        accepted("maziwa-mala-7");
        accepted("Duka la Mama 2026");
        accepted("8chars!x");
    }

    @Test
    void eightCharactersIsEnoughAndSevenIsNot() {
        accepted("kahawa71");
        refused("kahawa7", "at least 8");
    }

    @Test
    void aMissingPasswordIsRefused() {
        refused(null, "at least 8");
        refused("", "at least 8");
    }

    @Test
    void seventyTwoBytesIsTheLimitBecauseBcryptIgnoresTheRest() {
        accepted("abcdefgh".repeat(9));                                     // 72 bytes
        refused("abcdefgh".repeat(9) + "x", "too long");                    // 73 bytes
    }

    @Test
    void theLimitCountsBytesNotCharacters() {
        String accented = "é".repeat(37) + "ab1";                            // 40 characters, 77 bytes
        assertThat(accented.length()).isLessThan(72);
        refused(accented, "too long");
    }

    @Test
    void commonPasswordsAreRefusedWhateverTheCase() {
        refused("password123", "too easy");
        refused("PassWord123", "too easy");
        refused("DUKA1234", "too easy");
        refused("nairobi1", "too easy");
        refused("12345678", "too easy");
    }

    @Test
    void theSameFewCharactersRepeatedAreRefused() {
        refused("aaaaaaaa", "mix of different characters");
        refused("abababab", "mix of different characters");
        refused("abcabcabc", "mix of different characters");
        accepted("abcdabcd");                                                // four different characters is enough
    }

    @Test
    void theOwnPhoneNumberIsRefusedInAnyForm() {
        refused("0712345678", "phone number");
        refused("+254712345678", "phone number");
        refused("pin-712-345-678", "phone number");
        refused("my 254712345678!", "phone number");
    }

    @Test
    void anotherNumberIsFine() {
        accepted("0799887766");
    }

    @Test
    void aMissingOrShortPhoneIsIgnored() {
        assertThatCode(() -> policy.check("0712345678", NAME, null)).doesNotThrowAnyException();
        assertThatCode(() -> policy.check("12345678x", NAME, "123")).doesNotThrowAnyException();
    }

    @Test
    void theOwnNameIsRefusedIgnoringCaseAndSurroundingSpaces() {
        refused("wanjiku kamau", "own name");
        refused("WANJIKU KAMAU", "  Wanjiku Kamau ", PHONE, "own name");
    }

    @Test
    void theNameAsPartOfALongerPasswordIsFine() {
        accepted("wanjiku kamau 2026");
        assertThatCode(() -> policy.check("Wanjiku Kamau", null, PHONE)).doesNotThrowAnyException();
    }
}
