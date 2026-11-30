package com.projetok.multiplayer;

import com.projetok.domain.network.SessionCapacity;
import java.util.concurrent.Semaphore;

/** Reservas locais ao servidor; não altera negociação, identidade ou fila do owner. */
final class ConnectionReservations {
    private final Semaphore available;

    /** Conserva o orçamento combinado legado enquanto H separado aguarda contrato. */
    ConnectionReservations(SessionCapacity capacity) {
        available = new Semaphore(capacity.connectionReservations());
    }

    /** Reserva antes de criar reader; a falta de vaga mantém o fechamento legado. */
    Lease acquire() { return available.tryAcquire() ? new Lease() : null; }

    /** Uma conexão passa de negociação a admitida e libera a reserva exatamente uma vez. */
    final class Lease implements AutoCloseable {
        private Phase phase = Phase.NEGOTIATING;

        /** Lineariza a admissão com o encerramento concorrente do transporte. */
        synchronized boolean admit() {
            if (phase != Phase.NEGOTIATING) return false;
            phase = Phase.ADMITTED;
            return true;
        }

        /** Encerramentos concorrentes ou repetidos não multiplicam vagas. */
        @Override public synchronized void close() {
            if (phase == Phase.CLOSED) return;
            phase = Phase.CLOSED;
            available.release();
        }
    }

    private enum Phase { NEGOTIATING, ADMITTED, CLOSED }
}
