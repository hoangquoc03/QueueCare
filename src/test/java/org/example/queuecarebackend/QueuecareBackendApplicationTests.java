package org.example.queuecarebackend;

import org.example.queuecarebackend.common.health.HealthController;
import org.example.queuecarebackend.common.response.ApiErrorResponse;
import org.example.queuecarebackend.common.response.ApiResponse;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

class QueuecareBackendApplicationTests {
    @Test
    void healthEndpointReportsApplicationIsUp() {
        HealthController controller = new HealthController(mock(DataSource.class));

        ApiResponse<Map<String, String>> response = controller.health();

        assertThat(response.success()).isTrue();
        assertThat(response.data()).containsEntry("status", "UP");
        assertThat(response.timestamp()).isNotNull();
    }

    @Test
    void readinessReportsOnlyGenericDatabaseStatusWhenAvailable() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(2)).thenReturn(true);

        var response = new HealthController(dataSource).readiness();

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isInstanceOf(ApiResponse.class);
        @SuppressWarnings("unchecked")
        ApiResponse<Map<String, String>> body = (ApiResponse<Map<String, String>>) response.getBody();
        assertThat(body.data()).containsExactlyInAnyOrderEntriesOf(Map.of(
                "status", "UP",
                "database", "UP"
        ));
    }

    @Test
    void readinessHidesDatabaseConnectionDetailsWhenUnavailable() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        SQLException connectionFailure = new SQLException(
                "jdbc:postgresql://private-db.internal/queuecare user=postgres password=secret-value",
                "08001",
                7
        );
        when(dataSource.getConnection()).thenThrow(connectionFailure);

        var response = new HealthController(dataSource).readiness();

        assertThat(response.getStatusCode()).isEqualTo(SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isInstanceOf(ApiErrorResponse.class);
        ApiErrorResponse body = (ApiErrorResponse) response.getBody();
        assertThat(body.message()).isEqualTo("Cơ sở dữ liệu chưa sẵn sàng");
        assertThat(body.toString())
                .doesNotContain("jdbc:postgresql", "private-db.internal", "postgres", "secret-value");
    }
}
