package ch.sthomas.hack.start.ws.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.support.ResourcePropertySource;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/** Runs with the deployed configuration. The public route forwards everything to the main port. */
@SpringBootTest(
        classes = {
            ActuatorExposureTest.WebOnly.class,
            WsSecurityConfig.class,
            WsMvcConfig.class
        },
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.config.location=" + ActuatorExposureTest.DEPLOYED_CONFIG)
class ActuatorExposureTest {

    static final String DEPLOYED_CONFIG = "file:../../deploy/config/";

    @LocalServerPort private int mainPort;
    @LocalManagementPort private int managementPort;

    /** The random test ports always differ, so compare the configured ones. */
    @Test
    void managementHasItsOwnPort() throws IOException {
        final var deployed = new StandardEnvironment();
        deployed.getPropertySources()
                .addFirst(new ResourcePropertySource(DEPLOYED_CONFIG + "application.properties"));
        assertNotEquals(
                deployed.getProperty("server.port"),
                deployed.getProperty("management.server.port"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "/health", "/env", "/loggers", "/heapdump", "/prometheus"})
    void mainPortServesNoActuatorEndpoint(final String endpoint) throws Exception {
        assertEquals(404, status(mainPort, "/actuator" + endpoint));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/livez", "/readyz"})
    void mainPortServesTheProbes(final String path) throws Exception {
        assertEquals(200, status(mainPort, path));
    }

    @Test
    void managementPortServesHealthButNotTheEnvironment() throws Exception {
        assertEquals(200, status(managementPort, "/actuator/health"));
        assertEquals(404, status(managementPort, "/actuator/env"));
    }

    private static int status(final int port, final String path)
            throws IOException, InterruptedException {
        final var uri = URI.create("http://localhost:" + port + path);
        try (final var client = HttpClient.newHttpClient()) {
            return client.send(
                            HttpRequest.newBuilder(uri).build(),
                            HttpResponse.BodyHandlers.discarding())
                    .statusCode();
        }
    }

    @EnableAutoConfiguration(
            excludeName = {
                "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
                "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
                "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration"
            })
    static class WebOnly {}
}
