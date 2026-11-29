package com.dnstore.backend.model.enums;

/** Status de uma etapa do calendário. Nunca é persistido: é calculado pela data. */
public enum EventStatus {
    /** Data anterior a hoje. */
    COMPLETED,
    /** Etapa publicada de data mais próxima a partir de hoje (inclusive). */
    NEXT,
    /** Demais etapas futuras. */
    UPCOMING
}
