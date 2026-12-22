package org.example.queuecarebackend.testsupport;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class H2DatasourceIsolationGuardTest {

    @Test
    void acceptsExplicitIsolatedH2Context() {
        MockEnvironment environment = h2Environment();

        assertThatCode(() -> H2DatasourceIsolationGuard.validate(environment))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsMissingDatasourceUrl() {
        MockEnvironment environment = h2Environment();
        environment.setProperty("spring.datasource.url", "");

        assertThatThrownBy(() -> H2DatasourceIsolationGuard.validate(environment))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("jdbc:h2:mem");
    }

    @Test
    void rejectsPostgresqlUrl() {
        MockEnvironment environment = h2Environment();
        environment.setProperty(
                "spring.datasource.url",
                "jdbc:postgresql://localhost:5432/queuecare"
        );

        assertThatThrownBy(() -> H2DatasourceIsolationGuard.validate(environment))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("jdbc:h2:mem");
    }

    @Test
    void rejectsNonH2Driver() {
        MockEnvironment environment = h2Environment();
        environment.setProperty(
                "spring.datasource.driver-class-name",
                "org.postgresql.Driver"
        );

        assertThatThrownBy(() -> H2DatasourceIsolationGuard.validate(environment))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("org.h2.Driver");
    }

    @Test
    void rejectsUnsafeSchemaLifecycle() {
        MockEnvironment environment = h2Environment();
        environment.setProperty("spring.jpa.hibernate.ddl-auto", "update");

        assertThatThrownBy(() -> H2DatasourceIsolationGuard.validate(environment))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("create-drop");
    }

    @Test
    void rejectsProdProfile() {
        MockEnvironment environment = h2Environment();
        environment.setActiveProfiles("prod");

        assertThatThrownBy(() -> H2DatasourceIsolationGuard.validate(environment))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("production profile");
    }

    @Test
    void acceptsTestProfileContainingProd() {
        MockEnvironment environment = h2Environment();
        environment.setActiveProfiles("h2-production-jwt-test");

        assertThatCode(() -> H2DatasourceIsolationGuard.validate(environment))
                .doesNotThrowAnyException();
    }

    private MockEnvironment h2Environment() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty(
                "spring.datasource.url",
                "jdbc:h2:mem:guard-test;DB_CLOSE_DELAY=-1"
        );
        environment.setProperty(
                "spring.datasource.driver-class-name",
                "org.h2.Driver"
        );
        environment.setProperty(
                "spring.jpa.hibernate.ddl-auto",
                "create-drop"
        );
        return environment;
    }
}
