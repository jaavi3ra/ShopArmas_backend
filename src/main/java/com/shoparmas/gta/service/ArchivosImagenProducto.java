package com.shoparmas.gta.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class ArchivosImagenProducto {
    public static final String PREFIJO = "/api/v1/imagen-producto/archivo/";
    private static final Pattern NOMBRE = Pattern.compile("[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}\\.bmp");
    private static final long MAX_PIXELES = 4096L * 4096;

    private final Path directorio;
    private final long maxEntrada;

    public ArchivosImagenProducto(@Value("${IMAGE_STORAGE_PATH:}") String ruta,
            @Value("${IMAGE_MAX_FILE_SIZE:5MB}") DataSize maxEntrada) {
        this.directorio = ruta.isBlank() ? null : Path.of(ruta).toAbsolutePath().normalize();
        this.maxEntrada = maxEntrada.toBytes();
    }

    public byte[] leerWebp(MultipartFile archivo) {
        if (archivo.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selecciona una imagen WEBP");
        if (archivo.getSize() > maxEntrada) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "La imagen supera el tamaño permitido");
        }
        String nombre = archivo.getOriginalFilename();
        boolean nombreValido = nombre != null && (nombre.toLowerCase(Locale.ROOT).endsWith(".webp")
                || "blob".equalsIgnoreCase(nombre));
        if (!nombreValido || !"image/webp".equalsIgnoreCase(archivo.getContentType())) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Se requiere un archivo WEBP");
        }
        try {
            byte[] bytes = archivo.getBytes();
            if (bytes.length < 20 || bytes[0] != 'R' || bytes[1] != 'I' || bytes[2] != 'F' || bytes[3] != 'F'
                    || bytes[8] != 'W' || bytes[9] != 'E' || bytes[10] != 'B' || bytes[11] != 'P'
                    || Integer.toUnsignedLong(java.nio.ByteBuffer.wrap(bytes, 4, 4)
                            .order(java.nio.ByteOrder.LITTLE_ENDIAN).getInt()) + 8 != bytes.length
                    || !imagenValida(bytes, "webp")) {
                throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "El contenido WEBP no es válido");
            }
            return bytes;
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se pudo leer el archivo");
        }
    }

    public String guardarBmp(byte[] bytes) {
        if (bytes.length < 54 || bytes.length > ConvertioService.MAX_BMP || bytes[0] != 'B' || bytes[1] != 'M'
                || !imagenValida(bytes, "bmp")) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "El resultado de la conversión no es un BMP válido");
        }
        comprobarConfiguracion();
        String nombre = UUID.randomUUID() + ".bmp";
        Path temporal = null;
        try {
            Files.createDirectories(directorio);
            temporal = Files.createTempFile(directorio, ".imagen-", ".part");
            Files.write(temporal, bytes);
            Files.move(temporal, directorio.resolve(nombre), StandardCopyOption.ATOMIC_MOVE);
            return PREFIJO + nombre;
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INSUFFICIENT_STORAGE, "No se pudo almacenar la imagen");
        } finally {
            borrar(temporal);
        }
    }

    public void comprobarConfiguracion() {
        if (directorio == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Almacenamiento de imágenes sin configurar");
        }
    }

    public FileSystemResource abrir(String nombre) {
        if (directorio == null || !NOMBRE.matcher(nombre).matches()) return null;
        Path ruta = directorio.resolve(nombre);
        return Files.isRegularFile(ruta, LinkOption.NOFOLLOW_LINKS) ? new FileSystemResource(ruta) : null;
    }

    public void eliminar(String url) {
        if (directorio == null || url == null || !url.startsWith(PREFIJO)) return;
        String nombre = url.substring(PREFIJO.length());
        if (NOMBRE.matcher(nombre).matches()) borrar(directorio.resolve(nombre));
    }

    private void borrar(Path ruta) {
        if (ruta == null) return;
        try {
            Files.deleteIfExists(ruta);
        } catch (IOException e) {
            log.warn("No se pudo limpiar un archivo del almacenamiento de imágenes");
        }
    }

    private boolean imagenValida(byte[] datos, String formato) {
        try (var entrada = new MemoryCacheImageInputStream(new ByteArrayInputStream(datos))) {
            var lectores = ImageIO.getImageReaders(entrada);
            if (!lectores.hasNext()) return false;
            var lector = lectores.next();
            try {
                lector.setInput(entrada, true, true);
                return formato.equalsIgnoreCase(lector.getFormatName())
                        && (long) lector.getWidth(0) * lector.getHeight(0) <= MAX_PIXELES
                        && lector.read(0) != null;
            } finally {
                lector.dispose();
            }
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }
}
