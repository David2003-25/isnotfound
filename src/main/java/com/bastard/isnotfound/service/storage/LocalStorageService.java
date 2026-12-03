package com.bastard.isnotfound.service.storage;

import com.bastard.isnotfound.exception.ReglaNegocioException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@ConditionalOnProperty(name = "app.storage.type", havingValue = "local", matchIfMissing = true)
public class LocalStorageService implements StorageService {

    private static final long MAX_BYTES = 5L * 1024L * 1024L;
    private static final int MAX_DIMENSION = 6000;
    private static final Set<String> SUBDIRECTORIOS_PERMITIDOS = Set.of("productos", "logo");
    private static final Set<String> EXTENSIONES_PERMITIDAS = Set.of(".jpg", ".jpeg", ".png", ".webp");
    private static final Set<String> MIMES_PERMITIDOS = Set.of("image/jpeg", "image/png", "image/webp");

    private final Path rootLocation;
    private final String baseUrl;

    public LocalStorageService(
            @Value("${app.storage.local.path:../storage}") String storagePath,
            @Value("${app.storage.base-url:http://localhost:8080/storage/}") String baseUrl) {
        this.rootLocation = Paths.get(storagePath).toAbsolutePath().normalize();
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";

        try {
            Files.createDirectories(this.rootLocation);
            log.info("Directorio de almacenamiento local inicializado en: {}", this.rootLocation);
        } catch (IOException e) {
            throw new RuntimeException("No se pudo inicializar la carpeta de almacenamiento", e);
        }
    }

    @Override
    public String guardarArchivo(MultipartFile archivo, String subdirectorio) {
        if (archivo == null || archivo.isEmpty()) {
            throw new ReglaNegocioException("Debe seleccionar una imagen válida");
        }
        if (archivo.getSize() > MAX_BYTES) {
            throw new ReglaNegocioException("La imagen excede el tamaño máximo permitido de 5 MB");
        }
        String contentType = archivo.getContentType();
        if (contentType == null || !MIMES_PERMITIDOS.contains(contentType.toLowerCase())) {
            throw new ReglaNegocioException("Formato de imagen no permitido. Solo JPEG, PNG o WebP");
        }

        String sub = subdirectorio != null ? subdirectorio.trim().toLowerCase() : "";
        if (!SUBDIRECTORIOS_PERMITIDOS.contains(sub)) {
            throw new ReglaNegocioException("Subdirectorio de almacenamiento no permitido");
        }

        String extensionOriginal = "";
        String nombreOriginal = archivo.getOriginalFilename();
        if (nombreOriginal != null && nombreOriginal.contains(".")) {
            extensionOriginal = nombreOriginal.substring(nombreOriginal.lastIndexOf(".")).toLowerCase();
        }
        if (!EXTENSIONES_PERMITIDAS.contains(extensionOriginal)) {
            throw new ReglaNegocioException("Extensión de archivo no permitida");
        }

        byte[] bytes;
        try {
            bytes = archivo.getBytes();
        } catch (IOException e) {
            throw new ReglaNegocioException("No se pudo leer el contenido de la imagen");
        }

        String extCanonica = validarContenidoImagen(bytes, contentType.toLowerCase(), extensionOriginal);

        Path tempFile = null;
        try {
            Path destinoDir = this.rootLocation.resolve(sub).normalize();
            if (!destinoDir.startsWith(this.rootLocation) || Files.isSymbolicLink(destinoDir)) {
                throw new SecurityException("Ruta de destino inválida");
            }
            Files.createDirectories(destinoDir);

            String nombreUnico = UUID.randomUUID() + extCanonica;
            Path archivoDestino = destinoDir.resolve(nombreUnico).normalize();
            if (!archivoDestino.startsWith(destinoDir)) {
                throw new SecurityException("Intento de path traversal detectado");
            }

            tempFile = Files.createTempFile(destinoDir, "upload-", ".tmp");
            Files.write(tempFile, bytes);
            Files.move(tempFile, archivoDestino, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            tempFile = null;

            return sub + "/" + nombreUnico;
        } catch (IOException e) {
            log.error("Error al guardar archivo en disco local", e);
            throw new RuntimeException("Error al almacenar el archivo", e);
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                }
            }
        }
    }

    private String validarContenidoImagen(byte[] bytes, String mime, String ext) {
        if (bytes.length < 12) {
            throw new ReglaNegocioException("El archivo no es una imagen válida");
        }
        // Verificar firma real contra MIME/extensión
        boolean esJpeg = (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF;
        boolean esPng = (bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47;
        boolean esWebp = "RIFF".equals(new String(bytes, 0, 4, StandardCharsets.US_ASCII))
                && "WEBP".equals(new String(bytes, 8, 4, StandardCharsets.US_ASCII));

        if ("image/jpeg".equals(mime) && esJpeg && (".jpg".equals(ext) || ".jpeg".equals(ext))) {
            validarDimensionesImageIO(bytes);
            return ".jpg";
        }
        if ("image/png".equals(mime) && esPng && ".png".equals(ext)) {
            validarDimensionesImageIO(bytes);
            return ".png";
        }
        if ("image/webp".equals(mime) && esWebp && ".webp".equals(ext)) {
            return ".webp";
        }
        throw new ReglaNegocioException("El contenido binario no coincide con el tipo/extensión de imagen declarado");
    }

    private void validarDimensionesImageIO(byte[] bytes) {
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
            if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) {
                throw new ReglaNegocioException("La imagen está corrupta o no es decodificable");
            }
            if (img.getWidth() > MAX_DIMENSION || img.getHeight() > MAX_DIMENSION) {
                throw new ReglaNegocioException("Las dimensiones de la imagen exceden el máximo permitido (" + MAX_DIMENSION + "px)");
            }
        } catch (IOException e) {
            throw new ReglaNegocioException("No se pudo decodificar la imagen");
        }
    }

    @Override
    public void eliminarArchivo(String claveRelativa) {
        if (claveRelativa == null || claveRelativa.isBlank()) {
            return;
        }
        String limpia = claveRelativa.trim();
        if (limpia.startsWith("http://") || limpia.startsWith("https://") || limpia.startsWith("/") || limpia.contains("..")) {
            log.warn("Clave relativa inválida rechazada al eliminar: {}", limpia);
            return;
        }
        int slash = limpia.indexOf('/');
        if (slash <= 0 || !SUBDIRECTORIOS_PERMITIDOS.contains(limpia.substring(0, slash))) {
            log.warn("Subdirectorio no autorizado al eliminar: {}", limpia);
            return;
        }
        try {
            Path archivo = this.rootLocation.resolve(limpia).normalize();
            if (archivo.startsWith(this.rootLocation) && Files.isRegularFile(archivo, LinkOption.NOFOLLOW_LINKS)) {
                Files.deleteIfExists(archivo);
            }
        } catch (IOException e) {
            log.warn("No se pudo eliminar el archivo antiguo {}: {}", claveRelativa, e.getMessage());
        }
    }

    @Override
    public String urlPublica(String claveRelativa) {
        if (claveRelativa == null || claveRelativa.isBlank()) {
            return null;
        }
        if (claveRelativa.startsWith("http://") || claveRelativa.startsWith("https://")) {
            return claveRelativa;
        }
        String limpia = claveRelativa.startsWith("/") ? claveRelativa.substring(1) : claveRelativa;
        return this.baseUrl + limpia;
    }
}
