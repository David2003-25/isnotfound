package com.bastard.isnotfound.service.storage;

import com.bastard.isnotfound.exception.ReglaNegocioException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class S3StorageServiceTest {

    private static final String BUCKET = "isnotfound-test";

    private final S3Client cliente = mock(S3Client.class);
    private final S3Presigner firmador = mock(S3Presigner.class);
    private final StorageService storage = new S3StorageService(cliente, firmador, BUCKET);

    @Test
    void guardaUnaImagenValidaConClaveRelativaYTipoMime() throws Exception {
        var imagen = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        var salida = new ByteArrayOutputStream();
        ImageIO.write(imagen, "jpeg", salida);
        byte[] bytes = salida.toByteArray();
        var archivo = new MockMultipartFile("foto", "foto.jpeg", "image/jpeg", bytes);

        String clave = storage.guardarArchivo(archivo, "productos");

        var solicitud = ArgumentCaptor.forClass(PutObjectRequest.class);
        var contenido = ArgumentCaptor.forClass(RequestBody.class);
        verify(cliente).putObject(solicitud.capture(), contenido.capture());
        assertThat(clave).matches("productos/[0-9a-f-]{36}\\.jpg");
        assertThat(solicitud.getValue().bucket()).isEqualTo(BUCKET);
        assertThat(solicitud.getValue().key()).isEqualTo(clave);
        assertThat(solicitud.getValue().contentType()).isEqualTo("image/jpeg");
        assertThat(solicitud.getValue().acl()).isNull();
        try (var enviado = contenido.getValue().contentStreamProvider().newStream()) {
            assertThat(enviado.readAllBytes()).isEqualTo(bytes);
        }
    }

    @Test
    void noEnviaUnaImagenConContenidoInvalido() {
        var archivo = new MockMultipartFile("logo", "logo.png", "image/png", new byte[16]);

        assertThatThrownBy(() -> storage.guardarArchivo(archivo, "logo"))
                .isInstanceOf(ReglaNegocioException.class);
        verifyNoInteractions(cliente, firmador);
    }

    @Test
    void firmaLaLecturaConLaClaveOriginalYVigenciaLimitada() throws Exception {
        String clave = "logo/imagen.png";
        String url = "https://example.test/" + clave + "?X-Amz-Signature=firma";
        var resultado = mock(PresignedGetObjectRequest.class);
        when(resultado.url()).thenReturn(URI.create(url).toURL());
        when(firmador.presignGetObject(any(GetObjectPresignRequest.class))).thenReturn(resultado);

        assertThat(storage.urlPublica(clave)).isEqualTo(url);
        assertThat(storage.urlPublica(null)).isNull();

        var solicitud = ArgumentCaptor.forClass(GetObjectPresignRequest.class);
        verify(firmador).presignGetObject(solicitud.capture());
        assertThat(solicitud.getValue().getObjectRequest().bucket()).isEqualTo(BUCKET);
        assertThat(solicitud.getValue().getObjectRequest().key()).isEqualTo(clave);
        assertThat(solicitud.getValue().signatureDuration()).isEqualTo(Duration.ofMinutes(15));
        verifyNoInteractions(cliente);
    }

    @Test
    void limitaElBorradoAImagenesYConservaLaLimpiezaDeMejorEsfuerzo() {
        String clave = "productos/imagen.webp";
        var solicitud = DeleteObjectRequest.builder().bucket(BUCKET).key(clave).build();
        when(cliente.deleteObject(solicitud)).thenThrow(S3Exception.builder().statusCode(403).build());

        assertThatCode(() -> storage.eliminarArchivo(clave)).doesNotThrowAnyException();
        storage.eliminarArchivo("productos/../otro/imagen.webp");
        storage.eliminarArchivo("otro/imagen.webp");
        storage.eliminarArchivo("productos/registro.txt");
        storage.eliminarArchivo("https://example.test/" + clave);

        verify(cliente).deleteObject(solicitud);
        verifyNoMoreInteractions(cliente);
    }
}
