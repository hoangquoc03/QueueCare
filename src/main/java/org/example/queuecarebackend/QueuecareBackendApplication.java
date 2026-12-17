package org.example.queuecarebackend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class QueuecareBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(QueuecareBackendApplication.class, args);
    }

}
