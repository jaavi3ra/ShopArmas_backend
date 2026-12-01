package com.shoparmas.gta.testcontroller;

import com.shoparmas.gta.assembler.CatalogoAssembler;
import com.shoparmas.gta.assembler.LoginAssembler;
import com.shoparmas.gta.assembler.UsuarioAssembler;
import com.shoparmas.gta.config.SecurityConfig;
import com.shoparmas.gta.config.WebClientConfig;
import com.shoparmas.gta.controller.CatalogoController;
import com.shoparmas.gta.controller.LoginController;
import com.shoparmas.gta.controller.PingController;
import com.shoparmas.gta.controller.UsuarioController;
import com.shoparmas.gta.security.JwtService;
import com.shoparmas.gta.security.UsuarioDetailsService;
import com.shoparmas.gta.service.ProductoService;
import com.shoparmas.gta.service.UsuarioService;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springdoc.core.properties.SwaggerUiOAuthProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springdoc.webmvc.ui.SwaggerConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.hateoas.config.EnableHypermediaSupport;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({CatalogoController.class, LoginController.class, PingController.class, UsuarioController.class})
@Import({SecurityConfig.class, WebClientConfig.class, CatalogoAssembler.class, LoginAssembler.class,
        UsuarioAssembler.class})
@ImportAutoConfiguration({SpringDocConfiguration.class, SpringDocConfigProperties.class,
        SpringDocWebMvcConfiguration.class, SwaggerConfig.class, SwaggerUiConfigProperties.class,
        SwaggerUiOAuthProperties.class})
@EnableHypermediaSupport(type = EnableHypermediaSupport.HypermediaType.HAL)
class SwaggerEntornoTest {
    @Autowired private MockMvc mvc;
    @Autowired private RequestMappingHandlerMapping mappings;
    @MockitoBean private UsuarioDetailsService identidades;
    @MockitoBean private ProductoService productos;
    @MockitoBean private UsuarioService usuarios;
    @MockitoBean private JwtService jwtService;

    @DynamicPropertySource
    static void jwtConfig(DynamicPropertyRegistry registry) {
        byte[] clave = new byte[32];
        new SecureRandom().nextBytes(clave);
        registry.add("JWT_SECRET", () -> Base64.getEncoder().encodeToString(clave));
        registry.add("JWT_ISSUER", () -> "shoparmas-test");
        registry.add("JWT_AUDIENCE", () -> "swagger-test");
    }

    @Nested
    @ActiveProfiles("local")
    class Local {
        @Test
        void sirveLaUiYLosDocumentosSinJwt() throws Exception {
            mvc.perform(get("/swagger-ui.html"))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/swagger-ui/index.html"));
            mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
            mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.openapi").exists());
            mvc.perform(get("/v3/api-docs.yaml")).andExpect(status().isOk());
            mvc.perform(get("/v3/api-docs/swagger-config")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.url").value("/v3/api-docs"));
        }

        @Test
        void lasExcepcionesNoAbarcanOtrosMetodosNiRutas() throws Exception {
            mvc.perform(post("/v3/api-docs")).andExpect(status().isUnauthorized());
            mvc.perform(post("/api/v1/catalogo")).andExpect(status().isUnauthorized());
            mvc.perform(get("/ping"))
                    .andExpect(status().isOk())
                    .andExpect(content().string("pong"));
            verifyNoInteractions(productos);
        }

        @Test
        void mantieneElAccesoDeCatalogoLoginYPerfil() throws Exception {
            when(productos.listarProductosActivos()).thenReturn(List.of());
            when(identidades.autenticar("prueba@example.test", "SoloPruebas123"))
                    .thenThrow(new BadCredentialsException("Credenciales inválidas"));
            mvc.perform(get("/api/v1/catalogo")).andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith("application/hal+json"));
            mvc.perform(post("/api/v1/login").contentType("application/json").content("""
                    {"correo":"prueba@example.test","contrasena":"SoloPruebas123"}
                    """)).andExpect(status().isUnauthorized()).andExpect(handler().handlerType(LoginController.class));
            mvc.perform(get("/api/v1/usuario/me")).andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @ActiveProfiles("local")
    @ContextConfiguration(initializers = VariablesDesactivadas.class)
    class LocalConVariablesDesactivadas {
        @Test
        void lasVariablesDesregistranAmbosEndpoints() throws Exception {
            assertThat(mappings.getHandlerMethods().keySet()).noneMatch(mapping ->
                    mapping.getPatternValues().stream().anyMatch(ruta ->
                            ruta.equals("/swagger-ui.html") || ruta.startsWith("/v3/api-docs")));
            mvc.perform(get("/swagger-ui.html")).andExpect(status().isUnauthorized());
            mvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @ActiveProfiles("render")
    class RenderEnProduccion {
        @Test
        void elPerfilRenderSirveSwaggerYOpenApiSinJwt() throws Exception {
            mvc.perform(get("/swagger-ui.html"))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/swagger-ui/index.html"));
            mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
            mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.openapi").exists());
            mvc.perform(get("/v3/api-docs.yaml")).andExpect(status().isOk());
            mvc.perform(get("/ping"))
                    .andExpect(status().isOk())
                    .andExpect(content().string("pong"));
        }
    }

    static class VariablesDesactivadas implements ApplicationContextInitializer<ConfigurableApplicationContext> {
        @Override
        public void initialize(ConfigurableApplicationContext context) {
            context.getEnvironment().getPropertySources().addFirst(new SystemEnvironmentPropertySource(
                    "variablesSwagger", Map.of("SPRINGDOC_SWAGGER_UI_ENABLED", "false",
                            "SPRINGDOC_API_DOCS_ENABLED", "false")));
        }
    }
}
