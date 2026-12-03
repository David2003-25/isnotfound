package com.bastard.isnotfound.service.logistica;

import com.bastard.isnotfound.exception.ReglaNegocioException;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class TransporteValidator {

    public String validarYNormalizar(
            String modalidadTransporte,
            String transportistaRuc,
            String transportistaRazonSocial,
            String placaVehiculo,
            String conductorDni,
            String conductorNombre,
            String conductorLicencia) {

        if (modalidadTransporte == null || modalidadTransporte.isBlank()) {
            throw new ReglaNegocioException("La modalidad de transporte es obligatoria (PUBLICO o PRIVADO)");
        }
        String mod = modalidadTransporte.trim().toUpperCase(Locale.ROOT);
        if ("PUBLICO".equals(mod)) {
            if (isBlank(transportistaRuc) || !transportistaRuc.trim().matches("\\d{11}")) {
                throw new ReglaNegocioException("Para transporte PUBLICO el RUC del transportista (11 dígitos) es obligatorio");
            }
            if (isBlank(transportistaRazonSocial)) {
                throw new ReglaNegocioException("Para transporte PUBLICO la razón social del transportista es obligatoria");
            }
        } else if ("PRIVADO".equals(mod)) {
            if (isBlank(placaVehiculo)) {
                throw new ReglaNegocioException("Para transporte PRIVADO la placa del vehículo es obligatoria");
            }
            if (isBlank(conductorDni) || !conductorDni.trim().matches("\\d{8,15}")) {
                throw new ReglaNegocioException("Para transporte PRIVADO el DNI del conductor es obligatorio");
            }
            if (isBlank(conductorNombre)) {
                throw new ReglaNegocioException("Para transporte PRIVADO el nombre del conductor es obligatorio");
            }
            if (isBlank(conductorLicencia)) {
                throw new ReglaNegocioException("Para transporte PRIVADO la licencia del conductor es obligatoria");
            }
        } else {
            throw new ReglaNegocioException("Modalidad de transporte inválida: " + modalidadTransporte + ". Use PUBLICO o PRIVADO");
        }
        return mod;
    }

    private boolean isBlank(String val) {
        return val == null || val.isBlank();
    }
}
