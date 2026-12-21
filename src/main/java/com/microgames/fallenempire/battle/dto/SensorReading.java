package com.microgames.fallenempire.battle.dto;

/**
 * Un botón de los sensores (un modo o una potencia) con lo que da en este grupo: emisión electrónica del grupo
 * (Signatures.electronicEmission; 0 en Pasivo), firma de radar (Signatures.radarSignature, igual en todos) y
 * potencia efectiva (la del sensor × el ajuste, en la escala de 100).
 */
public record SensorReading(String code, String label, String description, int emission, int signature,
                            int power) {
}
