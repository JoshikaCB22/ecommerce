package com.ecommerce.auth;

import com.ecommerce.auth.dto.LoginResponse;
import com.ecommerce.auth.dto.RegisterResponse;
import com.ecommerce.auth.service.AuthService;
import com.ecommerce.auth.util.JwtUtil;
import com.ecommerce.common.exception.BusinessException;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.repository.UserRepository;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AuthServiceTest {

    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtUtil jwtUtil;

    @Test
    void register_createsUser_withUserRole() {
        RegisterResponse response = authService.register("alice@example.com", "password123");

        assertThat(response.getEmail()).isEqualTo("alice@example.com");
        assertThat(response.getRole()).isEqualTo("user");
        assertThat(response.getUserId()).isNotNull();

        User saved = userRepository.findByEmail("alice@example.com").orElseThrow();
        assertThat(saved.getRole()).isEqualTo(User.Role.USER);
    }

    @Test
    void register_duplicateEmail_throws409() {
        authService.register("bob@example.com", "password123");

        assertThatThrownBy(() -> authService.register("bob@example.com", "otherpass"))
                .isInstanceOf(BusinessException.class)
                .extracting("status").isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void register_passwordIsHashed_notPlaintext() {
        authService.register("carol@example.com", "mySecret99");
        User saved = userRepository.findByEmail("carol@example.com").orElseThrow();

        assertThat(saved.getPasswordHash()).isNotEqualTo("mySecret99");
        assertThat(passwordEncoder.matches("mySecret99", saved.getPasswordHash())).isTrue();
    }

    @Test
    void register_twoUsersWithSamePassword_haveDifferentHashes() {
        authService.register("dave@example.com", "sharedPass1!");
        authService.register("eve@example.com", "sharedPass1!");

        User dave = userRepository.findByEmail("dave@example.com").orElseThrow();
        User eve = userRepository.findByEmail("eve@example.com").orElseThrow();

        assertThat(dave.getPasswordHash()).isNotEqualTo(eve.getPasswordHash());
    }

    @Test
    void login_validCredentials_returnsJwtWithCorrectClaims() {
        authService.register("frank@example.com", "pass1234!");
        User saved = userRepository.findByEmail("frank@example.com").orElseThrow();

        LoginResponse response = authService.login("frank@example.com", "pass1234!");
        assertThat(response.getToken()).isNotBlank();

        Claims claims = jwtUtil.parseToken(response.getToken());
        assertThat(jwtUtil.extractUserId(claims)).isEqualTo(saved.getId());
        assertThat(jwtUtil.extractRole(claims)).isEqualTo(User.Role.USER);
    }

    @Test
    void login_wrongPassword_throws401() {
        authService.register("grace@example.com", "correctPass1");

        assertThatThrownBy(() -> authService.login("grace@example.com", "wrongPass"))
                .isInstanceOf(BusinessException.class)
                .extracting("status").isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void login_unknownEmail_throws401() {
        assertThatThrownBy(() -> authService.login("nobody@example.com", "pass"))
                .isInstanceOf(BusinessException.class)
                .extracting("status").isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
