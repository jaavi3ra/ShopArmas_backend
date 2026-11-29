package com.shoparmas.gta.postgresit;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PostgresConnectionGuardIT {
    private static final String RUN = "0123456789abcdef0123456789abcdef";

    @Test
    void usaUnSoloDestinoParaJpaYFlyway() {
        var props = PostgresTestConnection.validatedProperties(environment(), List.of());
        assertThat(props.get("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://127.0.0.1:55439/shoparmas_it_" + RUN)
                .isEqualTo(props.get("spring.flyway.url"));
        assertThat(props.get("spring.datasource.username")).isEqualTo(props.get("spring.flyway.user"));
        assertThat(props.get("spring.datasource.password")).isEqualTo(props.get("spring.flyway.password"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"5432", "0", "65536", "55439/otra", "55439?ssl=true", "externo.example:5432"})
    void rechazaValoresQueCambianElDestino(String port) {
        var env = environment();
        env.put("SHOPARMAS_IT_PORT", port);
        assertThatThrownBy(() -> PostgresTestConnection.validatedProperties(env, List.of()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rechazaOverridesYCredencialesAjenas() {
        var env = environment();
        env.put("TEST_DB_URL", "jdbc:postgresql://externo.example/otra");
        assertThatThrownBy(() -> PostgresTestConnection.validatedProperties(env, List.of()))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> PostgresTestConnection.validatedProperties(
                environment(), List.of("spring.flyway.url"))).isInstanceOf(IllegalStateException.class);
        env.remove("TEST_DB_URL");
        env.put("SHOPARMAS_IT_USER", "otro_usuario");
        assertThatThrownBy(() -> PostgresTestConnection.validatedProperties(env, List.of()))
                .isInstanceOf(IllegalStateException.class);
    }

    private Map<String, String> environment() {
        return new HashMap<>(Map.of("SHOPARMAS_IT_RUN", RUN, "SHOPARMAS_IT_PORT", "55439",
                "SHOPARMAS_IT_USER", "shoparmas_it_0123456789abcdef", "SHOPARMAS_IT_PASSWORD", RUN,
                "SHOPARMAS_IT_JWT", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="));
    }
}
