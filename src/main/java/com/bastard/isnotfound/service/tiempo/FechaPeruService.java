package com.bastard.isnotfound.service.tiempo;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.springframework.stereotype.Service;

@Service
public class FechaPeruService {

    private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");

    private final Clock clock;

    public FechaPeruService() {
        this(Clock.systemUTC());
    }

    public FechaPeruService(Clock clock) {
        this.clock = clock.withZone(ZONA_PERU);
    }

    public LocalDateTime ahora() {
        return LocalDateTime.now(clock);
    }

    public LocalDate hoy() {
        return LocalDate.now(clock);
    }
}
