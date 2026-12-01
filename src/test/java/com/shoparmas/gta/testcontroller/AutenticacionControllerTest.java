package com.shoparmas.gta.testcontroller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.jayway.jsonpath.JsonPath;
import com.shoparmas.gta.assembler.LoginAssembler;
import com.shoparmas.gta.assembler.RegistroAssembler;
import com.shoparmas.gta.assembler.UsuarioAssembler;
import com.shoparmas.gta.config.SecurityConfig;
import com.shoparmas.gta.config.WebClientConfig;
import com.shoparmas.gta.controller.LoginController;
import com.shoparmas.gta.controller.RegistroController;
import com.shoparmas.gta.controller.UsuarioController;
import com.shoparmas.gta.model.Rol;
import com.shoparmas.gta.model.Usuario;
import com.shoparmas.gta.repository.RolRepository;
import com.shoparmas.gta.repository.UsuarioRepository;
import com.shoparmas.gta.security.JwtService;
import com.shoparmas.gta.security.UsuarioDetailsService;
import com.shoparmas.gta.service.UsuarioService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.config.EnableHypermediaSupport;
import org.springframework.http.HttpHeaders;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({LoginController.class, UsuarioController.class, RegistroController.class})
@Import({SecurityConfig.class, WebClientConfig.class, LoginAssembler.class, UsuarioAssembler.class,
        RegistroAssembler.class, UsuarioService.class, UsuarioDetailsService.class, JwtService.class})
@EnableHypermediaSupport(type = EnableHypermediaSupport.HypermediaType.HAL)
class AutenticacionControllerTest {
    private static final String EMISOR = "shoparmas-test";
    private static final String AUDIENCIA = "shoparmas-web-test";
    private static final String CORREO = "prueba@example.test";
    private static final String CONTRASENA = "SoloPruebas123";
    private static final String PREFIJO = "{pbkdf2@SpringSecurity_v5_8}";
    private static final String HASH_EXISTENTE = PREFIJO
            + Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8().encode(CONTRASENA);

    @Autowired private MockMvc mvc;
    @Autowired private JwtEncoder encoder;
    @Autowired private SecretKey jwtKey;
    @Autowired private JwtDecoder decoder;
    @Autowired private PasswordEncoder passwords;
    @MockitoBean private UsuarioRepository usuarios;
    @MockitoBean private RolRepository roles;

    @DynamicPropertySource
    static void jwtConfig(DynamicPropertyRegistry registry) {
        String secreto = Base64.getEncoder().encodeToString(claveAleatoria());
        registry.add("JWT_SECRET", () -> secreto);
        registry.add("JWT_ISSUER", () -> EMISOR);
        registry.add("JWT_AUDIENCE", () -> AUDIENCIA);
    }

    @Test
    void autenticaHashExistenteYEmiteUnJwtDeUnaHora() throws Exception {
        when(usuarios.findByCorreo(CORREO)).thenReturn(Optional.of(usuario(true, "Usuario")));

        String respuesta = mvc.perform(login(CONTRASENA))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(3600))
                .andReturn().getResponse().getContentAsString();

        String token = JsonPath.read(respuesta, "$.accessToken");
        var jwt = decoder.decode(token);
        assertThat(jwt.getHeaders().get("alg")).isEqualTo("HS256");
        assertThat(jwt.getSubject()).isEqualTo("12");
        assertThat(jwt.getAudience()).containsExactly(AUDIENCIA);
        assertThat(jwt.getClaimAsString("rol")).isEqualTo("Usuario");
        assertThat(jwt.getExpiresAt()).isEqualTo(jwt.getIssuedAt().plusSeconds(3600));
    }

    @Test
    void rechazaContrasenaIncorrectaConRespuestaGenerica() throws Exception {
        when(usuarios.findByCorreo(CORREO)).thenReturn(Optional.of(usuario(true, "Usuario")));
        mvc.perform(login("incorrecta")).andExpect(status().isUnauthorized()).andExpect(content().string(""));
    }

    @Test
    void rechazaCorreoDesconocidoConLaMismaRespuesta() throws Exception {
        mvc.perform(login(CONTRASENA)).andExpect(status().isUnauthorized()).andExpect(content().string(""));
    }

    @Test
    void rechazaCuentaInactivaConLaMismaRespuesta() throws Exception {
        when(usuarios.findByCorreo(CORREO)).thenReturn(Optional.of(usuario(false, "Usuario")));
        mvc.perform(login(CONTRASENA)).andExpect(status().isUnauthorized()).andExpect(content().string(""));
    }

    @Test
    void perfilUsaRolVigenteYConsultaUnaVez() throws Exception {
        when(usuarios.findWithRolByIdUsuario(12)).thenReturn(Optional.of(usuario(true, "Administrador")));
        String token = firmar(encoder, EMISOR, AUDIENCIA, Instant.now().plusSeconds(60));

        mvc.perform(get("/api/v1/usuario/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idUsuario").value(12))
                .andExpect(jsonPath("$.nombreUsuario").value("Prueba"))
                .andExpect(jsonPath("$.correo").value(CORREO))
                .andExpect(jsonPath("$.rol").value("Administrador"))
                .andExpect(jsonPath("$.saldo").value(100000))
                .andExpect(jsonPath("$.puntosRp").value(0))
                .andExpect(jsonPath("$.contrasenaHash").doesNotExist())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

        verify(usuarios).findWithRolByIdUsuario(12);
    }

    @Test
    void exigeTokenInclusoParaHead() throws Exception {
        mvc.perform(get("/api/v1/usuario/me")).andExpect(status().isUnauthorized());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head("/api/v1/usuario/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rechazaTokenVencidoAunqueSeaReciente() throws Exception {
        rechazar(firmar(encoder, EMISOR, AUDIENCIA, Instant.now().minusSeconds(1)));
    }

    @Test
    void rechazaFirmaDistintaYTokenManipulado() throws Exception {
        Instant exp = Instant.now().plusSeconds(60);
        JwtEncoder otro = NimbusJwtEncoder.withSecretKey(new SecretKeySpec(claveAleatoria(), "HmacSHA256"))
                .algorithm(MacAlgorithm.HS256).build();
        rechazar(firmar(otro, EMISOR, AUDIENCIA, exp));
        String valido = firmar(encoder, EMISOR, AUDIENCIA, exp);
        int inicioFirma = valido.lastIndexOf('.') + 1;
        char primerCaracter = valido.charAt(inicioFirma) == 'A' ? 'B' : 'A';
        rechazar(valido.substring(0, inicioFirma) + primerCaracter + valido.substring(inicioFirma + 1));
    }

    @Test
    void rechazaHs384AunqueSeFirmeConLaMismaClave() throws Exception {
        var otraClave = new SecretKeySpec(jwtKey.getEncoded(), "HmacSHA384");
        var otroAlgoritmo = NimbusJwtEncoder.withSecretKey(otraClave).algorithm(MacAlgorithm.HS384).build();
        var claims = JwtClaimsSet.builder().subject("12").issuer(EMISOR).audience(List.of(AUDIENCIA))
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).claim("rol", "Usuario").build();
        rechazar(otroAlgoritmo.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS384).build(), claims)).getTokenValue());
    }

    @Test
    void rechazaEmisorOAudienciaIncorrectos() throws Exception {
        Instant exp = Instant.now().plusSeconds(60);
        rechazar(firmar(encoder, "otro-emisor", AUDIENCIA, exp));
        rechazar(firmar(encoder, EMISOR, "otra-audiencia", exp));
    }

    @Test
    void unaCuentaDesactivadaPierdeAccesoEnLaSiguientePeticion() throws Exception {
        when(usuarios.findWithRolByIdUsuario(12))
                .thenReturn(Optional.of(usuario(true, "Usuario")), Optional.of(usuario(false, "Usuario")));
        String token = firmar(encoder, EMISOR, AUDIENCIA, Instant.now().plusSeconds(60));
        mvc.perform(get("/api/v1/usuario/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
        rechazar(token);
    }

    @Test
    void registroPublicoAsignaUsuarioYHashCompatibleAunqueLeEnvienOtroRol() throws Exception {
        when(roles.findByNombreRol("Usuario")).thenReturn(Optional.of(rol("Usuario")));
        when(usuarios.save(any(Usuario.class))).thenAnswer(invocacion -> {
            Usuario nuevo = invocacion.getArgument(0);
            assertThat(nuevo.getRol().getNombreRol()).isEqualTo("Usuario");
            assertThat(nuevo.getContrasenaHash()).startsWith(PREFIJO).doesNotContain(PREFIJO + PREFIJO);
            assertThat(passwords.matches(CONTRASENA, nuevo.getContrasenaHash())).isTrue();
            nuevo.setIdUsuario(12);
            return nuevo;
        });
        mvc.perform(post("/api/v1/registro").contentType("application/json").accept("application/hal+json")
                .content("""
                        {"nombreUsuario":"Prueba","correo":"%s","contrasena":"%s","rol":"Administrador"}
                        """.formatted(CORREO, CONTRASENA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idRol").value(2))
                .andExpect(jsonPath("$.contrasenaHash").doesNotExist());
    }

    @Test
    void corsAceptaAuthorizationDesdeViteSinCookies() throws Exception {
        mvc.perform(options("/api/v1/usuario/me")
                .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder login(String contrasena) {
        return post("/api/v1/login").contentType("application/json").content("""
                {"correo":"%s","contrasena":"%s"}
                """.formatted(CORREO, contrasena));
    }

    private void rechazar(String token) throws Exception {
        mvc.perform(get("/api/v1/usuario/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    private String firmar(JwtEncoder firmante, String issuer, String aud, Instant exp) {
        var claims = JwtClaimsSet.builder().subject("12").issuer(issuer).audience(List.of(aud))
                .issuedAt(exp.minusSeconds(3600)).expiresAt(exp).claim("rol", "Usuario").build();
        return firmante.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private Usuario usuario(boolean activo, String nombreRol) {
        Usuario usuario = new Usuario();
        usuario.setIdUsuario(12);
        usuario.setNombreUsuario("Prueba");
        usuario.setCorreo(CORREO);
        usuario.setContrasenaHash(HASH_EXISTENTE);
        usuario.setRol(rol(nombreRol));
        usuario.setActivo(activo);
        return usuario;
    }

    private Rol rol(String nombreRol) {
        Rol rol = new Rol();
        rol.setIdRol(2);
        rol.setNombreRol(nombreRol);
        return rol;
    }

    private static byte[] claveAleatoria() {
        byte[] clave = new byte[48];
        new SecureRandom().nextBytes(clave);
        return clave;
    }
}
