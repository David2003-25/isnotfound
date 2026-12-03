package com.bastard.isnotfound.service.storage;

import com.bastard.isnotfound.exception.ReglaNegocioException;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

final class ValidadorImagen {

    static final Set<String> SUBDIRECTORIOS_PERMITIDOS = Set.of("productos", "logo");
    private static final long MAX_BYTES = 5L * 1024L * 1024L;
    private static final int MAX_DIMENSION = 6000;
    private static final Set<String> EXTENSIONES_PERMITIDAS = Set.of(".jpg", ".jpeg", ".png", ".webp");
    private static final Set<String> MIMES_PERMITIDOS = Set.of("image/jpeg", "image/png", "image/webp");
    private static final Pattern NOMBRE_ARCHIVO = Pattern.compile("[\\w-]+");

    private ValidadorImagen() {
    }

    static boolean esClaveImagen(String clave) {
        int separador = clave.indexOf('/');
        int punto = clave.lastIndexOf('.');
        return separador > 0 && punto > separador
                && SUBDIRECTORIOS_PERMITIDOS.contains(clave.substring(0, separador))
                && NOMBRE_ARCHIVO.matcher(clave.substring(separador + 1, punto)).matches()
                && EXTENSIONES_PERMITIDAS.contains(clave.substring(punto));
    }

    static ImagenValidada validar(MultipartFile archivo, String subdirectorio) {
        if (archivo == null || archivo.isEmpty()) {
            throw new ReglaNegocioException("Debe seleccionar una imagen válida");
        }
        if (archivo.getSize() > MAX_BYTES) {
            throw new ReglaNegocioException("La imagen excede el tamaño máximo permitido de 5 MB");
        }
        String contentType = archivo.getContentType();
        if (contentType == null || !MIMES_PERMITIDOS.contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new ReglaNegocioException("Formato de imagen no permitido. Solo JPEG, PNG o WebP");
        }

        String sub = subdirectorio != null ? subdirectorio.trim().toLowerCase(Locale.ROOT) : "";
        if (!SUBDIRECTORIOS_PERMITIDOS.contains(sub)) {
            throw new ReglaNegocioException("Subdirectorio de almacenamiento no permitido");
        }

        String extensionOriginal = "";
        String nombreOriginal = archivo.getOriginalFilename();
        if (nombreOriginal != null && nombreOriginal.contains(".")) {
            extensionOriginal = nombreOriginal.substring(nombreOriginal.lastIndexOf('.')).toLowerCase(Locale.ROOT);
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

        String mime = contentType.toLowerCase(Locale.ROOT);
        String extension = validarContenidoImagen(bytes, mime, extensionOriginal);
        return new ImagenValidada(sub, UUID.randomUUID() + extension, mime, bytes);
    }

    private static String validarContenidoImagen(byte[] bytes, String mime, String ext) {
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

    private static void validarDimensionesImageIO(byte[] bytes) {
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

    record ImagenValidada(String subdirectorio, String nombre, String mime, byte[] bytes) {
        String clave() {
            return subdirectorio + "/" + nombre;
        }
    }
}
