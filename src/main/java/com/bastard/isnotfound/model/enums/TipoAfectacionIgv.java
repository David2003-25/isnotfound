package com.bastard.isnotfound.model.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum TipoAfectacionIgv {

    GRAVADO("10"), 
    EXONERADO("20"),
    INAFECTO("30");

    private final String codigoSunat;
}
