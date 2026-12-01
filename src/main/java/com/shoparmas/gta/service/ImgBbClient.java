package com.shoparmas.gta.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.URI;
import java.time.Duration;
import java.util.concurrent.TimeoutException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;

import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;

@Component
public class ImgBbClient {
    private static final int MAX_WEBP = 32_000_000;
    private final WebClient cliente;
    private final String clave;
    private final Duration timeout;

    public ImgBbClient(WebClient.Builder builder,
            @Value("${shoparmas.images.imgbb-url:https://api.imgbb.com}") String baseUrl,
            @Value("${shoparmas.images.imgbb-api-key:${IMGBB_API_KEY:}}") String clave,
            @Value("${shoparmas.images.imgbb-timeout:${IMGBB_TIMEOUT:15s}}") Duration timeout) {
        this.cliente = builder.clone().baseUrl(baseUrl)
                .clientConnector(new ReactorClientHttpConnector(HttpClient.create().disableRetry(true)))
                .build();
        this.clave = clave;
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("El timeout de ImgBB debe ser positivo");
        }
        this.timeout = timeout;
    }

    private void comprobarConfiguracion() {
        if (clave.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Almacenamiento de imágenes sin configurar");
        }
    }

    public String subir(byte[] webp) {
        comprobarConfiguracion();
        if (webp.length == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La imagen WEBP está vacía");
        }
        if (webp.length > MAX_WEBP) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "La imagen WEBP supera el límite de almacenamiento");
        }
        var multipart = new MultipartBodyBuilder();
        multipart.part("key", clave);
        multipart.part("image", new ByteArrayResource(webp), MediaType.parseMediaType("image/webp")).filename("imagen.webp");

        Respuesta respuesta = cliente.post().uri("/1/upload")
                .body(BodyInserters.fromMultipartData(multipart.build()))
                .exchangeToMono(http -> http.statusCode().is2xxSuccessful()
                        ? http.bodyToMono(Respuesta.class)
                        : Mono.error(fallo()))
                .timeout(timeout)
                .onErrorMap(TimeoutException.class, error ->
                        new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT, "ImgBB no respondió a tiempo"))
                .onErrorMap(error -> !(error instanceof ResponseStatusException), error -> fallo())
                .block();
        if (respuesta == null || !respuesta.success() || respuesta.data() == null) {
            throw fallo();
        }
        String url = resolverUrl(respuesta.data());
        if (url == null) {
            throw fallo();
        }
        return url;
    }

    private String resolverUrl(Datos datos) {
        if (urlValida(datos.url())) return datos.url();
        if (urlValida(datos.displayUrl())) return datos.displayUrl();
        return null;
    }

    private boolean urlValida(String valor) {
        if (valor == null || valor.length() > 500 || valor.contains(clave)) return false;
        try {
            URI uri = URI.create(valor);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null
                    && uri.getRawUserInfo() == null;
        } catch (IllegalArgumentException error) {
            return false;
        }
    }

    private ResponseStatusException fallo() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "ImgBB no devolvió una imagen válida");
    }

    private record Respuesta(boolean success, Datos data) {}

    private record Datos(String url, @JsonProperty("display_url") String displayUrl) {}
}
