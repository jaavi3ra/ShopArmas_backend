package com.shoparmas.gta.testservice;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;
import org.springframework.web.server.ResponseStatusException;

import com.shoparmas.gta.service.ArchivosImagenProducto;

class ArchivosImagenProductoTest {
    @TempDir
    Path ruta;

    @Test
    void validaArchivoAntesDeConvertir() {
        var archivos = new ArchivosImagenProducto(ruta.toString(), DataSize.ofBytes(32));
        assertEquals(400, rechazar(archivos, "image/webp", new byte[0]));
        assertEquals(413, rechazar(archivos, "image/webp", new byte[33]));
        assertEquals(415, rechazar(archivos, "image/png", new byte[25]));
        assertEquals(415, rechazar(archivos, "image/webp", new byte[25]));
    }

    @Test
    void aceptaWebpValidoDesdeBlob() {
        var archivos = new ArchivosImagenProducto(ruta.toString(), DataSize.ofMegabytes(1));
        byte[] webp = java.util.Base64.getDecoder()
                .decode("UklGRiQAAABXRUJQVlA4IBgAAAAwAQCdASoBAAEAAwA0JaQAA3AA/vuUAAA=");
        var archivo = new MockMultipartFile("archivo", "blob", "image/webp", webp);

        assertArrayEquals(webp, archivos.leerWebp(archivo));
    }

    @Test
    void validaGuardaSirveYEliminaBmp() throws Exception {
        var archivos = new ArchivosImagenProducto(ruta.toString(), DataSize.ofMegabytes(1));
        assertThrows(ResponseStatusException.class, () -> archivos.guardarBmp(new byte[60]));
        var bytes = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "bmp", bytes));
        String url = archivos.guardarBmp(bytes.toByteArray());
        String nombre = url.substring(ArchivosImagenProducto.PREFIJO.length());
        assertArrayEquals(bytes.toByteArray(), Files.readAllBytes(ruta.resolve(nombre)));
        assertNotNull(archivos.abrir(nombre));
        assertNull(archivos.abrir("../" + nombre));
        archivos.eliminar("https://example.invalid/" + nombre);
        assertTrue(Files.exists(ruta.resolve(nombre)));
        archivos.eliminar(url);
        assertFalse(Files.exists(ruta.resolve(nombre)));
    }

    private int rechazar(ArchivosImagenProducto archivos, String mime, byte[] bytes) {
        var archivo = new MockMultipartFile("archivo", "prueba.webp", mime, bytes);
        return assertThrows(ResponseStatusException.class, () -> archivos.leerWebp(archivo)).getStatusCode().value();
    }
}
