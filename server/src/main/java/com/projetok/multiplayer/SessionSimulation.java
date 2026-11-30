package com.projetok.multiplayer;

/** Backend de sessão: somente a thread proprietária do servidor invoca seus métodos. */
public interface SessionSimulation {
    /** Laboratórios internos recusam conexão ao transporte antes de produzir qualquer DTO legado. */
    default boolean operationalTransportAllowed(){return true;}
    /** Contrato imutável lido no startup; backends históricos conservam o padrão dois. */
    default com.projetok.domain.network.SessionCapacity capacity(){return com.projetok.domain.network.SessionCapacity.DEFAULT;}
    boolean join(int id,String name);
    void leave(int id);
    default boolean join(int id,String name,int application){return join(id,name);}
    /** A entrada com escolha explicita somente e aceita por backends que oferecem essa capacidade. */
    default boolean join(int id,SessionCharacterSelection selection,int application){return false;}
    /** Indica suporte a escolha previa de personagem sem alterar a entrada historica. */
    default boolean supportsCharacterCreation(){return false;}
    default String admissionFailure(){return "Servidor cheio";}
    default void closed(){}
    default boolean supportsContent(){return false;}
    default String contentHash(){return "";}
    default void contentAck(int id,Protocol.Content content){}
    default Protocol.Content nextContent(int id){return null;}
    default boolean disconnectRequested(int id){return false;}
    default boolean supportsGameplay(){return false;}
    /** Somente backends com executor autoritativo podem negociar a aplicação 7. */
    default boolean supportsSkills(){return false;}
    /** Captura interna opt-in; suporte isolado não habilita uma aplicação nova no transporte. */
    default boolean supportsPresentationCapture(){return false;}
    /** Suporte integral explícito; captura isolada não implica negociação da aplicação8. */
    default boolean supportsPresentationProtocol(){return false;}
    /** Dados do Proof copiados durante admissão no owner, nunca pelo reader de socket. */
    default PresentationProtocol.Proof presentationProofFor(int id,int hz){throw new IllegalStateException("Apresentação indisponível");}
    /** Somente o owner pode montar um corte físico/recursos/lifecycle coerente. */
    default PresentationSnapshot presentationSnapshotFor(int id){throw new IllegalStateException("Captura de apresentação indisponível");}
    /** Reserva ativos antes de qualquer possível exposição; não é confirmação de publicação. */
    default boolean reservePresentationFor(int id,PresentationSnapshot snapshot){return false;}
    /** Confirmação de write completo e descarte de referência pertencem ao owner. */
    default void presentationWritten(int id,PresentationSnapshot snapshot){}
    default void presentationDiscarded(int id,PresentationSnapshot snapshot){}
    /** Somente o ledger publicado fornece as chaves de terminais elegíveis. */
    default void presentationAcknowledged(int id,long context,java.util.List<com.projetok.rpg.RpgSkillEngine.ExecutionIdentity> terminals){}
    default void presentationPressure(int id,long context){}
    /** Recuperação visual só após drenar dívidas e writer, sem reativar engine FAILED. */
    default boolean recoverPresentation(int id,long context){return false;}
    default boolean skill(int id,SkillProtocol.Request request){return false;}
    default SkillProtocol.State skillsSnapshotFor(int id){throw new IllegalStateException("Skills indisponíveis");}
    default boolean gameplay(int id,GameplayProtocol.Request request){return false;}
    default GameplayProtocol.Attributes attributesSnapshotFor(int id){throw new IllegalStateException("Atributos indisponíveis");}
    default GameplayProtocol.Energy energySnapshotFor(int id,long sequence){throw new IllegalStateException("Energia indisponível");}
    default GameplayProtocol.State gameplaySnapshotFor(int id){throw new IllegalStateException("Gameplay indisponivel");}
    boolean accept(int id,Protocol.Intent intent);
    void step();
    Protocol.State snapshot();
    default boolean supportsCombat(){return false;}
    default Protocol.CombatState combatSnapshot(){throw new IllegalStateException("Combate indisponivel");}
    default boolean request(int id,Protocol.WorldRequest request){return false;}
    default Protocol.State snapshotFor(int id){return snapshot();}
    default Protocol.CombatState combatSnapshotFor(int id){return combatSnapshot();}
    default java.util.List<Protocol.Appearance> appearancesFor(int id){return appearances();}
    default boolean supportsCosmetics(){return false;}
    default boolean appearance(int id,Protocol.AppearanceRequest request){return false;}
    default java.util.List<Protocol.Appearance> appearances(){return java.util.List.of();}
}
