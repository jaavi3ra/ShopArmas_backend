package com.shoparmas.gta.testcontroller;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.config.EnableHypermediaSupport;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.shoparmas.gta.DTO.ProductoDTO;
import com.shoparmas.gta.assembler.CatalogoAssembler;
import com.shoparmas.gta.config.WebClientConfig;
import com.shoparmas.gta.config.SecurityConfig;
import com.shoparmas.gta.security.UsuarioDetailsService;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.DynamicPropertyRegistry;
import java.security.SecureRandom;
import java.util.Base64;
import com.shoparmas.gta.controller.CatalogoController;
import com.shoparmas.gta.service.ProductoService;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CatalogoController.class)
@Import({CatalogoAssembler.class, WebClientConfig.class, SecurityConfig.class})
@EnableHypermediaSupport(type = EnableHypermediaSupport.HypermediaType.HAL)
class CatalogoControllerTest {

    @MockitoBean
    private UsuarioDetailsService identidades;

    @DynamicPropertySource
    static void jwtConfig(DynamicPropertyRegistry registry) {
        byte[] clave = new byte[32];
        new SecureRandom().nextBytes(clave);
        registry.add("JWT_SECRET", () -> Base64.getEncoder().encodeToString(clave));
        registry.add("JWT_ISSUER", () -> "shoparmas-test");
        registry.add("JWT_AUDIENCE", () -> "catalogo-test");
    }

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ProductoService productos;

    @Test
    void listaProductosEnHal() throws Exception {
        ProductoDTO producto = producto();
        when(productos.listarProductosActivos()).thenReturn(List.of(producto));

        mvc.perform(get("/api/v1/catalogo").accept("application/hal+json")
                .header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(jsonPath("$._embedded.productoDTOList[0].idProducto").value(12))
                .andExpect(jsonPath("$._embedded.productoDTOList[0].imagenes[0]").value("https://i.ibb.co/arma.webp"))
                .andExpect(jsonPath("$._links.self.href").exists());

        mvc.perform(get("/api/v1/catalogo").accept("application/json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.productoDTOList[0].imagenes[0]").value("https://i.ibb.co/arma.webp"));
    }

    @Test
    void serializaCatalogoVacio() throws Exception {
        when(productos.listarProductosActivos()).thenReturn(List.of());

        mvc.perform(get("/api/v1/catalogo").accept("application/hal+json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded").doesNotExist())
                .andExpect(jsonPath("$._links.self.href").exists());
    }

    @Test
    void obtieneDetalleHalYDevuelve404SiNoHayProductoActivo() throws Exception {
        when(productos.obtenerProductoActivoPorId(12)).thenReturn(Optional.of(producto()));
        when(productos.obtenerProductoActivoPorId(13)).thenReturn(Optional.empty());

        mvc.perform(get("/api/v1/catalogo/12").accept("application/hal+json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("producto-ejemplo"))
                .andExpect(jsonPath("$.imagenes[0]").value("https://i.ibb.co/arma.webp"))
                .andExpect(jsonPath("$._links.self.href").exists());

        mvc.perform(get("/api/v1/catalogo/13")).andExpect(status().isNotFound());
    }

    @Test
    void rechazaUnOrigenAjenoParaElCatalogo() throws Exception {
        mvc.perform(get("/api/v1/catalogo").header("Origin", "https://example.org"))
                .andExpect(status().isForbidden());
    }

    @Test
    void permiteCorsGlobalYPreflightParaOrigenesPermitidos() throws Exception {
        when(productos.listarProductosActivos()).thenReturn(List.of());

        for (String origen : List.of("https://shop-armas-v2.vercel.app", "http://localhost:5173", "http://localhost:3000")) {
            mvc.perform(get("/api/v1/catalogo").header("Origin", origen))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", origen))
                    .andExpect(header().string("Access-Control-Allow-Credentials", "true"));

            mvc.perform(options("/api/v1/login")
                            .header("Origin", origen)
                            .header("Access-Control-Request-Method", "POST")
                            .header("Access-Control-Request-Headers", "Authorization, Content-Type"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", origen))
                    .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        }
    }

    private ProductoDTO producto() {
        ProductoDTO producto = new ProductoDTO();
        producto.setIdProducto(12);
        producto.setSlug("producto-ejemplo");
        producto.setImagenes(List.of("https://i.ibb.co/arma.webp"));
        return producto;
    }
}
