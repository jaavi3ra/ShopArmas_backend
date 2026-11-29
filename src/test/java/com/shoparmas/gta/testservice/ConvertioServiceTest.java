package com.shoparmas.gta.testservice;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import com.shoparmas.gta.service.ConvertioService;

class ConvertioServiceTest {
    @Test
    void rechazaConfiguracionSinClave() {
        var servicio = servicio("", ruta -> fail("No debe contactar al proveedor"));
        assertStatus(503, servicio);
    }

    @Test
    void traduceElRechazoDeCredencialesSinExponerElCuerpo() {
        var servicio = servicio("simulada", ruta -> Mono.just(ClientResponse.create(HttpStatus.UNAUTHORIZED).build()));
        assertStatus(502, servicio);
    }

    @Test
    void limitaUnaSolicitudQueNoResponde() {
        assertStatus(504, servicio("simulada", ruta -> Mono.never()));
    }

    @Test
    void rechazaRespuestaConEstadoDeError() {
        var servicio = servicio("simulada", ruta -> Mono.just(ClientResponse.create(HttpStatus.OK)
                .header("Content-Type", "application/json").body("{\"status\":\"error\",\"code\":422}").build()));
        assertStatus(502, servicio);
    }

    private ConvertioService servicio(String clave, Function<String, Mono<ClientResponse>> respuesta) {
        var builder = WebClient.builder().exchangeFunction(peticion -> respuesta.apply(peticion.url().getPath()));
        return new ConvertioService(builder, "http://127.0.0.1", clave, Duration.ofSeconds(1), Duration.ofMillis(10));
    }

    private void assertStatus(int codigo, ConvertioService servicio) {
        var fallo = assertThrows(ResponseStatusException.class, () -> servicio.convertir(new byte[0]));
        assertEquals(codigo, fallo.getStatusCode().value());
    }
}
