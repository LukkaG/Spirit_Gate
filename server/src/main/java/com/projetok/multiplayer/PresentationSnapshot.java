package com.projetok.multiplayer;

import com.projetok.rpg.RpgSkillEngine.ExecutionTransition;
import java.util.List;
import java.util.UUID;

/**
 * Corte interno imutável de G/K/P, capturado pelo owner. Não é mensagem wire nem recibo de entrega.
 * FULL informa completude da captura; exposição exige reserva separada antes de enqueue/claim.
 */
public record PresentationSnapshot(UUID authority, long context, long cut, long globalTick,
        long frontier, String hash, String region, boolean frozen, Coverage coverage, Reason reason,
        GameplayProtocol.State gameplay, SkillProtocol.State skills, List<Participant> roster,
        List<OrderedTransition> active, List<OrderedTransition> terminals) {
    /** Falha e reconciliação pendente nunca certificam ausência de execução. */
    public enum Coverage { FULL, DEGRADED, UNAVAILABLE }
    /** Motivos públicos finitos, sem detalhes de exceção ou dados privados. */
    public enum Reason { NONE, ENGINE_FAILED, RECONCILIATION, PRESSURE, IDENTITY_EXHAUSTED, LEDGER }
    /** Identidade física de participante do mesmo corte; não é identidade persistente. */
    public record Participant(int id, long generation) { }
    /** Fronteira da autoridade ordena fatos entre participantes; versão local continua no fato. */
    public record OrderedTransition(ExecutionTransition execution, long frontier) { }
    /** Coleções não compartilham o armazenamento mutável do owner. */
    public PresentationSnapshot {
        roster = List.copyOf(roster);
        active = List.copyOf(active);
        terminals = List.copyOf(terminals);
    }
    /** UNAVAILABLE é resultado interno sem identidade de corte (zero), nunca um lote wire. */
    public boolean publishable(){return coverage!=Coverage.UNAVAILABLE&&cut>0;}
}
