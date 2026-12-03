package com.bastard.isnotfound.service.comun;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.bastard.isnotfound.service.tiempo.FechaPeruService;

class FechaPeruServiceTest {

    @Test
    void debeObtenerFechaYHoraDePeru() {

        Clock clock = Clock.fixed(
                Instant.parse("2026-12-02T02:30:00Z"),
                ZoneOffset.UTC
        );

        FechaPeruService service =
                new FechaPeruService(clock);

        assertEquals(
                LocalDateTime.of(2026, 12, 1, 21, 30),
                service.ahora()
        );

        assertEquals(
                LocalDate.of(2026, 12, 1),
                service.hoy()
        );
    }

    @Test
    void debeCambiarDeFechaEnMedianocheDePeru() {

        Clock clock = Clock.fixed(
                Instant.parse("2026-12-02T05:00:00Z"),
                ZoneOffset.UTC
        );

        FechaPeruService service =
                new FechaPeruService(clock);

        assertEquals(
                LocalDateTime.of(2026, 12, 2, 0, 0),
                service.ahora()
        );

        assertEquals(
                LocalDate.of(2026, 12, 2),
                service.hoy()
        );
    }
}