package ch.sthomas.hack.start.ws.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import tools.jackson.databind.ObjectMapper;

/**
 * Boot's own JsonMapper has to back off. If our mapper is declared as ObjectMapper it does not, and
 * injecting an ObjectMapper fails with "more than one 'primary' bean".
 */
class WsBaseConfigTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner()
                    .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class))
                    .withUserConfiguration(WsBaseConfig.class);

    @Test
    void exactlyOneObjectMapperBean() {
        runner.run(context -> assertThat(context).hasSingleBean(ObjectMapper.class));
    }
}
