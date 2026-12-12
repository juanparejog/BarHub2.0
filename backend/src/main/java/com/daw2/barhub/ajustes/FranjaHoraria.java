package com.daw2.barhub.ajustes;

/**
 * Una franja del horario de pedidos, con la hora de Madrid en HH:mm: de 13:00 a 16:00. Si «hasta» es
 * anterior a «desde» (o 00:00), la franja acaba al dia siguiente: de 20:00 a 01:00.
 */
public record FranjaHoraria(String desde, String hasta) {
}
