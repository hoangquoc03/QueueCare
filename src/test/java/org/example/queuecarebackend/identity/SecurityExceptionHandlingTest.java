package org.example.queuecarebackend.identity;

import com.jayway.jsonpath.JsonPath;
import org.example.queuecarebackend.common.exception.GlobalExceptionHandler;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.example.queuecarebackend.identity.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@org.springframework.test.context.ContextConfiguration(initializers = org.example.queuecarebackend.testsupport.H2DatasourceIsolationGuard.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:h2:mem:security-exceptions;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false"
})
@AutoConfigureMockMvc
@Transactional
class SecurityExceptionHandlingTest {
    private static final String TEST_PASSWORD = "Security-Test-Password-123";
    private static final String FORBIDDEN_MESSAGE = "Bạn không có quyền thực hiện thao tác này";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Test
    void defaultInMemoryUserDetailsManagerIsNotConfigured() {
        assertThat(applicationContext.containsBean("inMemoryUserDetailsManager")).isFalse();
    }

    @Test
    void databaseLoginIssuesJwtThatCanAccessProtectedApi() throws Exception {
        Account user = createAccount(false);

        String loginResponse = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + user.getEmail()
                                + "\",\"password\":\"" + TEST_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String accessToken = JsonPath.read(loginResponse, "$.data.accessToken");

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(user.getEmail()));
    }

    @Test
    void userCallingAdminApiGetsStandardForbiddenResponse() throws Exception {
        Account user = createAccount(false);
        String accessToken = jwtService.generateAccessToken(user);

        mockMvc.perform(get("/api/v1/admin/users")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(FORBIDDEN_MESSAGE))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.errors").isEmpty())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.path").value("/api/v1/admin/users"));
    }

    @Test
    void adminCallingAdminApiIsNotBlockedByExceptionHandler() throws Exception {
        Account admin = createAccount(true);
        String accessToken = jwtService.generateAccessToken(admin);

        mockMvc.perform(get("/api/v1/admin/users")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void anonymousCallingProtectedApiGetsUnauthorizedResponse() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Yêu cầu xác thực"))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.errors").isEmpty())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.path").value("/api/v1/admin/users"));
    }

    @Test
    void publicHealthEndpointRemainsAccessibleAnonymously() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("UP"));
    }

    @Test
    void databaseCredentialsCannotAuthenticateThroughBasicOrFormLogin() throws Exception {
        Account user = createAccount(false);
        String basicCredentials = Base64.getEncoder().encodeToString(
                (user.getEmail() + ":" + TEST_PASSWORD).getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Basic " + basicCredentials))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/login")
                        .param("username", user.getEmail())
                        .param("password", TEST_PASSWORD))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"));
    }

    @Test
    void validationAndBusinessErrorsKeepTheirExistingStatuses() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Dữ liệu gửi lên không hợp lệ"));

        Account user = createAccount(false);
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + user.getEmail()
                                + "\",\"password\":\"Incorrect-Test-Password\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Email hoặc mật khẩu không đúng"));
    }

    @Test
    void accessDeniedExceptionDoesNotExposeInternalDetails() throws Exception {
        MockMvc standaloneMvc = MockMvcBuilders.standaloneSetup(new AccessDeniedTestController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        standaloneMvc.perform(get("/test/access-denied"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(FORBIDDEN_MESSAGE))
                .andExpect(content().string(not(containsString("internal security detail"))));
    }

    private Account createAccount(boolean admin) {
        Account account = new Account(
                "security-test-" + UUID.randomUUID() + "@example.com",
                passwordEncoder.encode(TEST_PASSWORD),
                "Security Test",
                null
        );
        account.changeStatus(AccountStatus.ACTIVE);
        if (admin) {
            account.setRoles(Set.of(AccountRole.ROLE_USER));
            account.assignAdminScope(AdminScope.SYSTEM, null, null);
        } else {
            account.setRoles(Set.of(AccountRole.ROLE_USER));
        }
        return accountRepository.saveAndFlush(account);
    }

    @RestController
    static class AccessDeniedTestController {
        @GetMapping("/test/access-denied")
        void accessDenied() {
            throw new AccessDeniedException("internal security detail");
        }
    }
}
