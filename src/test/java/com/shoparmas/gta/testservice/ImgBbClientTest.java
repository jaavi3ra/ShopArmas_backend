package com.shoparmas.gta.testservice;

import static org.junit.jupiter.api.Assertions.*;

import com.shoparmas.gta.service.ImgBbClient;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;

class ImgBbClientTest {
    private static final String CLAVE = "clave-sintetica";
    private static final byte[] WEBP = { 'R', 'I', 'F', 'F', 4, 0, 0, 0, 'W', 'E', 'B', 'P' };
    private HttpServer servidor;
    private final AtomicReference<String> solicitud = new AtomicReference<>();

    @BeforeEach
    void iniciar() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.start();
    }

    @AfterEach
    void cerrar() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    void enviaMultipartYRecuperaLaUrlDirecta() {
        responder(200, """
                {"success":true,"data":{"url":"https://i.ibb.co/prueba.webp","delete_url":"https://ibb.co/privado"}}
                """);
        assertEquals("https://i.ibb.co/prueba.webp", cliente(CLAVE, Duration.ofSeconds(5)).subir(WEBP));
        assertTrue(solicitud.get().startsWith("POST /1/upload multipart/form-data;"));
        assertTrue(solicitud.get().contains("name=\"key\""));
        assertTrue(solicitud.get().contains(CLAVE));
        assertTrue(solicitud.get().contains("name=\"image\"; filename=\"imagen.webp\""));
        assertTrue(solicitud.get().contains("Content-Type: image/webp"));
        assertTrue(solicitud.get().contains(new String(WEBP, StandardCharsets.ISO_8859_1)));
    }

    @Test
    void extraeDisplayUrlCuandoUrlPrincipalNoViene() {
        responder(200, """
                {"success":true,"data":{"display_url":"https://i.ibb.co/display.webp"}}
                """);
        assertEquals("https://i.ibb.co/display.webp", cliente(CLAVE, Duration.ofSeconds(5)).subir(WEBP));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            400 | {"error":"clave-sintetica"}
            200 | json invalido
            200 | {"success":true,"data":{}}
            200 | {"success":true,"data":{"url":"http://i.ibb.co/prueba.webp"}}
            200 | {"success":true,"data":{"url":"https://usuario@i.ibb.co/prueba.webp"}}
            200 | {"success":true,"data":{"url":"https://i.ibb.co/clave-sintetica"}}
            200 | {"success":false,"data":{"url":"https://i.ibb.co/prueba.webp"}}
            """)
    void rechazaRespuestasInvalidasSinExponerLaClave(int estado, String cuerpo) {
        responder(estado, cuerpo);
        var error = assertThrows(ResponseStatusException.class, () -> cliente(CLAVE, Duration.ofSeconds(5)).subir(WEBP));
        assertEquals(HttpStatus.BAD_GATEWAY, error.getStatusCode());
        assertFalse(error.toString().contains(CLAVE));
        assertNull(error.getCause());
    }

    @Test
    void cortaUnaRespuestaQueNoLlegaATiempo() {
        servidor.createContext("/1/upload", intercambio -> {
            try (intercambio) {
                Thread.sleep(500);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
            }
        });
        var error = assertThrows(ResponseStatusException.class, () ->
                cliente(CLAVE, Duration.ofMillis(100)).subir(WEBP));
        assertEquals(HttpStatus.GATEWAY_TIMEOUT, error.getStatusCode());
    }

    @Test
    void manejaUnaConexionRechazadaSinExponerLaClave() {
        var cliente = cliente(CLAVE, Duration.ofSeconds(5));
        servidor.stop(0);
        servidor = null;

        var error = assertThrows(ResponseStatusException.class, () -> cliente.subir(WEBP));
        assertEquals(HttpStatus.BAD_GATEWAY, error.getStatusCode());
        assertFalse(error.toString().contains(CLAVE));
        assertNull(error.getCause());
    }

    @Test
    void exigeClaveYLimitaElTamanoAntesDeEnviar() {
        responder(200, "{}");
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, assertThrows(ResponseStatusException.class, () ->
                cliente("", Duration.ofSeconds(5)).subir(WEBP)).getStatusCode());
        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, assertThrows(ResponseStatusException.class, () ->
                cliente(CLAVE, Duration.ofSeconds(5)).subir(new byte[32_000_001])).getStatusCode());
        assertNull(solicitud.get());
    }

    private ImgBbClient cliente(String clave, Duration timeout) {
        return new ImgBbClient(WebClient.builder(),
                "http://127.0.0.1:" + servidor.getAddress().getPort(), clave, timeout);
    }

    private void responder(int estado, String cuerpo) {
        servidor.createContext("/1/upload", intercambio -> {
            try (intercambio) {
                solicitud.set(intercambio.getRequestMethod() + " " + intercambio.getRequestURI() + " "
                        + intercambio.getRequestHeaders().getFirst("Content-Type") + " "
                        + new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1));
                byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
                intercambio.getResponseHeaders().set("Content-Type", "application/json");
                intercambio.sendResponseHeaders(estado, bytes.length);
                intercambio.getResponseBody().write(bytes);
            }
        });
    }
}
