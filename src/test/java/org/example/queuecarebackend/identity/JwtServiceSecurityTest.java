package org.example.queuecarebackend.identity;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertiesPropertySource;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceSecurityTest {
    private static final String CLAIMS_TEST_SECRET =
            "queuecare-claims-test-secret-0123456789-ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String CLAIMS_TEST_ISSUER = "queuecare-test-issuer";
    private static final String CLAIMS_TEST_AUDIENCE = "queuecare-test-audience";
    private final JwtService jwtService = new JwtService(
            "queuecare-test-secret-that-is-at-least-32-characters",
            15,
            "queuecare",
            "queuecare-api"
    );

    @Test
    void tokenHasValidSignatureIssuerAudienceAndAccountSubject() {
        Account account = account();
        String token = jwtService.generateAccessToken(account);

        assertThat(jwtService.parseAccountId(token)).isEqualTo(account.getId());
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = jwtService.generateAccessToken(account());
        String tampered = token.substring(0, token.length() - 1)
                + (token.endsWith("a") ? "b" : "a");

        assertThatThrownBy(() -> jwtService.parseAccountId(tampered))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService expiredService = new JwtService(
                "queuecare-test-secret-that-is-at-least-32-characters",
                0,
                "queuecare",
                "queuecare-api"
        );
        String token = expiredService.generateAccessToken(account());

        assertThatThrownBy(() -> expiredService.parseAccountId(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void tokenWithoutExpirationClaimIsRejected() {
        JwtService service = new JwtService(CLAIMS_TEST_SECRET, 15, "", "");
        String token = Jwts.builder()
                .subject(UUID.randomUUID().toString())
                .issuedAt(new Date())
                .signWith(Keys.hmacShaKeyFor(CLAIMS_TEST_SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThatThrownBy(() -> service.parseClaims(token))
                .isInstanceOf(MalformedJwtException.class);
    }

    @Test
    void applicationContextFailsWhenJwtSecretPropertyIsMissing() {
        assertContextFailsToCreateJwtService(null, false);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "QUEUECARE_JWT_SECRET", matches = ".{32,}")
    void applicationContextBindsJwtSecretFromEnvironment() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.register(JwtService.class);
            context.refresh();

            JwtService service = context.getBean(JwtService.class);
            Account account = account();
            assertThat(service.parseAccountId(service.generateAccessToken(account)))
                    .isEqualTo(account.getId());
        }
    }

    @Test
    void applicationContextFailsWhenJwtSecretIsEmpty() {
        assertContextFailsToCreateJwtService("", true);
    }

    @Test
    void applicationContextFailsWhenJwtSecretIsTooShort() {
        assertContextFailsToCreateJwtService("short-test-key", true);
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        JwtService signer = new JwtService(
                CLAIMS_TEST_SECRET, 15, CLAIMS_TEST_ISSUER, CLAIMS_TEST_AUDIENCE
        );
        JwtService verifier = new JwtService(
                "different-test-secret-0123456789-ABCDEFGHIJKLMNOPQRSTUVWXYZ",
                15,
                CLAIMS_TEST_ISSUER,
                CLAIMS_TEST_AUDIENCE
        );
        String token = signer.generateAccessToken(account());

        assertThatThrownBy(() -> verifier.parseClaims(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void tokenWithUnexpectedIssuerIsRejected() {
        JwtService signer = new JwtService(
                CLAIMS_TEST_SECRET, 15, CLAIMS_TEST_ISSUER, CLAIMS_TEST_AUDIENCE
        );
        JwtService verifier = new JwtService(
                CLAIMS_TEST_SECRET, 15, "another-test-issuer", CLAIMS_TEST_AUDIENCE
        );
        String token = signer.generateAccessToken(account());

        assertThatThrownBy(() -> verifier.parseClaims(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void tokenWithUnexpectedAudienceIsRejected() {
        JwtService signer = new JwtService(
                CLAIMS_TEST_SECRET, 15, CLAIMS_TEST_ISSUER, CLAIMS_TEST_AUDIENCE
        );
        JwtService verifier = new JwtService(
                CLAIMS_TEST_SECRET, 15, CLAIMS_TEST_ISSUER, "another-test-audience"
        );
        String token = signer.generateAccessToken(account());

        assertThatThrownBy(() -> verifier.parseClaims(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void productionConfigurationRequiresIssuer() throws IOException {
        assertProductionContextFails(false, true);
    }

    @Test
    void productionConfigurationRequiresAudience() throws IOException {
        assertProductionContextFails(true, false);
    }

    @Test
    void productionConfigurationStartsWithIssuerAndAudience() throws IOException {
        try (AnnotationConfigApplicationContext context = productionContext(true, true)) {
            context.refresh();
            assertThat(context.getBean(JwtService.class)).isNotNull();
        }
    }

    private void assertProductionContextFails(boolean includeIssuer, boolean includeAudience) throws IOException {
        try (AnnotationConfigApplicationContext context = productionContext(includeIssuer, includeAudience)) {
            assertThatThrownBy(context::refresh)
                    .isInstanceOf(RuntimeException.class);
        }
    }

    private AnnotationConfigApplicationContext productionContext(boolean includeIssuer, boolean includeAudience)
            throws IOException {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources().remove("systemEnvironment");
        context.getEnvironment().getPropertySources().remove("systemProperties");
        Properties productionProperties = new Properties();
        try (var input = getClass().getClassLoader().getResourceAsStream("application-prod.properties")) {
            if (input == null) {
                throw new IllegalStateException("Production JWT properties are missing from test classpath");
            }
            productionProperties.load(input);
        }
        context.getEnvironment().getPropertySources().addFirst(
                new PropertiesPropertySource("production-properties", productionProperties)
        );
        Map<String, Object> environment = new HashMap<>();
        environment.put("queuecare.jwt.secret", CLAIMS_TEST_SECRET);
        environment.put("QUEUECARE_JWT_ISSUER", CLAIMS_TEST_ISSUER);
        environment.put("QUEUECARE_JWT_AUDIENCE", CLAIMS_TEST_AUDIENCE);
        if (!includeIssuer) {
            environment.remove("QUEUECARE_JWT_ISSUER");
        }
        if (!includeAudience) {
            environment.remove("QUEUECARE_JWT_AUDIENCE");
        }
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test-environment", environment));
        PropertySourcesPlaceholderConfigurer placeholders = new PropertySourcesPlaceholderConfigurer();
        placeholders.setEnvironment(context.getEnvironment());
        context.addBeanFactoryPostProcessor(placeholders);
        context.register(JwtService.class);
        return context;
    }

    private void assertContextFailsToCreateJwtService(String secret, boolean setSecretProperty) {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources().remove("systemEnvironment");
            context.getEnvironment().getPropertySources().remove("systemProperties");
            if (setSecretProperty) {
                context.getEnvironment().getPropertySources().addFirst(
                        new MapPropertySource("jwt-test", Map.of("queuecare.jwt.secret", secret))
                );
            }
            context.register(JwtService.class);

            assertThatThrownBy(context::refresh)
                    .isInstanceOf(RuntimeException.class);
        }
    }

    private Account account() {
        Account account = new Account("user@example.com", "hash", "User", null);
        account.setRoles(Set.of(AccountRole.ROLE_USER));
        setId(account, UUID.randomUUID());
        return account;
    }

    private void setId(Account account, UUID id) {
        try {
            var field = account.getClass().getSuperclass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(account, id);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
