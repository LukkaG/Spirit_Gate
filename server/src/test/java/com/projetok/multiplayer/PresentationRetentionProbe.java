package com.projetok.multiplayer;

import com.projetok.domain.entity.Position;
import com.projetok.domain.movement.CollisionService;
import com.projetok.rpg.*;
import java.util.*;

/** Retenção estrutural isolada da campanha temporal; usa engine, owner e ledger reais. */
public final class PresentationRetentionProbe {
    private PresentationRetentionProbe() { }

    /** Fixture derivada do núcleo de capacidade B1.2; aguarda custos/cooldowns reais. */
    private static final class Backend implements SessionSimulation {
        final PresentationOwner owner = new PresentationOwner();
        final RpgSkillEngine engine = new RpgSkillEngine(owner::accept);
        final Map<Integer, RpgWorld> worlds = new LinkedHashMap<>();
        final String hash = "a".repeat(64);
        final boolean maximumDtos;
        long tick;
        Backend() { this(false); }
        Backend(boolean maximumDtos) {
            this.maximumDtos = maximumDtos;
            var space = new CollisionService.Space(960, 640, List.of(), List.of());
            var scenes = new RpgSceneSet("forest", Map.of("forest", new RpgSceneSet.Geometry(space,
                    new Position(140, 300))), Map.of(), Map.of(), Map.of(), Map.of());
            var encounter = new SharedRpgEncounter(space, SharedRpgEncounter.RewardPolicy.DISABLED);
            for (int id = 1; id <= 2; id++) {
                var world = new RpgWorld(CharacterIdentity.create("Raio" + id, "reaper", "azure"), scenes);
                world.useNetworkFootprint();world.awardExperience(RpgProgression.builtin().threshold(20));
                require(world.chooseDomain("thunder"), "Domínio recusado");
                encounter.join(id, world);worlds.put(id, world);
            }
            owner.reconcile(worlds, hash, engine, false);
        }
        void ready(int id) {
            int remaining = 10_000;
            while (engine.state(id).cooldowns().get(4) > 0 || worlds.get(id).networkState().stamina() < 400) {
                require(remaining-- > 0, "Recursos não regeneraram");step();
            }
        }
        void cast(int id) { require(engine.cast(id, worlds.get(id), new RpgSkillEngine.Cast(5, 0, 0, 0, 0), worlds), "Cast recusado"); }
        void advance(int count) { for (int i = 0; i < count; i++) step(); }
        public void step() {
            owner.invalidateCaptures();tick++;worlds.values().forEach(world -> world.tick(0, 0));
            engine.clock(tick);engine.tick(worlds);owner.reconcile(worlds, hash, engine, false);
        }
        public Protocol.State snapshot() {
            return new Protocol.State(tick, worlds.entrySet().stream().map(entry -> {
                var state = entry.getValue().networkState();
                return new Protocol.Actor(entry.getKey(), state.identity().name(), state.x(), state.y(),
                        state.hp(), state.maxHp(), state.stamina(), state.coins(), false);
            }).toList());
        }
        public PresentationSnapshot presentationSnapshotFor(int id) {
            if (maximumDtos) return maximumSnapshot(id);
            var gameplay = new GameplayProtocol.State(hash, new Protocol.CombatState(
                    new Protocol.SessionState(snapshot(), List.of()), List.of()), new GameplayProtocol.Sheet(Map.of(), Map.of()));
            var state = engine.state(id);
            var skills = new SkillProtocol.State(hash, tick, List.of(), state.cooldowns(), state.sentryShots(), state.windCheckpoint());
            return owner.capture(id, tick, hash, false, gameplay, skills, engine);
        }
        /** Envelope DTO válido nos construtores/codecs; não alega alcançabilidade no gameplay. */
        private PresentationSnapshot maximumSnapshot(int id) {
            String cutHash = fresh(hash);
            var actors = new ArrayList<Protocol.Actor>();
            for (int actor = 1; actor <= 8; actor++) {
                int actorId = actor <= 2 ? actor : 1_000_000 + actor - 2;
                // P exige o centro físico real dos participantes que possuem execução ativa.
                float x = actor <= 2 ? worlds.get(actor).networkState().x() : 140 + actor * 20;
                float y = actor <= 2 ? worlds.get(actor).networkState().y() : 300;
                actors.add(new Protocol.Actor(actorId, fresh("\u6f22".repeat(24)), x,
                        y, 10_000, 10_000, 1000, 1_000_000, actor > 2));
            }
            var inventory = new LinkedHashMap<String, Integer>();
            for (int item = 0; item < 20; item++)
                inventory.put(fresh(item + ":" + "a".repeat(31)), 99);
            var equipment = new LinkedHashMap<String, String>();
            for (String slot : List.of("weapon", "torso", "legs", "accessory"))
                equipment.put(fresh(slot), fresh("a".repeat(31)));
            var sheet = new GameplayProtocol.Sheet(inventory, equipment,
                    new GameplayProtocol.Progress(1_000_000, 1000, 2_000_000, 10_000, 1000, fresh("thunder")),
                    new GameplayProtocol.Abilities(12, 90, 60, 280), fresh("\u6f22".repeat(200)));
            var appearances = new ArrayList<Protocol.Appearance>();
            for (int actor = 1; actor <= 2; actor++)
                appearances.add(new Protocol.Appearance(actor, fresh("human"), fresh("a".repeat(31)), fresh("b".repeat(31))));
            var combatEvents = new ArrayList<Protocol.CombatEvent>();
            for (int event = 1; event <= 16; event++)
                combatEvents.add(new Protocol.CombatEvent(event, tick, fresh("SYNTHETIC_REWARD"),
                        event % 2 + 1, 1_000_001 + event % 6, 1, 10_000));
            var quests = new ArrayList<Protocol.QuestProgress>();
            for (int quest = 0; quest < 8; quest++)
                quests.add(new Protocol.QuestProgress(fresh("q" + "a".repeat(29) + quest), fresh("UNAVAILABLE"), 0, 800));
            var combat = new Protocol.CombatState(new Protocol.SessionState(new Protocol.State(tick, actors),
                    appearances), combatEvents, fresh("forest"), quests);
            String longestSkill = RpgSkillCatalog.all().stream().map(RpgSkillCatalog.Definition::id)
                    .filter(skill -> !skill.equals("thunder_5")).max(Comparator.comparingInt(String::length)).orElseThrow();
            var skillEvents = new ArrayList<SkillProtocol.Event>();
            for (int event = 1; event <= 16; event++)
                skillEvents.add(new SkillProtocol.Event(event, tick, event % 2 + 1,
                        fresh(longestSkill), 140, 300, 240, 300));
            var cooldowns = new ArrayList<Integer>();
            for (int slot = 0; slot < 5; slot++) cooldowns.add(Integer.valueOf(36_000));
            var skills = new SkillProtocol.State(cutHash, tick, skillEvents, cooldowns, 5, true);
            return owner.capture(id, tick, cutHash, false, new GameplayProtocol.State(cutHash, combat, sheet), skills, engine);
        }
        public boolean reservePresentationFor(int id, PresentationSnapshot snapshot) { return owner.reserve(id, snapshot, engine); }
        public void presentationWritten(int id, PresentationSnapshot snapshot) { owner.written(id, snapshot); }
        public void presentationDiscarded(int id, PresentationSnapshot snapshot) { owner.discard(id, snapshot); }
        public void presentationAcknowledged(int id, long context, List<RpgSkillEngine.ExecutionIdentity> keys) { owner.acknowledge(id, context, keys); }
        public void presentationPressure(int id, long context) { owner.pressure(id, context); }
        public boolean recoverPresentation(int id, long context) { return owner.recover(id, context, engine); }
        public boolean join(int id, String name) { return false; }
        public void leave(int id) { owner.depart(id, engine);worlds.remove(id); }
        public boolean accept(int id, Protocol.Intent intent) { return false; }
    }

    /** Falha explícita impede que montagem incompleta ou grafo inacessível produza aprovação. */
    private static void require(boolean condition, String problem) {
        if (!condition) throw new IllegalStateException(problem);
    }
    /** Nova string e backing array por ocorrência: impede deduplicação artificial por intern/cache. */
    private static String fresh(String value) { return new String(value.toCharArray()); }
    private static Object field(Object value, String name) throws ReflectiveOperationException {
        var field = value.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(value);
    }
    @SuppressWarnings("unchecked")
    private static Map<Object, Object> slots(Backend backend, int id) throws ReflectiveOperationException {
        var observers = (Map<?, ?>) field(backend.owner, "observers");
        return (Map<Object, Object>) field(observers.get(id), "slots");
    }
    /** Simula somente a conclusão de write; retenção não depende de temporizações do kernel. */
    private static void publish(Backend backend, PresentationChannel channel, int id) {
        var delivery = channel.captureAndOffer(backend, id);
        require(delivery != null && delivery.eligible(), "Descritor inelegível antes da saturação");
        if (backend.maximumDtos) {
            try { PresentationCutCodec.encode(delivery.snapshot(), delivery.reset(), delivery.eligible()); }
            catch (java.io.IOException invalid) { throw new IllegalStateException("MAXDTO fora do contrato codec", invalid); }
        }
        require(channel.claim() == delivery, "Claim divergente");channel.complete(delivery, true);channel.consume(backend, id);
    }

    /** Mede mapas de slots e ledger, incluindo todos DTOs G/K/P alcançáveis e compartilhamento real. */
    private static String measure(String label, Backend backend, PresentationChannel[] channels) throws Exception {
        var first = PresentationRetentionAgent.reachable(slots(backend, 1), field(channels[0], "ledger"));
        var second = PresentationRetentionAgent.reachable(slots(backend, 2), field(channels[1], "ledger"));
        long firstBytes = 0, secondBytes = 0, sharedBytes = 0;
        for (var entry : first.entrySet()) {
            firstBytes += entry.getValue();if (second.containsKey(entry.getKey())) sharedBytes += entry.getValue();
        }
        for (long bytes : second.values()) secondBytes += bytes;
        return "{\"label\":\"" + label + "\",\"slotsPerObserver\":" + slots(backend, 1).size()
                + ",\"ledgerPerObserver\":" + channels[0].ledgerSize()
                + ",\"observer1ReachableBytes\":" + firstBytes + ",\"observer2ReachableBytes\":" + secondBytes
                + ",\"observer1ExclusiveBytes\":" + (firstBytes - sharedBytes)
                + ",\"observer2ExclusiveBytes\":" + (secondBytes - sharedBytes)
                + ",\"sharedBytesCountedOnce\":" + sharedBytes
                + ",\"unionBytes\":" + (firstBytes + secondBytes - sharedBytes)
                + ",\"observer1Objects\":" + first.size() + ",\"observer2Objects\":" + second.size()
                + ",\"eachObserverWithin256KiB\":" + (firstBytes <= 262144 && secondBytes <= 262144) + "}";
    }

    /** Monta 17 slots atingíveis e envelope sintético de 18, ambos com 32 descritores reais. */
    public static void main(String[] arguments) throws Exception {
        boolean maximumDtos = arguments.length == 1 && arguments[0].equals("--max-dtos");
        require(arguments.length == 0 || maximumDtos, "Uso: [--max-dtos]");
        var backend = new Backend(maximumDtos);var channels = new PresentationChannel[]{new PresentationChannel(), new PresentationChannel()};
        for (int i = 0; i < 15; i++) {
            backend.ready(1);backend.cast(1);
            for (int id = 1; id <= 2; id++) publish(backend, channels[id - 1], id);
            backend.advance(32);
        }
        backend.ready(1);backend.ready(2);backend.cast(1);backend.cast(2);
        for (int i = 15; i < 32; i++)
            for (int id = 1; id <= 2; id++) publish(backend, channels[id - 1], id);
        backend.advance(32);
        for (int id = 1; id <= 2; id++) {
            require(slots(backend, id).size() == 17, "Fixture não atingiu 17 slots");
            require(channels[id - 1].ledgerSize() == 32, "Fixture não atingiu 32 descritores");
        }
        String natural = measure(maximumDtos ? "syntheticMaxDto17" : "reachable17", backend, channels);
        // Envelope explícito: um slot terminal REAL de outra autoridade; jamais se diz atingível.
        var extra = new Backend();extra.cast(1);
        for (int id = 1; id <= 2; id++) {
            var captured = extra.presentationSnapshotFor(id);
            require(extra.reservePresentationFor(id, captured), "Reserva extra recusada");extra.presentationWritten(id, captured);
        }
        extra.advance(32);
        for (int id = 1; id <= 2; id++) {
            var entry = slots(extra, id).entrySet().iterator().next();
            require(slots(backend, id).putIfAbsent(entry.getKey(), entry.getValue()) == null, "Identidade extra repetida");
            require(slots(backend, id).size() == 18, "Envelope incompleto");
        }
        String envelope = measure(maximumDtos ? "syntheticMaxDto18Envelope" : "synthetic18Envelope", backend, channels);
        System.out.println("{\"scope\":\"observer.slots + channel.ledger reachable graphs including DTO G/K/P; excludes outgoing/inflight/assembly roots, world/engine roots and static fields\","
                + "\"method\":\"Instrumentation.getObjectSize plus identity-deduplicated reference traversal\","
                + "\"runtimeVersion\":\"" + Runtime.version() + "\",\"natural18Claimed\":false,"
                + "\"maxDtoSynthetic\":" + maximumDtos + ",\"maxDtoPayloadCodecValidated\":" + maximumDtos
                + ",\"maxDtoShape\":\"8 actors with 24-letter UTF16 names; 20 inventory keys (10x33 and10x34 chars per slot grammar);4 equipment items31;notice200 U+6F22/600UTF8;2 appearances;16 combat events;8 quests;16 catalog skill events;5cooldowns36000; fresh strings per cut\","
                + "\"measurements\":[" + natural + "," + envelope + "]}");
    }
}
