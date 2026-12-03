package com.example.foodappproject;

import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Unit test cho các lớp validation và bảo mật mật khẩu của phân hệ Thành viên 1.
 */
public class AuthSecurityUnitTest {

    @Test
    public void emailValidation_handlesValidInvalidAndAdminAlias() {
        assertNull(AuthValidator.validateEmail("user@example.com", false));
        assertNull(AuthValidator.validateEmail("  USER@Example.VN ", false));
        assertNotNull(AuthValidator.validateEmail("", false));
        assertNotNull(AuthValidator.validateEmail("khong-phai-email", false));
        assertNotNull(AuthValidator.validateEmail("admin", false));
        assertNull(AuthValidator.validateEmail("admin", true));
    }

    @Test
    public void fullNameAndPhoneValidation_enforceRules() {
        assertNotNull(AuthValidator.validateFullName(""));
        assertNotNull(AuthValidator.validateFullName("A"));
        assertNull(AuthValidator.validateFullName("Nguyễn Văn An"));

        assertNull(AuthValidator.validatePhone(""));
        assertNull(AuthValidator.validatePhone("0352847621"));
        assertNull(AuthValidator.validatePhone("+84 352 847 621"));
        assertNotNull(AuthValidator.validatePhone("12345"));
        assertNotNull(AuthValidator.validatePhone("090abc1234"));
    }

    @Test
    public void passwordValidation_enforcesLengthAndConfirmation() {
        assertNotNull(AuthValidator.validateNewPassword(""));
        assertNotNull(AuthValidator.validateNewPassword("12345"));
        assertNotNull(AuthValidator.validateNewPassword(" 123456"));
        assertNull(AuthValidator.validateNewPassword("123456"));
        assertNull(AuthValidator.validateNewPassword("FreshCut@2026"));

        assertNotNull(AuthValidator.validateConfirmPassword("123456", ""));
        assertNotNull(AuthValidator.validateConfirmPassword("123456", "654321"));
        assertNull(AuthValidator.validateConfirmPassword("123456", "123456"));
    }

    @Test
    public void passwordSecurity_hashesWithUniqueSaltAndVerifiesCorrectly() {
        String hash1 = PasswordSecurity.hashPassword("Secret123");
        String hash2 = PasswordSecurity.hashPassword("Secret123");

        assertNotEquals(hash1, hash2);
        assertFalse(hash1.contains("Secret123"));
        assertTrue(hash1.startsWith("sha256v1$"));

        assertTrue(PasswordSecurity.verifyPassword("Secret123", hash1));
        assertTrue(PasswordSecurity.verifyPassword("Secret123", hash2));
        assertFalse(PasswordSecurity.verifyPassword("WrongPass", hash1));
        assertFalse(PasswordSecurity.verifyPassword("Secret123", "plaintext"));
        assertFalse(PasswordSecurity.verifyPassword("", hash1));
    }
}
