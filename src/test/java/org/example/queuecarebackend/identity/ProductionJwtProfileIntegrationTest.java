package org.example.queuecarebackend.identity;

import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;

import javax.sql.DataSource;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

@org.springframework.test.context.ContextConfiguration(initializers = org.example.queuecarebackend.testsupport.H2DatasourceIsolationGuard.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.profiles.active=h2-production-jwt-test",
        "spring.datasource.url=jdbc:h2:mem:production-jwt-profile;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "QUEUECARE_JWT_ISSUER=queuecare-production-profile-test",
        "QUEUECARE_JWT_AUDIENCE=queuecare-api-production-profile-test",
        "queuecare.bootstrap-system-admin.email=",
        "queuecare.bootstrap-system-admin.password="
})
class ProductionJwtProfileIntegrationTest {
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final Pattern ACCESS_TOKEN = Pattern.compile("\"accessToken\"\\s*:\\s*\"([^\"]+)\"");

    @Autowired
    private DataSource dataSource;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private Environment environment;

    @LocalServerPort
    private int port;

    @Test
    void testSpecificProfileUsesOnlyIsolatedH2Datasource() throws Exception {
        assertThat(environment.getActiveProfiles())
                .contains("h2-production-jwt-test")
                .doesNotContain("prod");

        try (Connection connection = dataSource.getConnection()) {
            assertThat(connection.getMetaData().getDatabaseProductName())
                    .containsIgnoringCase("h2");
            assertThat(connection.getMetaData().getDriverName())
                    .containsIgnoringCase("h2");
            assertThat(connection.getMetaData().getURL())
                    .startsWith("jdbc:h2:mem:");
        }

        assertThat(entityManagerFactory.getProperties().get("hibernate.hbm2ddl.auto"))
                .isEqualTo("create-drop");
    }

    @Test
    void jwtTestProfileServesHealthAndDatabaseReadinessFromIsolatedH2() throws Exception {
        HttpResponse<String> health = get("/api/v1/health", null);
        HttpResponse<String> readiness = get("/api/v1/health/readiness", null);

        assertThat(health.statusCode()).isEqualTo(HttpStatus.OK.value());
        assertThat(health.body()).contains("\"status\":\"UP\"");
        assertThat(readiness.statusCode()).isEqualTo(HttpStatus.OK.value());
        assertThat(readiness.body()).contains("\"database\":\"UP\"");
    }

    @Test
    void jwtTestProfileCanRegisterLoginAndAccessAuthenticatedAccount() throws Exception {
        String email = "jwt-profile-" + UUID.randomUUID() + "@example.test";
        String password = "test-only-password-123";
        String registrationBody = "{\"email\":\"" + email + "\",\"password\":\"" + password
                + "\",\"fullName\":\"JWT Profile Test\"}";
        HttpResponse<String> registration = post("/api/v1/auth/register", registrationBody);
        assertThat(registration.statusCode()).isEqualTo(HttpStatus.CREATED.value());

        String loginBody = "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
        HttpResponse<String> login = post("/api/v1/auth/login", loginBody);
        assertThat(login.statusCode()).isEqualTo(HttpStatus.OK.value());
        Matcher tokenMatcher = ACCESS_TOKEN.matcher(login.body());
        assertThat(tokenMatcher.find()).isTrue();
        String accessToken = tokenMatcher.group(1);
        assertThat(accessToken).isNotBlank();

        HttpResponse<String> account = get("/api/v1/auth/me", accessToken);

        assertThat(account.statusCode()).isEqualTo(HttpStatus.OK.value());
        assertThat(account.body()).contains("\"email\":\"" + email + "\"");
    }

    private HttpResponse<String> get(String path, String accessToken) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .GET();
        if (accessToken != null) {
            request.header("Authorization", "Bearer " + accessToken);
        }
        return HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return HTTP.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
