package org.example.queuecarebackend.testsupport;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;

public final class H2DatasourceIsolationGuard
        implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    public static void validate(Environment environment) {
        String url = environment.getProperty("spring.datasource.url");
        String driver = environment.getProperty("spring.datasource.driver-class-name");
        String schemaAction = environment.getProperty("spring.jpa.hibernate.ddl-auto");

        if (url == null
                || !url.startsWith("jdbc:h2:mem:")
                || url.toLowerCase().contains("postgres")) {
            throw new IllegalStateException(
                    "H2 test aborted: spring.datasource.url must be an isolated jdbc:h2:mem datasource"
            );
        }
        if (!"org.h2.Driver".equals(driver)) {
            throw new IllegalStateException(
                    "H2 test aborted: spring.datasource.driver-class-name must be org.h2.Driver"
            );
        }
        if (!"create-drop".equals(schemaAction)) {
            throw new IllegalStateException(
                    "H2 test aborted: spring.jpa.hibernate.ddl-auto must be create-drop"
            );
        }

        String[] activeProfiles = environment.getActiveProfiles();
        for (String profile : activeProfiles) {
            if ("prod".equalsIgnoreCase(profile)) {
                throw new IllegalStateException(
                        "H2 test aborted: production profile must not be active"
                );
            }
        }
    }

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        validate(context.getEnvironment());
    }
}
