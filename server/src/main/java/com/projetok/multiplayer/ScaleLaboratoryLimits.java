package com.projetok.multiplayer;

import com.projetok.domain.network.SessionCapacity;
import java.util.Objects;

/** Parâmetros aprovados para o laboratório; não negociam nem habilitam protocolo. */
record ScaleLaboratoryLimits(SessionCapacity capacity) {
    ScaleLaboratoryLimits { Objects.requireNonNull(capacity); }
    int sessions(){return capacity.plannedPlayers();}
    int negotiations(){return Math.min(sessions(),4);}
    int sockets(){return sessions()+negotiations();}
    long negotiationNanos(){return 2_000_000_000L;}
    long bootstrapNanos(){return 10_000_000_000L;}
    long assemblyNanos(){return 500_000_000L;}
    long visualFreshnessNanos(){return 250_000_000L;}
    long writeNanos(){return 5_000_000_000L;}
    long commandTargetNanos(){return 100_000_000L;}
    int mailboxEntries(){return 8;}
    int commandsPerTick(){return 4;}
    int ledgerEntries(){return 32;}
    int lifecycleSlots(){return 16+sessions();}
}
