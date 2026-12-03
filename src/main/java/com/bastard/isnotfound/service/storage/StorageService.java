package com.bastard.isnotfound.service.storage;

import org.springframework.web.multipart.MultipartFile;

public interface StorageService {
    String guardarArchivo(MultipartFile archivo, String subdirectorio);

    void eliminarArchivo(String claveRelativa);

    String urlPublica(String claveRelativa);
}
