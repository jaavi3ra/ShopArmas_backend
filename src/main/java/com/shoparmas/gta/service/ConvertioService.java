package com.shoparmas.gta.service;

import java.time.Duration;
import java.util.Base64;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ConvertioService {
    static final int MAX_BMP = 32 * 1024 * 1024;
    private final WebClient cliente;
    private final String clave;
    private final Duration espera;
    private final Duration intervalo;

    public ConvertioService(WebClient.Builder builder,
            @Value("${shoparmas.images.convertio-url:https://api.convertio.co}") String url,
            @Value("${CONVERTIO_API_KEY:}") String clave,
            @Value("${CONVERTIO_TIMEOUT:30s}") Duration espera,
            @Value("${CONVERTIO_POLL_INTERVAL:1s}") Duration intervalo) {
        this.cliente = builder.clone().baseUrl(url)
                .codecs(c -> c.defaultCodecs().maxInMemorySize(MAX_BMP * 4 / 3 + 4096)).build();
        this.clave = clave;
        if (espera.isZero() || espera.isNegative() || intervalo.toMillis() < 1) {
            throw new IllegalArgumentException("Los tiempos de Convertio deben ser positivos");
        }
        this.espera = espera;
        this.intervalo = intervalo;
    }

    public void comprobarConfiguracion() {
        if (clave.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Conversión de imágenes sin configurar");
        }
    }

    public byte[] convertir(byte[] webp) {
        comprobarConfiguracion();
        long limite = System.nanoTime() + espera.toNanos();
        Map<?, ?> inicio = respuesta(cliente.post().uri("/convert").contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("apikey", clave, "input", "upload", "outputformat", "bmp")), limite);
        if (!(inicio.get("id") instanceof String id) || !id.matches("[a-zA-Z0-9_-]{1,128}")) {
            throw fallo();
        }
        respuesta(cliente.put().uri("/convert/{id}/image.webp", id)
                .contentType(MediaType.APPLICATION_OCTET_STREAM).bodyValue(webp), limite);
        while (true) {
            Object estado = respuesta(cliente.get().uri("/convert/{id}/status", id), limite).get("step");
            if ("finish".equals(estado)) break;
            if (!"wait".equals(estado) && !"convert".equals(estado) && !"upload".equals(estado)) throw fallo();
            try {
                Thread.sleep(Math.min(intervalo.toMillis(), restante(limite).toMillis()));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw fallo();
            }
        }
        Object contenido = respuesta(cliente.get().uri("/convert/{id}/dl", id), limite).get("content");
        if (!(contenido instanceof String base64) || base64.length() > (MAX_BMP + 2) / 3 * 4) throw fallo();
        try {
            return Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            throw fallo();
        }
    }

    private Map<?, ?> respuesta(WebClient.RequestHeadersSpec<?> solicitud, long limite) {
        Duration restante = restante(limite);
        Map<?, ?> cuerpo;
        try {
            cuerpo = solicitud.retrieve().bodyToMono(Map.class).block(restante);
        } catch (RuntimeException e) {
            if (System.nanoTime() >= limite || e.getCause() instanceof java.util.concurrent.TimeoutException) {
                throw timeout();
            }
            throw fallo();
        }
        if (cuerpo == null || !"ok".equals(cuerpo.get("status")) || !(cuerpo.get("data") instanceof Map<?, ?> data)) {
            throw fallo();
        }
        return data;
    }

    private Duration restante(long limite) {
        long nanos = limite - System.nanoTime();
        if (nanos <= 0) throw timeout();
        return Duration.ofNanos(nanos);
    }

    private ResponseStatusException timeout() {
        return new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT, "La conversión excedió el tiempo permitido");
    }

    private ResponseStatusException fallo() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "El proveedor no pudo convertir la imagen");
    }
}
