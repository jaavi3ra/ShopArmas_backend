package com.shoparmas.gta.testcontroller;

import com.shoparmas.gta.DTO.ImagenProductoDTO;
import com.shoparmas.gta.DTO.PerfilRespuesta;
import java.math.BigDecimal;
import com.shoparmas.gta.assembler.ImagenProductoAssembler;
import com.shoparmas.gta.config.SecurityConfig;
import com.shoparmas.gta.config.WebClientConfig;
import com.shoparmas.gta.controller.ImagenProductoController;
import com.shoparmas.gta.security.UsuarioDetailsService;
import com.shoparmas.gta.security.UsuarioPrincipal;
import com.shoparmas.gta.service.ImagenProductoService;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.config.EnableHypermediaSupport;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ImagenProductoController.class)
@Import({ImagenProductoAssembler.class, WebClientConfig.class, SecurityConfig.class})
@EnableHypermediaSupport(type = EnableHypermediaSupport.HypermediaType.HAL)
class ImagenProductoControllerTest {

    @Autowired private MockMvc mvc;
    @Autowired private JwtEncoder encoder;
    @MockitoBean private ImagenProductoService imagenProductoService;
    @MockitoBean private UsuarioDetailsService usuarios;

    private String tokenAdmin;
    private String tokenUsuario;

    @DynamicPropertySource
    static void jwtConfig(DynamicPropertyRegistry registry) {
        byte[] clave = new byte[32];
        new SecureRandom().nextBytes(clave);
        registry.add("JWT_SECRET", () -> Base64.getEncoder().encodeToString(clave));
        registry.add("JWT_ISSUER", () -> "shoparmas-test");
        registry.add("JWT_AUDIENCE", () -> "imagen-test");
    }

    @BeforeEach
    void configurarIdentidades() {
        when(usuarios.buscarActivo(22)).thenReturn(Optional.of(principal(22, "Administrador")));
        when(usuarios.buscarActivo(21)).thenReturn(Optional.of(principal(21, "Usuario")));
        tokenAdmin = token(22, "Administrador");
        tokenUsuario = token(21, "Usuario");
    }

    @Test
    void subirArchivo_DeberiaRetornar200ConUrlImagenParaAdministrador() throws Exception {
        // GIVEN
        MockMultipartFile archivo = new MockMultipartFile(
                "archivo", "arma.webp", "image/webp", new byte[] { 'R', 'I', 'F', 'F', 4, 0, 0, 0, 'W', 'E', 'B', 'P' });
        ImagenProductoDTO respuesta = new ImagenProductoDTO();
        respuesta.setIdImagen(10);
        respuesta.setIdProducto(12);
        respuesta.setUrlImagen("https://i.ibb.co/arma.webp");
        respuesta.setImagenPrincipal(true);
        when(imagenProductoService.subirArchivo(eq(12), isNull(), eq(true), any())).thenReturn(respuesta);

        // WHEN / THEN
        mvc.perform(multipart("/api/v1/imagen-producto/archivo")
                        .file(archivo)
                        .param("idProducto", "12")
                        .param("imagenPrincipal", "true")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idImagen").value(10))
                .andExpect(jsonPath("$.idProducto").value(12))
                .andExpect(jsonPath("$.urlImagen").value("https://i.ibb.co/arma.webp"))
                .andExpect(jsonPath("$.imagenPrincipal").value(true));

        verify(imagenProductoService).subirArchivo(eq(12), isNull(), eq(true), any());
    }

    @Test
    void subirArchivo_DeberiaRechazarSinTokenOConRolUsuario() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile("archivo", "arma.webp", "image/webp", new byte[] { 1 });

        mvc.perform(multipart("/api/v1/imagen-producto/archivo")
                        .file(archivo)
                        .param("idProducto", "12"))
                .andExpect(status().isUnauthorized());

        mvc.perform(multipart("/api/v1/imagen-producto/archivo")
                        .file(archivo)
                        .param("idProducto", "12")
                        .header("Authorization", "Bearer " + tokenUsuario))
                .andExpect(status().isForbidden());

        verifyNoInteractions(imagenProductoService);
    }

    private UsuarioPrincipal principal(int id, String rol) {
        return new UsuarioPrincipal(new PerfilRespuesta(
                id, "usuario-" + id, "u" + id + "@example.test", rol, BigDecimal.ZERO, 0));
    }

    private String token(int id, String rol) {
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(Integer.toString(id))
                .issuer("shoparmas-test")
                .audience(List.of("imagen-test"))
                .issuedAt(ahora)
                .expiresAt(ahora.plusSeconds(300))
                .claim("rol", rol)
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
