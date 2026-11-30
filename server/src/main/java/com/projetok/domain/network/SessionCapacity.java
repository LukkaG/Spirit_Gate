package com.projetok.domain.network;

/**
 * Capacidade planejada no startup, independente dos contratos de rede.
 * A fundação SCALE ainda limita toda admissão ao teto legado de dois.
 */
public record SessionCapacity(int plannedPlayers) {
    public static final int DEFAULT_PLAYERS = 2;
    public static final int MAX_PLANNED_PLAYERS = 50;
    public static final SessionCapacity DEFAULT = new SessionCapacity(DEFAULT_PLAYERS);

    /** Rejeita configurações fora do intervalo antes de reservar recursos de transporte. */
    public SessionCapacity {
        if (plannedPlayers < DEFAULT_PLAYERS || plannedPlayers > MAX_PLANNED_PLAYERS)
            throw new IllegalArgumentException("Capacidade planejada: 2..50");
    }

    /** Teto de execução desta etapa; planejar SCALE não habilita admissão ampliada. */
    public int admittedPlayers() { return DEFAULT_PLAYERS; }

    /** O transporte legado compartilha suas reservas entre negociação e sessão admitida. */
    public int connectionReservations() { return admittedPlayers(); }
}
