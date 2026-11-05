package com.bastard.isnotfound.service.empresa;

import com.bastard.isnotfound.model.empresa.Serie;
import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.repository.empresa.SerieRepository;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SerieService {

    private final SerieRepository serieRepository;
    private final SucursalRepository sucursalRepository;

    public Serie registrarSerie(
        UUID sucursalId,
        String tipoDocumento,
        String serieTexto,
        Long correlativoInicial
    ) {
        if (serieRepository.existsBySucursalIdAndTipoDocumentoAndSerie(sucursalId, tipoDocumento, serieTexto)) {
            throw new IllegalArgumentException("Ya existe una serie registrada para este tipo de documento y sucursal: " + serieTexto);
        }

        Sucursal sucursal = sucursalRepository.findById(sucursalId)
            .orElseThrow(() -> new IllegalArgumentException("Sucursal no encontrada con ID: " + sucursalId));

        Serie serie = new Serie();
        serie.setSucursal(sucursal);
        serie.setTipoDocumento(tipoDocumento);
        serie.setSerie(serieTexto.toUpperCase().trim());
        serie.setUltimoCorrelativo(correlativoInicial != null && correlativoInicial >= 0 ? correlativoInicial : 0L);
        serie.setEstado(true);

        return serieRepository.save(serie);
    }

    public synchronized Long generarSiguienteCorrelativo(UUID serieId) {
        Serie serie = serieRepository.findById(serieId)
            .orElseThrow(() -> new IllegalArgumentException("Serie no encontrada con ID: " + serieId));

        // RN014: Una serie desactivada no podrá utilizarse para emitir nuevos documentos
        if (Boolean.FALSE.equals(serie.getEstado())) {
            throw new IllegalStateException("La serie " + serie.getSerie() + " se encuentra inactiva.");
        }

        // RN013: Los correlativos se asignan automáticamente y no pueden reutilizarse
        long nuevoCorrelativo = serie.getUltimoCorrelativo() + 1;
        serie.setUltimoCorrelativo(nuevoCorrelativo);
        serieRepository.save(serie);
        return nuevoCorrelativo;
    }

    public void desactivarSerie(UUID serieId) {
        Serie serie = serieRepository.findById(serieId)
            .orElseThrow(() -> new IllegalArgumentException("Serie no encontrada con ID: " + serieId));
        serie.setEstado(false);
        serieRepository.save(serie);
    }

    public void reactivarSerie(UUID serieId) {
        Serie serie = serieRepository.findById(serieId)
            .orElseThrow(() -> new IllegalArgumentException("Serie no encontrada con ID: " + serieId));
        serie.setEstado(true);
        serieRepository.save(serie);
    }

    public Serie obtenerPorId(UUID serieId) {
        return serieRepository.findById(serieId)
            .orElseThrow(() -> new IllegalArgumentException("Serie no encontrada con ID: " + serieId));
    }

    public List<Serie> listarPorSucursal(UUID sucursalId) {
        return serieRepository.findBySucursalId(sucursalId);
    }

    public List<Serie> listarActivasPorTipo(UUID sucursalId, String tipoDocumento) {
        return serieRepository.findBySucursalIdAndTipoDocumentoAndEstadoTrue(sucursalId, tipoDocumento);
    }
}

