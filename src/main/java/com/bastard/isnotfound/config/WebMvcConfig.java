package com.bastard.isnotfound.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

@Configuration
@ConditionalOnProperty(name = "app.storage.type", havingValue = "local", matchIfMissing = true)
public class WebMvcConfig implements WebMvcConfigurer {

    @Value("${app.storage.local.path:../storage}")
    private String storagePath;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path root = Paths.get(storagePath).toAbsolutePath().normalize();
        String productosUri = ensureTrailingSlash(root.resolve("productos").normalize().toUri().toString());
        String logoUri = ensureTrailingSlash(root.resolve("logo").normalize().toUri().toString());

        registry.addResourceHandler("/storage/productos/**")
                .addResourceLocations(productosUri);
        registry.addResourceHandler("/storage/logo/**")
                .addResourceLocations(logoUri);
    }

    private String ensureTrailingSlash(String uri) {
        return uri.endsWith("/") ? uri : uri + "/";
    }
}
