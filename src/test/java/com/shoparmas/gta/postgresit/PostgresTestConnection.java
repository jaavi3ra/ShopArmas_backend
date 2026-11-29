package com.shoparmas.gta.postgresit;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.concurrent.TimeUnit;
import tools.jackson.databind.json.JsonMapper;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;

final class PostgresTestConnection implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        var inputs = System.getenv();
        Map<String, Object> properties = validatedProperties(inputs, System.getProperties().stringPropertyNames());
        verifyContainer(inputs);
        var environment = context.getEnvironment();
        var sources = environment.getPropertySources();
        List<String> names = sources.stream().map(PropertySource::getName).toList();
        names.forEach(sources::remove);
        environment.setActiveProfiles("test");
        sources.addFirst(new MapPropertySource("validated-postgres-it", properties));
    }

    static Map<String, Object> validatedProperties(Map<String, String> env, Iterable<String> systemKeys) {
        if (env.keySet().stream().map(key -> key.toUpperCase(Locale.ROOT)).anyMatch(
                key -> key.startsWith("SPRING_") || key.startsWith("TEST_DB_") || key.startsWith("DB_")
                        || key.startsWith("PG") || key.startsWith("JDK_JAVA_OPTIONS") || key.startsWith("MAVEN_")
                        || key.equals("JAVA_TOOL_OPTIONS") || key.equals("_JAVA_OPTIONS"))) {
            throw new IllegalStateException("La integración no admite overrides de conexión ni de ejecución.");
        }
        for (String key : systemKeys) {
            if (key.toLowerCase(Locale.ROOT).startsWith("spring.")) {
                throw new IllegalStateException("La integración no admite propiedades Spring de la JVM.");
            }
        }
        String run = required(env, "SHOPARMAS_IT_RUN", "[0-9a-f]{32}");
        String port = required(env, "SHOPARMAS_IT_PORT", "[1-9][0-9]{0,4}");
        if (Integer.parseInt(port) > 65535 || port.equals("5432")) {
            throw new IllegalStateException("Puerto temporal inválido.");
        }
        String user = required(env, "SHOPARMAS_IT_USER", "shoparmas_it_" + run.substring(0, 16));
        String password = required(env, "SHOPARMAS_IT_PASSWORD", "[0-9a-f]{32}");
        String key = required(env, "SHOPARMAS_IT_JWT", "[A-Za-z0-9+/]{43}=");
        String url = "jdbc:postgresql://127.0.0.1:" + port + "/shoparmas_it_" + run;

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("spring.datasource.url", url);
        properties.put("spring.datasource.username", user);
        properties.put("spring.datasource.password", password);
        properties.put("spring.flyway.url", url);
        properties.put("spring.flyway.user", user);
        properties.put("spring.flyway.password", password);
        properties.put("spring.flyway.enabled", true);
        properties.put("spring.flyway.locations", "classpath:db/migration");
        properties.put("spring.flyway.clean-disabled", true);
        properties.put("spring.jpa.hibernate.ddl-auto", "validate");
        properties.put("spring.jpa.hibernate.naming.physical-strategy",
                "org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl");
        properties.put("spring.docker.compose.enabled", false);
        properties.put("springdoc.api-docs.enabled", false);
        properties.put("springdoc.swagger-ui.enabled", false);
        properties.put("shoparmas.jwt.secret", key);
        properties.put("shoparmas.jwt.issuer", "shoparmas-postgres-it");
        properties.put("shoparmas.jwt.audience", "shoparmas-postgres-it");
        properties.put("shoparmas.jwt.access-ttl", "1h");
        return properties;
    }

    private static void verifyContainer(Map<String, String> env) {
        String id = required(env, "SHOPARMAS_IT_CONTAINER", "[0-9a-f]{64}");
        String run = env.get("SHOPARMAS_IT_RUN");
        try {
            var builder = new ProcessBuilder(
                    "C:\\Program Files\\Docker\\Docker\\resources\\bin\\docker.exe",
                    "--host", "npipe:////./pipe/dockerDesktopLinuxEngine", "container", "inspect", id);
            builder.environment().remove("DOCKER_CONTEXT");
            builder.environment().remove("DOCKER_HOST");
            builder.redirectError(ProcessBuilder.Redirect.DISCARD);
            Process process = builder.start();
            var output = new java.util.concurrent.FutureTask<byte[]>(() -> process.getInputStream().readAllBytes());
            Thread.startVirtualThread(output);
            if (!process.waitFor(10, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IllegalStateException("Docker no respondió al comprobar el contenedor temporal.");
            }
            if (process.exitValue() != 0) {
                throw new IllegalStateException("Docker no encontró el contenedor temporal.");
            }
            var container = JsonMapper.shared().readTree(output.get(2, TimeUnit.SECONDS)).path(0);
            var config = container.path("Config");
            var host = container.path("HostConfig");
            var network = container.path("NetworkSettings");
            var ports = network.path("Ports");
            var bindings = ports.path("5432/tcp");
            var binding = bindings.path(0);
            if (!id.equals(container.path("Id").asText())
                    || !("/shoparmas-pg-it-" + run).equals(container.path("Name").asText())
                    || !run.equals(config.path("Labels").path("com.shoparmas.postgres-it").asText())
                    || !container.path("State").path("Health").path("Status").asText().equals("healthy")
                    || !host.path("NetworkMode").asText().equals("bridge")
                    || network.path("Networks").size() != 1 || !network.path("Networks").has("bridge")
                    || ports.size() != 1 || bindings.size() != 1
                    || !binding.path("HostIp").asText().equals("127.0.0.1")
                    || !env.get("SHOPARMAS_IT_PORT").equals(binding.path("HostPort").asText())
                    || !host.path("Tmpfs").has("/var/lib/postgresql/data")) {
                throw new IllegalStateException("El destino JDBC no coincide con el contenedor temporal.");
            }
            for (var mount : container.path("Mounts")) {
                if (!mount.path("Type").asText().equals("tmpfs")) {
                    throw new IllegalStateException("El contenedor no tiene almacenamiento exclusivamente efímero.");
                }
            }
            var actual = new java.util.HashSet<String>();
            config.path("Env").forEach(value -> actual.add(value.asText()));
            if (!actual.contains("POSTGRES_DB=shoparmas_it_" + run)
                    || !actual.contains("POSTGRES_USER=" + env.get("SHOPARMAS_IT_USER"))
                    || !actual.contains("POSTGRES_PASSWORD=" + env.get("SHOPARMAS_IT_PASSWORD"))) {
                throw new IllegalStateException("Las credenciales no coinciden con el contenedor temporal.");
            }
        } catch (IOException | java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException | tools.jackson.core.JacksonException e) {
            throw new IllegalStateException("No se pudo verificar Docker antes de inicializar JDBC.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Se interrumpió la verificación del contenedor temporal.");
        }
    }

    private static String required(Map<String, String> env, String name, String pattern) {
        String value = env.getOrDefault(name, "");
        if (!value.matches(pattern)) {
            throw new IllegalStateException("Falta un valor temporal válido para " + name + ".");
        }
        return value;
    }
}
