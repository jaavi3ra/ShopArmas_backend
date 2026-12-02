package com.shoparmas.gta.testcontroller;

import com.shoparmas.gta.DTO.CategoriaDTO;
import com.shoparmas.gta.dto.VentaHistorialDTO;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.springframework.hateoas.MediaTypes;
import com.shoparmas.gta.assembler.ProductoAssembler;
import com.shoparmas.gta.controller.ProductoController;
import com.shoparmas.gta.repository.EstadoArmaRepository;
import com.shoparmas.gta.repository.ImagenProductoRepository;
import com.shoparmas.gta.repository.SubcategoriaRepository;
import com.shoparmas.gta.service.ProductoService;
import com.shoparmas.gta.assembler.CategoriaAssembler;
import com.shoparmas.gta.assembler.ComunaAssembler;
import com.shoparmas.gta.controller.ComunaController;
import com.shoparmas.gta.model.Region;
import com.shoparmas.gta.repository.RegionRepository;
import com.shoparmas.gta.service.ComunaService;
import org.springframework.data.domain.Sort;
import com.shoparmas.gta.assembler.DetalleVentaAssembler;
import com.shoparmas.gta.assembler.DireccionAssembler;
import com.shoparmas.gta.assembler.FavoritoAssembler;
import com.shoparmas.gta.assembler.VentaAssembler;
import com.shoparmas.gta.config.SecurityConfig;
import com.shoparmas.gta.config.WebClientConfig;
import com.shoparmas.gta.controller.CategoriaController;
import com.shoparmas.gta.controller.DetalleVentaController;
import com.shoparmas.gta.controller.DireccionController;
import com.shoparmas.gta.controller.FavoritoController;
import com.shoparmas.gta.controller.HealthController;
import com.shoparmas.gta.controller.VentaController;
import com.shoparmas.gta.model.Comuna;
import com.shoparmas.gta.model.DetalleVenta;
import com.shoparmas.gta.model.Direccion;
import com.shoparmas.gta.model.EstadoVenta;
import com.shoparmas.gta.model.Favorito;
import com.shoparmas.gta.model.FavoritoID;
import com.shoparmas.gta.model.MetodoEnvio;
import com.shoparmas.gta.model.Producto;
import com.shoparmas.gta.model.Rol;
import com.shoparmas.gta.model.Usuario;
import com.shoparmas.gta.model.Venta;
import com.shoparmas.gta.repository.ComunaRepository;
import com.shoparmas.gta.repository.DetalleVentaRepository;
import com.shoparmas.gta.repository.DireccionRepository;
import com.shoparmas.gta.repository.FavoritoRepository;
import com.shoparmas.gta.repository.ProductoRepository;
import com.shoparmas.gta.repository.UsuarioRepository;
import com.shoparmas.gta.repository.VentaRepository;
import com.shoparmas.gta.security.UsuarioDetailsService;
import com.shoparmas.gta.service.CategoriaService;
import com.shoparmas.gta.service.DetalleVentaService;
import com.shoparmas.gta.service.DireccionService;
import com.shoparmas.gta.service.EstadoVentaService;
import com.shoparmas.gta.service.FavoritoService;
import com.shoparmas.gta.service.MetodoEnvioService;
import com.shoparmas.gta.service.UsuarioService;
import com.shoparmas.gta.service.VentaService;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.config.EnableHypermediaSupport;
import org.springframework.http.HttpMethod;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({DireccionController.class, FavoritoController.class, VentaController.class,
        DetalleVentaController.class, CategoriaController.class, HealthController.class, ComunaController.class,
        ProductoController.class, com.shoparmas.gta.controller.CompraController.class,
        com.shoparmas.gta.controller.ImagenProductoController.class})
@Import({SecurityConfig.class, WebClientConfig.class, UsuarioDetailsService.class,
        DireccionService.class, FavoritoService.class, VentaService.class, DetalleVentaService.class,
        DireccionAssembler.class, FavoritoAssembler.class, VentaAssembler.class, DetalleVentaAssembler.class,
        CategoriaAssembler.class, ComunaAssembler.class, ComunaService.class,
        ProductoAssembler.class, ProductoService.class, com.shoparmas.gta.assembler.ImagenProductoAssembler.class})
@EnableHypermediaSupport(type = EnableHypermediaSupport.HypermediaType.HAL)
class AutorizacionControllerTest {
    @Autowired private MockMvc mvc;
    @Autowired private JwtEncoder encoder;
    @MockitoBean private DataSource dataSource;
    @MockitoBean private com.shoparmas.gta.service.ImagenProductoService servicioImagenes;
    @MockitoBean private com.shoparmas.gta.service.CompraService compras;
    @MockitoBean private UsuarioRepository usuarios;
    @MockitoBean private ComunaRepository comunas;
    @MockitoBean private RegionRepository regiones;
    @MockitoBean private DireccionRepository direcciones;
    @MockitoBean private FavoritoRepository favoritos;
    @MockitoBean private ProductoRepository productos;
    @MockitoBean private EstadoArmaRepository estadosArma;
    @MockitoBean private ImagenProductoRepository imagenes;
    @MockitoBean private SubcategoriaRepository subcategorias;
    @MockitoBean private VentaRepository ventas;
    @MockitoBean private DetalleVentaRepository detalles;
    @MockitoBean private UsuarioService usuarioService;
    @MockitoBean private EstadoVentaService estadoVentaService;
    @MockitoBean private MetodoEnvioService metodoEnvioService;
    @MockitoBean private CategoriaService categorias;

    private Usuario propietario;
    private String tokenUsuario;
    private String tokenAdmin;
    private String tokenOtraCuenta;

    @DynamicPropertySource
    static void jwtConfig(DynamicPropertyRegistry registry) {
        byte[] clave = new byte[32];
        new SecureRandom().nextBytes(clave);
        registry.add("JWT_SECRET", () -> Base64.getEncoder().encodeToString(clave));
        registry.add("JWT_ISSUER", () -> "shoparmas-test");
        registry.add("JWT_AUDIENCE", () -> "autorizacion-test");
    }

    @BeforeEach
    void identidades() {
        propietario = usuario(21, "Usuario");
        when(usuarios.findWithRolByIdUsuario(21)).thenReturn(Optional.of(propietario));
        when(usuarios.findWithRolByIdUsuario(22)).thenReturn(Optional.of(usuario(22, "Administrador")));
        when(usuarios.findWithRolByIdUsuario(23)).thenReturn(Optional.of(usuario(23, "Usuario")));
        tokenOtraCuenta = token(23, "Usuario");
        tokenUsuario = token(21, "Administrador");
        tokenAdmin = token(22, "Usuario");
    }

    @Test
    void cargaDeImagenExigeAdministrador() throws Exception {
        String ruta = "/api/v1/imagen-producto/archivo";
        mvc.perform(request(HttpMethod.POST, ruta)).andExpect(status().isUnauthorized());
        mvc.perform(autenticada("POST", ruta, tokenUsuario)).andExpect(status().isForbidden());
        verifyNoInteractions(servicioImagenes);
    }

    @Test
    void checkoutExigeJwtYUsaElCompradorAutenticado() throws Exception {
        var ruta = "/compra/cotizacion";
        var json = "{\"idMetodoEnvio\":1,\"productos\":[{\"idProducto\":5,\"cantidad\":1}]}";
        mvc.perform(conJson(peticion("POST", ruta), json)).andExpect(status().isUnauthorized());
        var pedido = new com.shoparmas.gta.DTO.CompraDTO.Pedido(null, 1,
                List.of(new com.shoparmas.gta.DTO.CompraDTO.Linea(5, 1)), null, null);
        var cotizacion = new com.shoparmas.gta.DTO.CompraDTO.Cotizacion(List.of(),
                java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, null, null, "revision");
        when(compras.cotizar(21, pedido)).thenReturn(cotizacion);
        mvc.perform(conJson(autenticada("POST", ruta, tokenUsuario), json))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revisionPrecio").value("revision"));
        verify(compras).cotizar(21, pedido);
        mvc.perform(conJson(autenticada("POST", ruta, tokenUsuario),
                json.replace("\"cantidad\":1", "\"cantidad\":0"))).andExpect(status().isBadRequest());
        mvc.perform(conJson(autenticada("POST", "/venta", tokenUsuario), "{}")).andExpect(status().isForbidden());
    }

    @Test
    void publicacionExigeAdministradorYReportaRevisionObsoleta() throws Exception {
        var ruta = "/producto/publicacion/5";
        var datos = "{\"activo\":false,\"revision\":\"10\"}";
        mvc.perform(conJson(peticion("PUT", ruta), datos)).andExpect(status().isUnauthorized());
        mvc.perform(conJson(autenticada("PUT", ruta, tokenUsuario), datos)).andExpect(status().isForbidden());
        mvc.perform(conJson(autenticada("PUT", ruta, tokenAdmin), datos)).andExpect(status().isConflict());
        mvc.perform(conJson(autenticada("PUT", "/producto/editar-producto/5", tokenAdmin),
                "{\"revision\":\"10\"}")).andExpect(status().isConflict());
        when(productos.cambiarPublicacion(5, false, "10")).thenReturn(1);
        mvc.perform(conJson(autenticada("PUT", ruta, tokenAdmin), datos)).andExpect(status().isNoContent());
    }

    @Test
    void healthEsPublicoYReportaIndisponibilidadDeLaConexionSimulada() throws Exception {
        mvc.perform(request(HttpMethod.GET, "/health"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("DOWN"));
    }

    @Test
    void recursoProtegidoRechazaTokenAusenteOInvalido() throws Exception {
        mvc.perform(peticion("GET", "/direccion/7")).andExpect(status().isUnauthorized());
        mvc.perform(autenticada("GET", "/direccion/7", "token-invalido")).andExpect(status().isUnauthorized());
        verifyNoInteractions(direcciones);
    }

    @Test
    void operacionAdministrativaUsaElRolVigente() throws Exception {
        String cuerpo = """
                {"nombreCategoria":"Prueba","descripcion":"Categoría de prueba"}
                """;
        mvc.perform(conJson(autenticada("POST", "/categoria", tokenUsuario), cuerpo))
                .andExpect(status().isForbidden());
        verifyNoInteractions(categorias);

        var categoria = new CategoriaDTO();
        categoria.setIdCategoria(7);
        categoria.setNombreCategoria("Prueba");
        when(categorias.crearCategoria(any(CategoriaDTO.class))).thenReturn(categoria);
        mvc.perform(conJson(autenticada("POST", "/categoria", tokenAdmin), cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idCategoria").value(7));
        verify(categorias).crearCategoria(any(CategoriaDTO.class));
    }

    @ParameterizedTest
    @CsvSource({
        "GET, /usuario/22",
        "POST, /usuario",
        "PUT, /usuario/editar-usuario/21",
        "DELETE, /usuario/eliminar/22",
        "POST, /rol",
        "PUT, /rol/editar-rol/1",
        "PUT, /cartera/editar-saldo/21",
        "GET, /login/21",
        "GET, /registro/21",
        "PUT, /registro/editar-registro/21",
        "POST, /venta",
        "POST, /ventas",
        "DELETE, /ventas/7",
        "PUT, /venta/editar-venta/7",
        "DELETE, /venta/eliminar/7",
        "POST, /detalle-venta",
        "PUT, /detalle-venta/editar-detalle/8",
        "DELETE, /detalle-venta/eliminar/8",
        "GET, /comuna/1",
        "POST, /catalogo/7",
        "GET, /ruta-nueva"
    })
    void deniegaRutasFueraDeLaLista(String metodo, String ruta) throws Exception {
        mvc.perform(peticion(metodo, ruta)).andExpect(status().isUnauthorized());
        mvc.perform(autenticada(metodo, ruta, tokenUsuario)).andExpect(status().isForbidden());
        mvc.perform(autenticada(metodo, ruta, tokenAdmin)).andExpect(status().isForbidden());
        verifyNoInteractions(ventas, detalles, usuarioService);
    }

    @Test
    void coleccionDireccionesVaciaYPrivada() throws Exception {
        when(direcciones.findAllByUsuario_IdUsuarioOrderByIdDireccionAsc(21)).thenReturn(List.of());

        mvc.perform(autenticada("GET", "/direccion?idUsuario=22", tokenUsuario))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$._links.self.href").value("http://localhost/api/v1/direccion"))
                .andExpect(jsonPath("$._embedded").doesNotExist());
        verify(direcciones).findAllByUsuario_IdUsuarioOrderByIdDireccionAsc(21);
        mvc.perform(peticion("GET", "/direccion")).andExpect(status().isUnauthorized());
        mvc.perform(autenticada("GET", "/direccion", "token-invalido")).andExpect(status().isUnauthorized());
    }

    @Test
    void coleccionDireccionesRestringidaAlPrincipalInclusoParaAdministrador() throws Exception {
        var primera = direccion();
        var segunda = direccion();
        segunda.setIdDireccion(8);
        var admin = direccion();
        admin.setUsuario(usuario(22, "Administrador"));
        admin.setIdDireccion(9);
        var otra = direccion();
        otra.setUsuario(usuario(23, "Usuario"));
        otra.setIdDireccion(10);
        when(direcciones.findAllByUsuario_IdUsuarioOrderByIdDireccionAsc(21)).thenReturn(List.of(primera, segunda));
        when(direcciones.findAllByUsuario_IdUsuarioOrderByIdDireccionAsc(22)).thenReturn(List.of(admin));
        when(direcciones.findAllByUsuario_IdUsuarioOrderByIdDireccionAsc(23)).thenReturn(List.of(otra));

        mvc.perform(autenticada("GET", "/direccion", tokenUsuario))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.direccionDTOList.length()").value(2))
                .andExpect(jsonPath("$._embedded.direccionDTOList[0].idDireccion").value(7))
                .andExpect(jsonPath("$._embedded.direccionDTOList[1].idDireccion").value(8));
        mvc.perform(autenticada("GET", "/direccion?idUsuario=21", tokenOtraCuenta))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.direccionDTOList.length()").value(1))
                .andExpect(jsonPath("$._embedded.direccionDTOList[0].idDireccion").value(10));
        mvc.perform(autenticada("GET", "/direccion?idUsuario=21", tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.direccionDTOList.length()").value(1))
                .andExpect(jsonPath("$._embedded.direccionDTOList[0].idDireccion").value(9));
    }

    @Test
    void direccionRechazaCamposAusentesEnPutYBlancosEnPost() throws Exception {
        when(direcciones.findByIdDireccionAndUsuario_IdUsuario(7, 21)).thenReturn(Optional.of(direccion()));

        mvc.perform(conJson(autenticada("PUT", "/direccion/editar-direccion/7", tokenUsuario), "{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.calle").isString())
                .andExpect(jsonPath("$.campos.numero").isString())
                .andExpect(jsonPath("$.campos.idComuna").doesNotExist());
        mvc.perform(conJson(autenticada("POST", "/direccion", tokenUsuario),
                        "{\"calle\":\" \",\"numero\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.calle").isString())
                .andExpect(jsonPath("$.campos.numero").isString())
                .andExpect(jsonPath("$.campos.idComuna").isString());
    }

    @ParameterizedTest
    @CsvSource({"calle,150", "numero,20", "departamento,50", "codigoPostal,15", "referencia,255"})
    void direccionRechazaCamposQueSuperanElLimite(String campo, int max) throws Exception {
        var datos = new java.util.HashMap<>(java.util.Map.of("calle", "Prueba", "numero", "12B", "idComuna", 3));
        datos.put(campo, "x".repeat(max + 1));
        var contenido = new tools.jackson.databind.json.JsonMapper().writeValueAsString(datos);
        mvc.perform(conJson(autenticada("POST", "/direccion", tokenUsuario), contenido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos." + campo).isString());
        verifyNoInteractions(direcciones);
    }

    @Test
    void catalogoDeComunasAutenticadoYSinEscrituras() throws Exception {
        var region = new Region();
        region.setIdRegion(2);
        var referenciaDePrueba = comuna();
        referenciaDePrueba.setNombreComuna("Referencia de contrato");
        referenciaDePrueba.setRegion(region);
        when(comunas.findAll(Sort.by("nombreComuna", "idComuna"))).thenReturn(List.of(referenciaDePrueba));

        for (String token : List.of(tokenUsuario, tokenAdmin)) {
            mvc.perform(autenticada("GET", "/comuna", token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.self.href").value("http://localhost/api/v1/comuna"))
                    .andExpect(jsonPath("$._embedded.comunaDTOList[0].idComuna").value(3))
                    .andExpect(jsonPath("$._embedded.comunaDTOList[0].nombreComuna").value("Referencia de contrato"))
                    .andExpect(jsonPath("$._embedded.comunaDTOList[0].idRegion").value(2))
                    .andExpect(jsonPath("$._embedded.comunaDTOList[0]._links").doesNotExist());
            mvc.perform(autenticada("POST", "/comuna", token)).andExpect(status().isForbidden());
            mvc.perform(autenticada("PUT", "/comuna/editar-comuna/3", token)).andExpect(status().isForbidden());
            mvc.perform(autenticada("DELETE", "/comuna/eliminar/3", token)).andExpect(status().isForbidden());
        }
        mvc.perform(peticion("GET", "/comuna")).andExpect(status().isUnauthorized());
        mvc.perform(autenticada("GET", "/comuna", "token-invalido")).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void creaDireccionConElPropietarioAutenticado(boolean enviarId) throws Exception {
        var comuna = comuna();
        when(comunas.findById(3)).thenReturn(Optional.of(comuna));
        when(usuarios.getReferenceById(21)).thenReturn(propietario);
        when(direcciones.save(any(Direccion.class))).thenAnswer(invocation -> {
            Direccion direccion = invocation.getArgument(0);
            direccion.setIdDireccion(7);
            return direccion;
        });
        String campos = enviarId ? ",\"idUsuario\":21" : "";
        mvc.perform(conJson(autenticada("POST", "/direccion", tokenUsuario),
                        "{\"idComuna\":3,\"calle\":\"Los Pinos\",\"numero\":\"7\"" + campos + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idUsuario").value(21))
                .andExpect(jsonPath("$.idComuna").value(3))
                .andExpect(jsonPath("$._links.self.href").value("http://localhost/api/v1/direccion/7"))
                .andExpect(header().string("Cache-Control", "no-store"));
        verify(usuarios).getReferenceById(21);
    }

    @ParameterizedTest
    @CsvSource({
        "'{\"idComuna\":3,\"idUsuario\":22}', 403",
        "'{}', 400",
        "'{\"idComuna\":-1}', 400",
        "'{\"idComuna\":999,\"calle\":\"Los Pinos\",\"numero\":\"7\"}', 404"
    })
    void rechazaDireccionConPropietarioAjenoOComunaInvalida(String cuerpo, int codigo) throws Exception {
        mvc.perform(conJson(autenticada("POST", "/direccion", tokenUsuario), cuerpo))
                .andExpect(status().is(codigo));
        verifyNoInteractions(direcciones);
    }

    @Test
    void direccionPropiaSeConsultaYActualizaSinTransferirLaPropiedad() throws Exception {
        var direccion = direccion();
        when(direcciones.findByIdDireccionAndUsuario_IdUsuario(7, 21)).thenReturn(Optional.of(direccion));
        when(direcciones.save(direccion)).thenReturn(direccion);
        direccion.setDepartamento("4A");
        direccion.setCodigoPostal("12345");
        direccion.setReferencia("Frente a la plaza");
        var nuevaComuna = new Comuna();
        nuevaComuna.setIdComuna(4);
        when(comunas.findById(4)).thenReturn(Optional.of(nuevaComuna));

        mvc.perform(autenticada("GET", "/direccion/7", tokenUsuario)).andExpect(status().isOk())
                .andExpect(jsonPath("$.idUsuario").value(21))
                .andExpect(header().string("Cache-Control", "no-store"));
        mvc.perform(conJson(autenticada("PUT", "/direccion/editar-direccion/7", tokenUsuario),
                        "{\"idUsuario\":22,\"idComuna\":4}"))
                .andExpect(status().isForbidden());
        mvc.perform(conJson(autenticada("PUT", "/direccion/editar-direccion/7", tokenUsuario),
                        "{\"idComuna\":4,\"calle\":\"Nueva calle\",\"numero\":\"12B\",\"departamento\":null,\"referencia\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idUsuario").value(21))
                .andExpect(jsonPath("$.idComuna").value(4))
                .andExpect(jsonPath("$.numero").value("12B"))
                .andExpect(jsonPath("$.departamento").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.referencia").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.codigoPostal").value("12345"))
                .andExpect(header().string("Cache-Control", "no-store"));
        mvc.perform(conJson(autenticada("PUT", "/direccion/editar-direccion/7", tokenUsuario),
                        "{\"calle\":\"Nueva calle\",\"numero\":\"12B\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idComuna").value(4))
                .andExpect(jsonPath("$.codigoPostal").value("12345"));
        mvc.perform(autenticada("DELETE", "/direccion/eliminar/7", tokenUsuario))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Cache-Control", "no-store"));
        verify(direcciones).delete(direccion);
    }

    @ParameterizedTest
    @CsvSource({"GET, /direccion/7", "PUT, /direccion/editar-direccion/7", "DELETE, /direccion/eliminar/7"})
    void direccionDeOtraCuentaQuedaOcultaTambienParaAdmin(String metodo, String ruta) throws Exception {
        mvc.perform(conJson(autenticada(metodo, ruta, tokenAdmin), "{\"idComuna\":3}"))
                .andExpect(status().isNotFound());
        mvc.perform(conJson(autenticada(metodo, ruta, tokenOtraCuenta), "{\"idComuna\":3}"))
                .andExpect(status().isNotFound());
        verify(direcciones).findByIdDireccionAndUsuario_IdUsuario(7, 22);
        verify(direcciones).findByIdDireccionAndUsuario_IdUsuario(7, 23);
    }

    @Test
    void favoritosSoloSeListanYManipulanConLaIdentidadPropia() throws Exception {
        var producto = new Producto();
        producto.setIdProducto(5);
        var favorito = new Favorito();
        favorito.setId(new FavoritoID(21, 5));
        when(favoritos.findAllById_IdUsuario(21)).thenReturn(List.of(favorito));
        when(favoritos.findByIdUsuarioAndIdProducto(21, 5)).thenReturn(Optional.of(favorito));
        when(usuarios.getReferenceById(21)).thenReturn(propietario);
        when(productos.findById(5)).thenReturn(Optional.of(producto));
        when(favoritos.save(any(Favorito.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mvc.perform(autenticada("GET", "/favorito", tokenUsuario))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.*[0].idUsuario").value(21));
        mvc.perform(autenticada("GET", "/favorito/usuario/21/producto/5", tokenUsuario))
                .andExpect(status().isOk()).andExpect(jsonPath("$.idUsuario").value(21));
        mvc.perform(conJson(autenticada("POST", "/favorito", tokenUsuario), "{\"idProducto\":5}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.idUsuario").value(21));
        mvc.perform(conJson(autenticada("POST", "/favorito", tokenUsuario),
                        "{\"idProducto\":5,\"idUsuario\":22}"))
                .andExpect(status().isForbidden());
        mvc.perform(autenticada("GET", "/favorito/usuario/22/producto/5", tokenUsuario))
                .andExpect(status().isForbidden());
        mvc.perform(autenticada("DELETE", "/favorito/usuario/21/producto/5", tokenAdmin))
                .andExpect(status().isForbidden());
        mvc.perform(autenticada("DELETE", "/favorito/usuario/22/producto/5", tokenUsuario))
                .andExpect(status().isForbidden());
        mvc.perform(autenticada("DELETE", "/favorito/usuario/21/producto/5", tokenUsuario))
                .andExpect(status().isNoContent());
        verify(favoritos).delete(favorito);
    }

    @Test
    void ventaYDetalleSeRestringenAlPropietarioDeLaVenta() throws Exception {
        var venta = new Venta();
        venta.setIdVenta(7);
        venta.setUsuario(propietario);
        venta.setEstadoVenta(new EstadoVenta());
        venta.setMetodoEnvio(new MetodoEnvio());
        var detalle = new DetalleVenta();
        detalle.setIdDetalleVenta(8);
        detalle.setVenta(venta);
        detalle.setProducto(new Producto());
        when(ventas.findByIdVentaAndUsuario_IdUsuario(7, 21)).thenReturn(Optional.of(venta));
        when(detalles.findByIdDetalleVentaAndVenta_Usuario_IdUsuario(8, 21)).thenReturn(Optional.of(detalle));

        mvc.perform(autenticada("GET", "/venta/7", tokenUsuario))
                .andExpect(status().isOk()).andExpect(jsonPath("$.idUsuario").value(21))
                .andExpect(jsonPath("$._links.eliminar").doesNotExist());
        mvc.perform(autenticada("GET", "/detalle-venta/8", tokenUsuario))
                .andExpect(status().isOk()).andExpect(jsonPath("$.idVenta").value(7));
        mvc.perform(autenticada("GET", "/venta/7", tokenOtraCuenta)).andExpect(status().isNotFound());
        mvc.perform(autenticada("GET", "/detalle-venta/8", tokenOtraCuenta)).andExpect(status().isNotFound());
        mvc.perform(autenticada("GET", "/venta/7", tokenAdmin)).andExpect(status().isNotFound());
        mvc.perform(autenticada("GET", "/detalle-venta/8", tokenAdmin)).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/ventas/mis-compras", "/ventas/7"})
    void historialRequiereJwt(String ruta) throws Exception {
        mvc.perform(peticion("GET", ruta)).andExpect(status().isUnauthorized());
        verifyNoInteractions(ventas, detalles);
    }

    @Test
    void historialListaSoloComprasDelPrincipalEnHal() throws Exception {
        var fecha = LocalDateTime.of(2026, 11, 15, 13, 0);
        when(ventas.listarHistorialPorUsuario(21)).thenReturn(List.of(
                new VentaHistorialDTO(7, fecha, BigDecimal.TEN, BigDecimal.ONE, new BigDecimal("11"), "Pendiente", 2L)));

        mvc.perform(autenticada("GET", "/ventas/mis-compras?idUsuario=22", tokenUsuario))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaTypes.HAL_JSON))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$._links.self.href").value("http://localhost/api/v1/ventas/mis-compras"))
                .andExpect(jsonPath("$._embedded.ventas[0].idVenta").value(7))
                .andExpect(jsonPath("$._embedded.ventas[0].cantidadTotalItems").value(2))
                .andExpect(jsonPath("$._embedded.ventas[0].claveCompra").doesNotExist())
                .andExpect(jsonPath("$._embedded.ventas[0].huellaCompra").doesNotExist())
                .andExpect(jsonPath("$._embedded.ventas[0]._links.self.href").value("http://localhost/api/v1/ventas/7"))
                .andExpect(jsonPath("$._embedded.ventas[0]._links.mis-compras.href")
                        .value("http://localhost/api/v1/ventas/mis-compras"));
        verify(ventas).listarHistorialPorUsuario(21);
    }

    @Test
    void detalleDevuelveHalParaElPropietarioY404ParaOtrasCuentas() throws Exception {
        var venta = Venta.builder().idVenta(7).usuario(propietario)
                .estadoVenta(EstadoVenta.builder().nombreEstado("Pendiente").build())
                .metodoEnvio(MetodoEnvio.builder().idMetodoEnvio(1).nombreMetodo("Retiro").build())
                .huellaCompra("interna").build();
        when(ventas.findByIdVentaAndUsuario_IdUsuario(7, 21)).thenReturn(Optional.of(venta));

        mvc.perform(autenticada("GET", "/ventas/7?idUsuario=22", tokenUsuario))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaTypes.HAL_JSON))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.idVenta").value(7))
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.envio.nombre").value("Retiro"))
                .andExpect(jsonPath("$.huellaCompra").doesNotExist())
                .andExpect(jsonPath("$._links.self.href").value("http://localhost/api/v1/ventas/7"))
                .andExpect(jsonPath("$._links.mis-compras.href").value("http://localhost/api/v1/ventas/mis-compras"));

        mvc.perform(autenticada("GET", "/ventas/7?idUsuario=21", tokenAdmin)).andExpect(status().isNotFound());
        mvc.perform(autenticada("GET", "/ventas/7?idUsuario=21", tokenOtraCuenta)).andExpect(status().isNotFound());
        verify(ventas).findByIdVentaAndUsuario_IdUsuario(7, 22);
        verify(ventas).findByIdVentaAndUsuario_IdUsuario(7, 23);
    }

    private Direccion direccion() {
        var direccion = new Direccion();
        direccion.setIdDireccion(7);
        direccion.setUsuario(propietario);
        direccion.setComuna(comuna());
        return direccion;
    }

    private Comuna comuna() {
        var comuna = new Comuna();
        comuna.setIdComuna(3);
        return comuna;
    }

    private Usuario usuario(int id, String nombreRol) {
        var rol = new Rol();
        rol.setNombreRol(nombreRol);
        var usuario = new Usuario();
        usuario.setIdUsuario(id);
        usuario.setRol(rol);
        usuario.setActivo(true);
        return usuario;
    }

    private String token(int id, String rolEnToken) {
        var ahora = Instant.now();
        var claims = JwtClaimsSet.builder().subject(Integer.toString(id))
                .issuer("shoparmas-test").audience(List.of("autorizacion-test"))
                .issuedAt(ahora).expiresAt(ahora.plusSeconds(120)).claim("rol", rolEnToken).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private MockHttpServletRequestBuilder peticion(String metodo, String ruta) {
        return request(HttpMethod.valueOf(metodo), "/api/v1" + ruta);
    }

    private MockHttpServletRequestBuilder autenticada(String metodo, String ruta, String token) {
        return peticion(metodo, ruta).header("Authorization", "Bearer " + token);
    }

    private MockHttpServletRequestBuilder conJson(MockHttpServletRequestBuilder peticion, String json) {
        return peticion.contentType("application/json").content(json);
    }
}
