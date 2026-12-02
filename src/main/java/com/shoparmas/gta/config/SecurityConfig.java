package com.shoparmas.gta.config;

import jakarta.servlet.DispatcherType;
import org.springframework.http.HttpMethod;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Set;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.shoparmas.gta.security.UsuarioDetailsService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebSecurity
public class SecurityConfig {
    private static final String PBKDF2_ID = "pbkdf2@SpringSecurity_v5_8";

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new DelegatingPasswordEncoder(PBKDF2_ID,
                java.util.Map.of(PBKDF2_ID, Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8()));
    }

    @Bean
    SecretKey jwtKey(@Value("${shoparmas.jwt.secret}") String secret) {
        byte[] clave;
        try {
            clave = Base64.getDecoder().decode(secret);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("JWT_SECRET debe estar codificado en Base64");
        }

        if (clave.length < 32) {
            throw new IllegalArgumentException("JWT_SECRET debe contener al menos 32 bytes aleatorios");
        }
        return new SecretKeySpec(clave, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtKey) {
        return NimbusJwtEncoder.withSecretKey(jwtKey).algorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtKey, @Value("${shoparmas.jwt.issuer}") String issuer,
            @Value("${shoparmas.jwt.audience}") String audience) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtKey)
                .macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtIssuerValidator(issuer),
                new JwtTimestampValidator(Duration.ZERO),
                new JwtClaimValidator<>("exp", java.util.Objects::nonNull),
                new JwtClaimValidator<List<String>>("aud", valores -> valores != null && valores.contains(audience))));
        return decoder;
    }

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, UsuarioDetailsService usuarios,
            @Value("${springdoc.swagger-ui.enabled:true}") boolean swaggerUi,
            @Value("${springdoc.api-docs.enabled:true}") boolean apiDocs) throws Exception {
        return http.cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(reglas -> {
                    if (swaggerUi) {
                        reglas.requestMatchers(HttpMethod.GET,
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/swagger-resources/**",
                                "/webjars/**").permitAll();
                    }
                    if (apiDocs) {
                        reglas.requestMatchers(HttpMethod.GET,
                                "/v3/api-docs/**",
                                "/v3/api-docs.yaml").permitAll();
                    }
                    reglas.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.GET,
                                "/ping",
                                "/health",
                                "/api/v1/imagen-producto/archivo/{nombre}",
                                "/api/v1/catalogo/**").permitAll()
                        .requestMatchers(HttpMethod.HEAD, "/api/v1/imagen-producto/archivo/{nombre}").permitAll()
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/registro",
                                "/api/v1/login").permitAll()
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/usuario/me",
                                "/api/v1/compra/metodos-envio",
                                "/api/v1/favorito",
                                "/api/v1/favorito/usuario/{idUsuario}/producto/{idProducto}",
                                "/api/v1/direccion",
                                "/api/v1/direccion/{idDireccion}",
                                "/api/v1/comuna",
                                "/api/v1/venta/{idVenta}",
                                "/api/v1/ventas/mis-compras",
                                "/api/v1/ventas/{idVenta}",
                                "/api/v1/detalle-venta/{idDetalleVenta}").hasAnyRole("USUARIO", "ADMINISTRADOR")
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/favorito",
                                "/api/v1/compra",
                                "/api/v1/compra/cotizacion",
                                "/api/v1/direccion").hasAnyRole("USUARIO", "ADMINISTRADOR")
                        .requestMatchers(HttpMethod.PUT,
                                "/api/v1/direccion/editar-direccion/{idDireccion}").hasAnyRole("USUARIO", "ADMINISTRADOR")
                        .requestMatchers(HttpMethod.DELETE,
                                "/api/v1/direccion/eliminar/{idDireccion}",
                                "/api/v1/favorito/usuario/{idUsuario}/producto/{idProducto}").hasAnyRole("USUARIO", "ADMINISTRADOR")
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/producto",
                                "/api/v1/categoria",
                                "/api/v1/subcategoria",
                                "/api/v1/estado-arma",
                                "/api/v1/imagen-producto/producto/{idProducto}",
                                "/api/v1/producto/{idProducto}",
                                "/api/v1/imagen-producto/{idImagen}",
                                "/api/v1/filtro/producto/{idProducto}",
                                "/api/v1/categoria/{idCategoria}",
                                "/api/v1/subcategoria/{idSubcategoria}",
                                "/api/v1/estado-arma/{idEstadoArma}").hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/producto",
                                "/api/v1/catalogo",
                                "/api/v1/imagen-producto",
                                "/api/v1/imagen-producto/archivo",
                                "/api/v1/categoria",
                                "/api/v1/subcategoria",
                                "/api/v1/estado-arma").hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.PUT,
                                "/api/v1/producto/editar-producto/{idProducto}",
                                "/api/v1/producto/publicacion/{idProducto}",
                                "/api/v1/catalogo/editar-catalogo/{idProducto}",
                                "/api/v1/imagen-producto/editar-imagen/{idImagen}",
                                "/api/v1/filtro/editar-filtro/{idProducto}",
                                "/api/v1/categoria/editar-categoria/{idCategoria}",
                                "/api/v1/subcategoria/editar-subcategoria/{idSubcategoria}",
                                "/api/v1/estado-arma/editar-estado/{idEstadoArma}").hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.DELETE,
                                "/api/v1/producto/eliminar/{idProducto}",
                                "/api/v1/imagen-producto/eliminar/{idImagen}",
                                "/api/v1/categoria/eliminar/{idCategoria}",
                                "/api/v1/subcategoria/eliminar/{idSubcategoria}",
                                "/api/v1/estado-arma/eliminar/{idEstadoArma}").hasRole("ADMINISTRADOR")
                        .anyRequest().denyAll();
                })
                .oauth2ResourceServer(resource -> resource.jwt(jwt -> jwt.jwtAuthenticationConverter(token -> {
                    Integer id = idDelToken(token.getSubject());
                    var principal = usuarios.buscarActivo(id)
                            .orElseThrow(() -> new InvalidBearerTokenException("Cuenta no disponible"));
                    if (!Set.of("Usuario", "Administrador").contains(principal.perfil().rol())) {
                        throw new InvalidBearerTokenException("Rol de cuenta no disponible");
                    }
                    return UsernamePasswordAuthenticationToken.authenticated(
                            principal, null, List.of(principal.autoridad()));
                })))
                .build();
    }

    private Integer idDelToken(String subject) {
        try {
            int id = Integer.parseInt(subject);
            if (id > 0) return id;
        } catch (NumberFormatException ignored) {
            // Una identidad inválida se rechaza como token inválido.
        }
        throw new InvalidBearerTokenException("Identidad de token inválida");
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of(
                "https://shop-armas-v2.vercel.app",
                "http://localhost:5173",
                "http://localhost:3000"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
