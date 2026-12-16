package org.example.queuecarebackend.common.health;

import org.example.queuecarebackend.common.response.ApiResponse;
import org.example.queuecarebackend.common.response.ApiErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {
    private static final Logger log = LoggerFactory.getLogger(HealthController.class);
    private final DataSource dataSource;

    public HealthController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping
    public ApiResponse<Map<String, String>> health() {
        return ApiResponse.success("Ứng dụng đang hoạt động", Map.of("status", "UP"));
    }

    @GetMapping("/readiness")
    public ResponseEntity<?> readiness() {
        try (var connection = dataSource.getConnection()) {
            if (connection.isValid(2)) {
                return ResponseEntity.ok(ApiResponse.success(
                        "Ứng dụng và cơ sở dữ liệu đã sẵn sàng",
                        Map.of("status", "UP", "database", "UP")
                ));
            }
            return unavailable();
        } catch (SQLException exception) {
            log.warn(
                    "Database readiness check failed (SQLState={}, errorCode={})",
                    exception.getSQLState(),
                    exception.getErrorCode()
            );
            return unavailable();
        }
    }

    private ResponseEntity<ApiErrorResponse> unavailable() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiErrorResponse.of(
                        "Cơ sở dữ liệu chưa sẵn sàng",
                        java.util.List.of(),
                        "/api/v1/health/readiness"
                ));
    }
}
