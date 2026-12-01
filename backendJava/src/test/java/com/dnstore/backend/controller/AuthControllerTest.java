package com.dnstore.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dnstore.backend.exception.GlobalExceptionHandler;
import com.dnstore.backend.model.User;
import com.dnstore.backend.model.enums.Role;
import com.dnstore.backend.repository.AddressRepository;
import com.dnstore.backend.repository.UserRepository;
import com.dnstore.backend.service.JwtService;
import com.dnstore.backend.service.ResendEmailService;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;

class AuthControllerTest {

    private static final String CHALLENGE_SECRET = "test-challenge-secret-32-chars-minimum!!";

    private AuthenticationManager authenticationManager;
    private UserRepository userRepository;
    private AddressRepository addressRepository;
    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private ResendEmailService emailService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        authenticationManager = mock(AuthenticationManager.class);
        userRepository = mock(UserRepository.class);
        addressRepository = mock(AddressRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtService = mock(JwtService.class);
        emailService = mock(ResendEmailService.class);

        AuthController controller = new AuthController(
                authenticationManager,
                userRepository,
                addressRepository,
                passwordEncoder,
                jwtService,
                emailService,
                CHALLENGE_SECRET);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void verifyEmailAndVerifyMfa_mustNotRollbackAttemptIncrementOnIllegalArgument() throws Exception {
        Method verifyEmail = AuthController.class.getMethod("verifyEmail", AuthController.EmailCodeRequest.class);
        Method verifyMfa = AuthController.class.getMethod("verifyMfa", AuthController.MfaCodeRequest.class);

        Transactional txEmail = verifyEmail.getAnnotation(Transactional.class);
        Transactional txMfa = verifyMfa.getAnnotation(Transactional.class);

        assertThat(txEmail).isNotNull();
        assertThat(txEmail.noRollbackFor()).contains(IllegalArgumentException.class);
        assertThat(txMfa).isNotNull();
        assertThat(txMfa.noRollbackFor()).contains(IllegalArgumentException.class);
    }

    @Test
    void verifyEmail_wrongCodeIncrementsAndPersistsAttempts() throws Exception {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("ana@example.com");
        user.setEmailVerified(false);
        user.setEmailVerificationCodeHash(hmac("123456"));
        user.setEmailVerificationExpiration(LocalDateTime.now().plusMinutes(5));
        user.setEmailVerificationAttempts(2);

        when(userRepository.findByEmail("ana@example.com")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@example.com\",\"code\":\"000000\"}"))
                .andExpect(status().isBadRequest());

        assertThat(user.getEmailVerificationAttempts()).isEqualTo(3);
        verify(userRepository).save(user);
    }

    @Test
    void verifyMfa_afterFiveAttemptsRejectsEvenValidCode() throws Exception {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("ana@example.com");
        user.setRole(Role.USER);
        user.setMfaChallengeTokenHash(hmac("challenge-tok"));
        user.setMfaCodeHash(hmac("654321"));
        user.setMfaCodeExpiration(LocalDateTime.now().plusMinutes(5));
        user.setMfaAttempts(5);

        when(userRepository.findByMfaChallengeTokenHash(hmac("challenge-tok"))).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(post("/api/auth/verify-mfa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeToken\":\"challenge-tok\",\"code\":\"654321\"}"))
                .andExpect(status().isBadRequest());

        assertThat(user.getMfaAttempts()).isEqualTo(6);
    }

    @Test
    void login_unverifiedUserWithValidPassword_returns403Challenge() throws Exception {
        User user = new User();
        user.setEmail("novo@example.com");
        user.setPasswordHash("hashed");
        user.setEmailVerified(false);

        when(userRepository.findByEmail("novo@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"novo@example.com\",\"password\":\"Senha123\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value("EMAIL_VERIFICATION_REQUIRED"));
    }

    private static String hmac(String value) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(CHALLENGE_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
    }
}
