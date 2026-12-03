package com.bastard.isnotfound.service.storage;

import com.bastard.isnotfound.config.S3StorageConfig;
import com.bastard.isnotfound.config.WebMvcConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.test.context.support.TestPropertySourceUtils;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class S3StorageConfigTest {

    @TempDir
    Path almacenamientoLocal;

    private ApplicationContextRunner contextoStorage() {
        return new ApplicationContextRunner()
                .withInitializer(contexto -> TestPropertySourceUtils.addPropertiesFilesToEnvironment(
                        contexto, "classpath:/application.properties"))
                .withUserConfiguration(LocalStorageService.class, S3StorageService.class,
                        S3StorageConfig.class, WebMvcConfig.class)
                .withPropertyValues("STORAGE_LOCAL_PATH=" + almacenamientoLocal);
    }

    @Test
    void seleccionaLocalSinConfigurarS3() {
        contextoStorage().run(contexto -> {
            assertThat(contexto).hasSingleBean(StorageService.class)
                    .hasSingleBean(LocalStorageService.class)
                    .hasSingleBean(WebMvcConfig.class)
                    .doesNotHaveBean(S3Client.class)
                    .doesNotHaveBean(S3Presigner.class);
        });
    }

    @Test
    void seleccionaS3PorConfiguracionExterna() {
        contextoStorage().withPropertyValues("STORAGE_TYPE=s3",
                        "STORAGE_S3_BUCKET=isnotfound-test", "STORAGE_S3_REGION=us-east-2")
                .run(contexto -> {
                    assertThat(contexto).hasSingleBean(StorageService.class)
                            .hasSingleBean(S3StorageService.class)
                            .hasSingleBean(S3Client.class)
                            .hasSingleBean(S3Presigner.class)
                            .doesNotHaveBean(WebMvcConfig.class);
                    assertThat(contexto.getBean(S3Client.class).serviceClientConfiguration().region())
                            .isEqualTo(Region.US_EAST_2);
                });
    }
}
