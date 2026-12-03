package com.bastard.isnotfound.service.storage;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.time.Duration;

@Slf4j
@Service
@ConditionalOnProperty(name = "app.storage.type", havingValue = "s3")
public class S3StorageService implements StorageService {

    private static final Duration VIGENCIA_URL = Duration.ofMinutes(15);

    private final S3Client cliente;
    private final S3Presigner firmador;
    private final String bucket;

    public S3StorageService(S3Client cliente, S3Presigner firmador,
                            @Value("${app.storage.s3.bucket}") String bucket) {
        Assert.hasText(bucket, "STORAGE_S3_BUCKET es obligatorio para el almacenamiento S3");
        this.cliente = cliente;
        this.firmador = firmador;
        this.bucket = bucket;
    }

    @Override
    public String guardarArchivo(MultipartFile archivo, String subdirectorio) {
        var imagen = ValidadorImagen.validar(archivo, subdirectorio);
        String clave = imagen.clave();
        PutObjectRequest solicitud = PutObjectRequest.builder()
                .bucket(bucket)
                .key(clave)
                .contentType(imagen.mime())
                .build();
        try {
            cliente.putObject(solicitud, RequestBody.fromBytes(imagen.bytes()));
            return clave;
        } catch (SdkException e) {
            log.error("Error al almacenar la imagen {} en S3", clave, e);
            throw new IllegalStateException("Error al almacenar el archivo", e);
        }
    }

    @Override
    public void eliminarArchivo(String claveRelativa) {
        if (claveRelativa == null || claveRelativa.isBlank()) {
            return;
        }
        String clave = claveRelativa.trim();
        if (!ValidadorImagen.esClaveImagen(clave)) {
            return;
        }
        try {
            cliente.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(clave).build());
        } catch (SdkException e) {
            log.warn("No se pudo eliminar la imagen {} de S3: {}", clave, e.getMessage());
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
        String clave = claveRelativa.startsWith("/") ? claveRelativa.substring(1) : claveRelativa;
        if (!ValidadorImagen.esClaveImagen(clave)) {
            return null;
        }
        GetObjectPresignRequest solicitud = GetObjectPresignRequest.builder()
                .signatureDuration(VIGENCIA_URL)
                .getObjectRequest(objeto -> objeto.bucket(bucket).key(clave))
                .build();
        return firmador.presignGetObject(solicitud).url().toExternalForm();
    }
}
