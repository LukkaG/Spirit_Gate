package com.projetok.multiplayer;

import java.util.List;
import java.util.Map;

/** Fronteira da sess?o consumida pela interface gr?fica. */
public interface ClientSession extends AutoCloseable {
    /** Captura publicada para consumo durante uma atualiza??o gr?fica. */
    View view();

    /** Assina notifica??es coalescidas na EDT. O retorno cancela a assinatura. */
    Runnable subscribe(Runnable listener);

    /** Encerra a sess?o e invalida as notifica??es pendentes. */
    @Override void close();

    // Comandos tipados preservam o retorno de aceita??o da fila local.
    /** Encaminha send ? sess?o ativa. */
    boolean send(Protocol.Action action,float x,float y);
    /** Encaminha request ? sess?o ativa. */
    boolean request(Protocol.WorldAction action,String target);
    /** Encaminha gameplay ? sess?o ativa. */
    boolean gameplay(GameplayProtocol.Operation operation,String target);
    /** Encaminha appearance ? sess?o ativa. */
    boolean appearance(String hair,String clothing);
    /** Encaminha selectTarget ? sess?o ativa. */
    boolean selectTarget(int actorId);
    /** Encaminha cycleTarget ? sess?o ativa. */
    boolean cycleTarget();
    /** Encaminha castSkill ? sess?o ativa. */
    boolean castSkill(int slot,int targetId,long generation,float x,float y);
    /** Conjura sobre o alvo selecionado no instante do comando. */
    boolean castSelectedSkill(int slot);
    /** Encaminha allocateAttribute ? sess?o ativa. */
    boolean allocateAttribute(String attribute);
    /** Encaminha requestEnergy ? sess?o ativa. */
    boolean requestEnergy();
    /** Encaminha requestAttributes ? sess?o ativa. */
    boolean requestAttributes();
    /** Encaminha measureLatency ? sess?o ativa. */
    boolean measureLatency();

    /** Estado confirmado e indica??o de atualiza??o de energia pendente. */
    record Energy(GameplayProtocol.Energy state, boolean pending) { }

    /** Estado imut?vel da conex?o, do contexto e da ?ltima atualiza??o aceita. */
    record View(int id, long generation, boolean connected, String problem, String region, String revision, boolean blocked, String revisionProblem, Protocol.State snapshot, long receivedNanos, GameplayProtocol.Sheet playerSheet, GameplayProtocol.Attributes attributes, Energy energyView, SkillProtocol.State skills, List<Protocol.QuestProgress> quests, List<Protocol.CombatEvent> combatEvents, Map<Integer,Protocol.Appearance> appearances, int selectedTarget, SessionCharacterSelection characterSelection, boolean supportsGameplay, boolean supportsCombat, boolean supportsCosmetics, boolean skillApplication, boolean presentationApplication, double latencyMillis, PresentationConsumer.View presentationView) {
        public View {
            quests = List.copyOf(quests);
            combatEvents = List.copyOf(combatEvents);
            appearances = Map.copyOf(appearances);
        }
    }
}
