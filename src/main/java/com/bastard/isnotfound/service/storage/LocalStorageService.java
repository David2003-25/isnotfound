package com.bastard.isnotfound.service.storage;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;

@Slf4j
@Service
@ConditionalOnProperty(name = "app.storage.type", havingValue = "local", matchIfMissing = true)
public class LocalStorageService implements StorageService {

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
        var imagen = ValidadorImagen.validar(archivo, subdirectorio);

        Path tempFile = null;
        try {
            Path destinoDir = this.rootLocation.resolve(imagen.subdirectorio()).normalize();
            if (!destinoDir.startsWith(this.rootLocation) || Files.isSymbolicLink(destinoDir)) {
                throw new SecurityException("Ruta de destino inválida");
            }
            Files.createDirectories(destinoDir);

            Path archivoDestino = destinoDir.resolve(imagen.nombre()).normalize();
            if (!archivoDestino.startsWith(destinoDir)) {
                throw new SecurityException("Intento de path traversal detectado");
            }

            tempFile = Files.createTempFile(destinoDir, "upload-", ".tmp");
            Files.write(tempFile, imagen.bytes());
            Files.move(tempFile, archivoDestino, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            tempFile = null;

            return imagen.clave();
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
        if (slash <= 0 || !ValidadorImagen.SUBDIRECTORIOS_PERMITIDOS.contains(limpia.substring(0, slash))) {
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
