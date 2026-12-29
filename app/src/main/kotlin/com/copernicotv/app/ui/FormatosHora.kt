package com.copernicotv.app.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Locale neutral en español para fechas y horas de la interfaz (S11). */
internal val LOCALE_ES: Locale = Locale.forLanguageTag("es")

/** Hora corta local en español; la zona se expone para pruebas deterministas. */
internal fun horaLocalEn(
    instante: Instant,
    zona: ZoneId,
): String =
    DateTimeFormatter
        .ofLocalizedTime(FormatStyle.SHORT)
        .withLocale(LOCALE_ES)
        .withZone(zona)
        .format(instante)

internal fun horaLocal(instante: Instant): String = horaLocalEn(instante, ZoneId.systemDefault())

internal fun rangoLocal(
    inicio: Instant,
    fin: Instant,
): String = "${horaLocal(inicio)}–${horaLocal(fin)}"

internal fun fechaHoraLocalEn(
    instante: Instant,
    zona: ZoneId,
): String =
    DateTimeFormatter
        .ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(LOCALE_ES)
        .withZone(zona)
        .format(instante)

internal fun fechaHoraLocal(instante: Instant): String = fechaHoraLocalEn(instante, ZoneId.systemDefault())

internal fun fechaDiaLocal(dia: LocalDate): String = dia.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(LOCALE_ES))
