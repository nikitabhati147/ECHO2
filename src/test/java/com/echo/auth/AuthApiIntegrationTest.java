package com.echo.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.echo.user.User;
import com.echo.user.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Uses real tokens all the way through the security filter chain. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "h2"})
@Transactional
class AuthApiIntegrationTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    MockMvc mvc;

    @Autowired
    UserRepository users;

    @Autowired
    JwtEncoder encoder;

    private ResultActions register(String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"email": "%s", "displayName": "Asha", "password": "%s"}
                """.formatted(email, password)));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                {"email": "%s", "password": "%s"}
                """.formatted(email, password)));
    }

    private ResultActions me(String token) throws Exception {
        return mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token));
    }

    private static String tokenFrom(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.accessToken");
    }

    @Test
    @DisplayName("Register, log in, then use the token")
    void registerLoginAndUseToken() throws Exception {
        register("asha@example.com", PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andExpect(content().string(not(containsString("assword"))));

        String token = tokenFrom(login("Asha@Example.com", PASSWORD).andExpect(status().isOk()));

        me(token).andExpect(status().isOk()).andExpect(jsonPath("$.email").value("asha@example.com"));
    }

    @Test
    @DisplayName("Passwords are stored as a BCrypt hash, never as plain text")
    void storesHashedPassword() throws Exception {
        register("asha@example.com", PASSWORD).andExpect(status().isCreated());

        User user = users.findByEmail("asha@example.com").orElseThrow();
        assertThat(user.getPasswordHash()).startsWith("$2").doesNotContain(PASSWORD);
    }

    @Test
    @DisplayName("Same email in different case is a 409")
    void rejectsDuplicateEmail() throws Exception {
        register("asha@example.com", PASSWORD).andExpect(status().isCreated());
        register("ASHA@example.com", PASSWORD).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Bad email, short password, or one over BCrypt's 72 bytes is a 400")
    void rejectsInvalidRegistration() throws Exception {
        register("not-an-email", "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
        register("asha@example.com", "\u0939".repeat(30)).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Wrong password and unknown email give the same 401")
    void loginFailuresLookIdentical() throws Exception {
        register("asha@example.com", PASSWORD).andExpect(status().isCreated());

        String wrongPassword = login("asha@example.com", "wrong-password")
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String unknownEmail = login("nobody@example.com", "wrong-password")
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();

        assertThat(wrongPassword).isEqualTo(unknownEmail).contains("Invalid email or password");
    }

    @Test
    @DisplayName("Protected endpoint without a token is a 401 in the standard error format")
    void requiresToken() throws Exception {
        mvc.perform(post("/api/v1/problems").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.title").value("Unauthorized"));
    }

    @Test
    @DisplayName("The feed stays readable without logging in")
    void feedIsPublic() throws Exception {
        mvc.perform(get("/api/v1/problems")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("A tampered token is rejected")
    void rejectsTamperedToken() throws Exception {
        String[] parts = tokenFrom(register("asha@example.com", PASSWORD)).split("\\.");
        String[] other = tokenFrom(register("ravi@example.com", PASSWORD)).split("\\.");

        // Ravi's claims with Asha's signature
        me(parts[0] + "." + other[1] + "." + parts[2]).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Expired tokens and tokens from another issuer are rejected")
    void rejectsExpiredOrForeignToken() throws Exception {
        String demoUser = "00000000-0000-0000-0000-000000000001";
        Instant now = Instant.now();

        me(sign("echo-api", demoUser, now.plusSeconds(600))).andExpect(status().isOk());
        me(sign("echo-api", demoUser, now.minusSeconds(600))).andExpect(status().isUnauthorized());
        me(sign("someone-else", demoUser, now.plusSeconds(600))).andExpect(status().isUnauthorized());
    }

    private String sign(String issuer, String subject, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer).subject(subject)
                .issuedAt(expiresAt.minusSeconds(3600)).expiresAt(expiresAt)
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
