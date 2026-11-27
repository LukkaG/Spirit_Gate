package com.projetok.rpg;

import com.projetok.domain.entity.Position;
import com.projetok.domain.movement.CollisionService;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import static com.projetok.rpg.RpgSkillEngine.*;
import static org.junit.jupiter.api.Assertions.*;

/** Contrato B1.1: observação opt-in, terminal único e fail-closed sem interferir no combate. */
class Alpha002B1ExecutionStateTest {
    private static final UUID AUTHORITY = new UUID(7, 11);
    private static final Position ORIGIN = new Position(140, 300);

    /** Mundos/encontro sintéticos; avanço local explícito, sem rede, disco ou relógio de parede. */
    private static final class Fixture {
        final List<ExecutionTransition> received = new ArrayList<>();
        final Map<Integer, RpgWorld> players = new LinkedHashMap<>();
        final RpgSkillEngine engine;
        final RpgSceneSet scenes;
        final SharedRpgEncounter encounter;
        final RpgWorld world;
        final ExecutionBinding binding;
        Consumer<ExecutionTransition> callback = transition -> { };
        long tick;

        Fixture() { this(true); }
        Fixture(boolean enabled) { this(enabled, "thunder"); }
        Fixture(boolean enabled, String domain) {
            var space = new CollisionService.Space(960, 640, List.of(), List.of());
            var definitions = Map.of("target", "slime|forest|185|300");
            scenes = new RpgSceneSet("forest", Map.of(
                    "forest", new RpgSceneSet.Geometry(space, ORIGIN),
                    "village", new RpgSceneSet.Geometry(space, new Position(140, 350))),
                    definitions, Map.of(), Map.of(), Map.of("escape", "forest|140|300|village|140|350"));
            world = makeWorld(domain);
            encounter = new SharedRpgEncounter(Map.of("forest", space, "village", space),
                    definitions, SharedRpgEncounter.RewardPolicy.SYNTHETIC_PARTICIPANTS);
            encounter.join(1, world);
            players.put(1, world);
            enemy().hp = 1000;
            engine = enabled ? new RpgSkillEngine(transition -> {
                received.add(transition);
                callback.accept(transition);
            }) : new RpgSkillEngine();
            binding = new ExecutionBinding(AUTHORITY, 1, 1, world);
            if (enabled && domain.equals("thunder")) assertTrue(engine.bindExecution(binding));
        }

        /** Identidade de personagem é sintética e não é usada como autoridade de apresentação. */
        RpgWorld makeWorld(String domain) {
            String race = switch (domain) {
                case "bow_long" -> "aetheri";
                case "darkness_control" -> "spirit";
                case "light", "martial" -> "human";
                default -> "reaper";
            };
            var result = new RpgWorld(CharacterIdentity.create("Sintético", race, "azure"), scenes);
            result.useNetworkFootprint();
            result.awardExperience(RpgProgression.builtin().threshold(20));
            assertTrue(result.chooseDomain(domain));
            return result;
        }

        EnemyService.Enemy enemy() { return world.skillEnemies().get(0); }
        void cast() { assertTrue(engine.cast(1, world, new Cast(5, 0, 0, 0, 0), players)); }

        /** Sem IA nesta fixture: o teste controla apenas mundo + engine e a fronteira dos impactos. */
        void advance(int count) {
            for (int i = 0; i < count; i++) {
                tick++;
                players.values().forEach(w -> w.tick(0, 0));
                engine.clock(10_000 + tick);
                engine.tick(players);
            }
        }
    }

    @Test void defaultIsDisabledAndHealthyObservationPreservesLegacyPhysicsAndEvents() {
        var legacy = new Fixture(false);
        var observed = new Fixture();
        assertEquals(LifecycleStatus.DISABLED, legacy.engine.readLifecycle().status());
        assertFalse(legacy.engine.bindExecution(legacy.binding));
        legacy.cast(); observed.cast();
        for (int i = 0; i <= 32; i++) {
            assertEquals(legacy.world.skillPosition(), observed.world.skillPosition());
            assertEquals(legacy.world.networkState().stamina(), observed.world.networkState().stamina());
            assertEquals(legacy.engine.state(1), observed.engine.state(1));
            assertEquals(legacy.engine.events(), observed.engine.events());
            assertEquals(legacy.enemy().hp, observed.enemy().hp);
            assertEquals(i < 32, observed.world.skillFixedExecution());
            assertFalse(observed.world.skillIntangible());
            if (i < 32) { legacy.advance(1); observed.advance(1); }
        }
        assertEquals(944, observed.enemy().hp);
        assertEquals(List.of(ExecutionPhase.ATIVA, ExecutionPhase.NORMAL), phases(observed));
    }

    @Test void acceptedCastHasLocalClockImmutableViewAndUniqueNormal() throws Exception {
        var f = new Fixture();
        f.engine.clock(50_000);
        assertFalse(f.engine.cast(1, f.world, new Cast(6, 0, 0, 0, 0), f.players));
        assertTrue(f.received.isEmpty());
        f.cast();
        var task = pendingField(f);
        var start = f.received.get(0);
        assertEquals(new ExecutionIdentity(AUTHORITY, 1, 1, 1), start.identity());
        assertEquals(0, start.startTick());
        assertEquals(32, start.deadlineTick());
        assertEquals(0, start.sampleTick());
        assertEquals(1, start.localVersion());
        assertEquals(ORIGIN, start.center());
        assertFalse(f.engine.cast(1, f.world, new Cast(5, 0, 0, 0, 0), f.players));
        assertEquals(1, f.received.size());
        f.engine.clock(50_000);
        for (int i = 0; i < 31; i++) { f.world.tick(0, 0); f.engine.tick(f.players); }
        var read = f.engine.readLifecycle();
        assertEquals(LifecycleStatus.READY, read.status());
        assertEquals(31, read.active().get(0).sampleTick());
        assertThrows(UnsupportedOperationException.class, () -> read.active().clear());
        f.world.tick(0, 0);
        assertEquals(LifecycleStatus.NEEDS_RECONCILIATION, f.engine.readLifecycle().status());
        assertEquals(1, f.received.size());
        f.engine.tick(f.players);
        var terminal = f.received.get(1);
        assertEquals(start.identity(), terminal.identity());
        assertEquals(ExecutionPhase.NORMAL, terminal.phase());
        assertEquals(2, terminal.localVersion());
        assertEquals(32, terminal.sampleTick());
        assertEquals(4, f.encounter.events().stream().filter(e -> e.kind().equals("HIT")).count());
        invoke(task, "cancel"); invoke(task, "advance");
        f.engine.tick(f.players); f.engine.remove(1); f.engine.clear();
        assertEquals(2, f.received.size());
        assertEquals(ExecutionPhase.NORMAL, value(task, "phase"));
        assertEquals(944, f.enemy().hp);
    }

    @TestFactory Stream<DynamicTest> receiverExceptionsAtEachTransitionFailClosedWithoutBreakingGameplay() {
        return Stream.of(ExecutionPhase.ATIVA, ExecutionPhase.NORMAL, ExecutionPhase.CANCELADA)
                .map(failing -> DynamicTest.dynamicTest(failing.name(), () -> {
            var f = new Fixture();
            f.callback = transition -> {
                if (transition.phase() == failing) throw new IllegalStateException("DADO_PRIVADO_QUE_NAO_DEVE_SER_LOGADO");
            };
            f.cast();
            var task = pendingField(f);
            assertEquals(600, f.world.networkState().stamina());
            assertEquals(270, f.engine.state(1).cooldowns().get(4));
            assertFalse(f.world.skillMove(new Position(150, 300)));
            int hp = f.world.networkState().hp();
            f.world.receiveDamage(100);
            assertEquals(hp, f.world.networkState().hp());
            if (failing == ExecutionPhase.CANCELADA) { f.advance(5); f.engine.remove(1); }
            else f.advance(32);
            assertEquals(failing == ExecutionPhase.CANCELADA ? 1000 : 944, f.enemy().hp);
            assertEquals(failing == ExecutionPhase.CANCELADA ? ExecutionPhase.CANCELADA : ExecutionPhase.NORMAL,
                    value(task, "phase"));
            assertFalse(f.world.skillFixedExecution());
            assertFalse(f.world.skillLightningControls(f.enemy()));
            var failed = f.engine.readLifecycle();
            assertEquals(LifecycleStatus.FAILED, failed.status());
            assertEquals(ObservationFailure.RECEIVER_EXCEPTION, failed.failure());
            assertTrue(failed.active().isEmpty());
            int notifications = f.received.size();
            invoke(task, "cancel"); invoke(task, "advance");
            f.engine.remove(1); f.engine.clear();
            assertFalse(f.engine.bindExecution(f.binding));
            f.cast(); f.advance(32);
            assertEquals(notifications, f.received.size());
            assertEquals(LifecycleStatus.FAILED, f.engine.readLifecycle().status());
            assertEquals(failing == ExecutionPhase.CANCELADA ? 944 : 888, f.enemy().hp);
        }));
    }

    @Test void failureDiagnosticIsBoundedAndDoesNotContainReceiverData() {
        var logger = Logger.getLogger(RpgSkillEngine.class.getName());
        var records = new ArrayList<LogRecord>();
        var handler = new Handler() {
            public void publish(LogRecord record) { records.add(record); }
            public void flush() { }
            public void close() { }
        };
        logger.addHandler(handler);
        try {
            var f = new Fixture();
            f.callback = event -> { throw new IllegalArgumentException("SEGREDO_PRIVADO"); };
            f.cast(); f.advance(32); f.engine.clear(); f.cast(); f.advance(32); f.engine.clear();
            assertEquals(1, records.size());
            assertTrue(records.get(0).getMessage().contains("RECEIVER_EXCEPTION"));
            assertFalse(records.get(0).getMessage().contains("SEGREDO_PRIVADO"));
            assertNull(records.get(0).getThrown());
        } finally { logger.removeHandler(handler); }
    }

    @TestFactory Stream<DynamicTest> callbackReentryCannotMutateAnyEngineEntryPoint() {
        return Stream.of("cast", "tick", "remove", "clear", "clock", "sentry", "arrow", "bind", "release")
                .flatMap(action -> Stream.of(ExecutionPhase.ATIVA, ExecutionPhase.NORMAL, ExecutionPhase.CANCELADA)
                        .map(at -> DynamicTest.dynamicTest(action + ":" + at, () -> {
            var f = new Fixture();
            f.callback = transition -> {
                assertNotNull(f.engine.readLifecycle());
                if (transition.phase() != at) return;
                switch (action) {
                    case "cast" -> assertFalse(f.engine.cast(1, f.world, null, f.players));
                    case "tick" -> f.engine.tick(null);
                    case "remove" -> f.engine.remove(1);
                    case "clear" -> f.engine.clear();
                    case "clock" -> f.engine.clock(-1);
                    case "sentry" -> assertFalse(f.engine.sentryAttack(1, f.world, null, null));
                    case "arrow" -> assertFalse(f.engine.basicArrow(1, f.world, null));
                    case "bind" -> assertFalse(f.engine.bindExecution(null));
                    case "release" -> assertFalse(f.engine.releaseExecution(f.binding));
                    default -> fail(action);
                }
            };
            f.cast();
            if (at == ExecutionPhase.CANCELADA) { f.advance(5); f.engine.remove(1); }
            else f.advance(32);
            assertEquals(at == ExecutionPhase.CANCELADA ? 1000 : 944, f.enemy().hp);
            assertFalse(f.world.skillFixedExecution());
            assertEquals(LifecycleStatus.FAILED, f.engine.readLifecycle().status());
            assertEquals(ObservationFailure.REENTRANT_MUTATION, f.engine.readLifecycle().failure());
            assertEquals(at == ExecutionPhase.ATIVA ? 1 : 2, f.received.size());
        })));
    }

    @TestFactory Stream<DynamicTest> normalDoesNotRequireFourHitEvents() {
        return Stream.of(0, 14).map(hp -> DynamicTest.dynamicTest("vítima-hp=" + hp, () -> {
            var f = new Fixture();
            f.enemy().hp = hp;
            f.cast(); f.advance(32);
            assertEquals(List.of(ExecutionPhase.ATIVA, ExecutionPhase.NORMAL), phases(f));
            assertEquals(hp == 0 ? 0 : 1, f.encounter.events().stream().filter(e -> e.kind().equals("HIT")).count());
            var ledger = f.encounter.events();
            var inventory = f.world.inventory().snapshot();
            long xp = f.world.progressView().xp();
            f.engine.tick(f.players);
            assertEquals(ledger, f.encounter.events());
            assertEquals(inventory, f.world.inventory().snapshot());
            assertEquals(xp, f.world.progressView().xp());
        }));
    }

    @TestFactory Stream<DynamicTest> cancellationCoversLifecycleAndDetachedWork() {
        return Stream.of("remove", "clear", "leave", "world", "region", "domain", "death", "token", "detached-remove", "detached-clear")
                .map(action -> DynamicTest.dynamicTest(action, () -> {
            var f = new Fixture(); f.cast(); f.advance(5);
            var task = pendingField(f);
            var enemy = f.enemy();
            if (action.startsWith("detached")) pending(f).clear(); // Simula posse exclusiva de work, sem inventar concorrência.
            Object replacement = new Object();
            switch (action) {
                case "remove", "detached-remove" -> f.engine.remove(1);
                case "clear", "detached-clear" -> f.engine.clear();
                case "leave" -> f.players.clear();
                case "world" -> f.players.put(1, f.makeWorld("thunder"));
                case "region" -> assertTrue(f.world.travel("escape"));
                // Mutação administrativa sintética; o jogador não pode escolher de novo sem reset.
                case "domain" -> set(f.world, "domain", new DomainProgression("wind", 0, null, false));
                case "death" -> set(f.world, "hp", 0);
                case "token" -> f.world.skillBeginLightning(replacement, 100, ignored -> false);
                default -> fail(action);
            }
            if (action.equals("token")) f.advance(1); // last evita advance duplicado no mesmo tick local.
            else f.engine.tick(f.players);
            assertEquals(List.of(ExecutionPhase.ATIVA, ExecutionPhase.CANCELADA), phases(f));
            var terminal = f.received.get(1);
            assertEquals("forest", terminal.region());
            assertEquals("thunder", terminal.domain());
            assertEquals(action.equals("token") ? 6 : 5, terminal.sampleTick());
            invoke(task, "advance"); invoke(task, "cancel");
            assertEquals(2, f.received.size());
            assertEquals(1000, enemy.hp);
            if (action.equals("token")) assertTrue(f.world.skillOwnsLightning(replacement));
            else assertFalse(f.world.skillFixedExecution());
        }));
    }

    @Test void invalidWorkPredicateCancelsBeforeDiscard() {
        var f = new Fixture(); f.cast();
        var switching = new LinkedHashMap<Integer, RpgWorld>(f.players) {
            int reads;
            @Override public RpgWorld get(Object key) { return ++reads == 1 ? f.world : null; }
        };
        f.engine.tick(switching);
        assertEquals(List.of(ExecutionPhase.ATIVA, ExecutionPhase.CANCELADA), phases(f));
        assertEquals(ExecutionReason.INCOMPATIBLE, f.received.get(1).reason());
        assertFalse(f.world.skillFixedExecution());
    }

    @Test void deathAtDeadlineBeforeEngineDoesNotBecomeNormal() throws Exception {
        var f = new Fixture(); f.cast(); f.advance(31);
        f.world.tick(0, 0);
        assertFalse(f.world.skillFixedExecution());
        f.world.receiveDamage(10_000); // Dano diretamente injetado na borda; não representa um ataque real da IA.
        assertEquals(0, f.world.networkState().hp());
        f.engine.tick(f.players);
        assertEquals(ExecutionPhase.CANCELADA, f.received.get(1).phase());
        assertEquals(32, f.received.get(1).sampleTick());
        assertEquals(1000, f.enemy().hp);
    }

    @Test void bindingCounterSurvivesSessionRemovalAndClearWithoutInventingGeneration() {
        var f = new Fixture(); f.cast(); f.engine.remove(1);
        assertTrue(f.engine.bindExecution(f.binding));
        f.cast(); f.engine.clear();
        assertEquals(1, f.received.get(0).identity().execution());
        assertEquals(2, f.received.get(2).identity().execution());
        assertEquals(f.received.get(0).identity().generation(), f.received.get(2).identity().generation());
        assertFalse(f.engine.bindExecution(new ExecutionBinding(AUTHORITY, 1, 1, f.world)));
        var next = f.makeWorld("thunder");
        f.encounter.leave(f.world); f.encounter.join(1, next);
        f.players.put(1, next);
        assertTrue(f.engine.bindExecution(new ExecutionBinding(AUTHORITY, 1, 2, next)));
        assertTrue(f.engine.cast(1, next, new Cast(5, 0, 0, 0, 0), f.players));
        assertEquals(2, f.received.get(4).identity().generation());
        assertEquals(1, f.received.get(4).identity().execution());
        assertNotEquals(f.received.get(0).identity(), f.received.get(4).identity());
    }

    @Test void counterExhaustionAndMissingBindingDisableOnlyObservation() throws Exception {
        var f = new Fixture();
        set(f.binding, "lastExecution", Long.MAX_VALUE - 1);
        f.cast(); f.advance(32);
        assertEquals(Long.MAX_VALUE, f.received.get(0).identity().execution());
        f.engine.remove(1); f.cast(); f.advance(32);
        assertEquals(ObservationFailure.COUNTER_EXHAUSTED, f.engine.readLifecycle().failure());
        assertEquals(2, f.received.size());
        assertEquals(888, f.enemy().hp);
        var next = new Fixture();
        var engine = new RpgSkillEngine(t -> fail("Não deve anunciar sem vínculo"));
        assertTrue(engine.cast(1, next.world, new Cast(5, 0, 0, 0, 0), next.players));
        assertEquals(ObservationFailure.MISSING_BINDING, engine.readLifecycle().failure());
        for (int i = 0; i < 32; i++) { next.world.tick(0, 0); engine.tick(next.players); }
        assertEquals(944, next.enemy().hp);
    }

    @Test void impactExceptionIsNotMisclassifiedAsReceiverFailureOrNormal() throws Exception {
        var f = new Fixture(); f.cast();
        var broken = new IllegalStateException("Falha sintética do ledger autoritativo");
        @SuppressWarnings("unchecked")
        var contributions = (Map<String, TreeSet<Integer>>) value(f.encounter, "participants");
        contributions.put(f.enemy().spawn + ":" + f.enemy().generation, new TreeSet<>() {
            @Override public boolean add(Integer participant) { throw broken; }
        });
        f.advance(31); f.world.tick(0, 0);
        assertSame(broken, assertThrows(IllegalStateException.class, () -> f.engine.tick(f.players)));
        assertEquals(986, f.enemy().hp); // Primeiro impacto chegou ao ledger; não repetir nem fabricar sucesso.
        assertEquals(List.of(ExecutionPhase.ATIVA), phases(f));
        assertNull(f.engine.readLifecycle().failure());
        assertEquals(LifecycleStatus.NEEDS_RECONCILIATION, f.engine.readLifecycle().status());
    }

    @Test void fatalReceiverErrorIsNotCaughtAsRuntimeException() {
        var f = new Fixture();
        var fatal = new LinkageError("Erro fatal sintético");
        f.callback = transition -> { if (transition.phase() == ExecutionPhase.NORMAL) throw fatal; };
        f.cast(); f.advance(31); f.world.tick(0, 0);
        assertSame(fatal, assertThrows(LinkageError.class, () -> f.engine.tick(f.players)));
        assertEquals(944, f.enemy().hp);
        assertFalse(f.world.skillFixedExecution());
        assertEquals(ExecutionPhase.NORMAL, f.received.get(1).phase());
        assertNull(f.engine.readLifecycle().failure());
    }

    @Test void failedChannelDoesNotDisableAnotherKitOrItsSentryAndBasicArrow() {
        var f = new Fixture();
        f.callback = transition -> { throw new IllegalStateException("falha"); };
        f.cast(); f.advance(32); f.engine.remove(1);
        var archer = f.makeWorld("bow_long");
        f.encounter.leave(f.world); f.encounter.join(1, archer); f.players.put(1, archer);
        var enemy = archer.skillEnemies().get(0);
        assertTrue(f.engine.basicArrow(1, archer, f.players));
        assertTrue(f.engine.cast(1, archer, new Cast(2, 0, 0, 0, 0), f.players));
        assertTrue(f.engine.sentryAttack(1, archer,
                new Cast(2, 1_000_000 + enemy.getId(), enemy.generation, 0, 0), f.players));
        assertEquals(LifecycleStatus.FAILED, f.engine.readLifecycle().status());
        assertEquals(1, f.received.size());
    }

    @Test void twoObservedParticipantsFinishAfterOneReceiverFailureWithoutCrossingTokens() throws Exception {
        var f = new Fixture();
        var other = f.makeWorld("thunder");
        assertTrue(other.skillMove(new Position(140, 370)));
        f.encounter.join(2, other); f.players.put(2, other);
        assertTrue(f.engine.bindExecution(new ExecutionBinding(AUTHORITY, 2, 1, other)));
        assertFalse(f.engine.bindExecution(new ExecutionBinding(AUTHORITY, 3, 1, f.makeWorld("thunder"))));
        f.callback = transition -> {
            if (transition.identity().participant() == 2) throw new IllegalStateException("falha do segundo anúncio");
        };
        f.cast();
        var first = pendingField(f);
        assertTrue(f.engine.cast(2, other, new Cast(5, 0, 0, 0, 0), f.players));
        var second = pending(f).get(1);
        assertEquals(LifecycleStatus.FAILED, f.engine.readLifecycle().status());
        f.advance(5); f.engine.remove(1);
        assertFalse(f.world.skillFixedExecution());
        assertTrue(other.skillFixedExecution());
        assertTrue(other.skillLightningControls(f.enemy()));
        f.advance(27);
        assertFalse(other.skillFixedExecution());
        assertEquals(ExecutionPhase.CANCELADA, value(first, "phase"));
        assertEquals(ExecutionPhase.NORMAL, value(second, "phase"));
        assertEquals(944, f.enemy().hp);
        assertEquals(2, f.received.size());
        assertTrue(((Map<?, ?>) value(f.engine, "liveLightning")).isEmpty());
        f.engine.clear();
        assertEquals(LifecycleStatus.FAILED, f.engine.readLifecycle().status());
    }

    @Test void sessionReplacementCancelsOldExecutionEvenWhenNewCastIsRefused() throws Exception {
        var f = new Fixture(); f.cast();
        var next = f.makeWorld("thunder"); // Sem encontro: skillReady recusará depois de session invalidar a antiga.
        f.players.put(1, next);
        assertFalse(f.engine.cast(1, next, new Cast(5, 0, 0, 0, 0), f.players));
        assertEquals(List.of(ExecutionPhase.ATIVA, ExecutionPhase.CANCELADA), phases(f));
        assertFalse(f.world.skillFixedExecution());
        assertEquals(1L, value(f.binding, "lastExecution"));
        assertEquals(LifecycleStatus.READY, f.engine.readLifecycle().status());
    }

    @TestFactory Stream<DynamicTest> otherThirtyNineSkillsRemainEquivalentWithReceiverEnabled() {
        return RpgSkillCatalog.all().stream().filter(skill -> !skill.id().equals("thunder_5"))
                .map(skill -> DynamicTest.dynamicTest(skill.id(), () -> {
            String domain = switch (skill.kit()) {
                case "spirit" -> "darkness_control";
                case "aetheri" -> "bow_long";
                default -> skill.kit();
            };
            var legacy = new Fixture(false, domain);
            var observed = new Fixture(true, domain);
            prepareSkill(legacy, skill); prepareSkill(observed, skill);
            int target = skill.kit().equals("light") ? 2 : 1_000_000 + legacy.enemy().getId();
            var request = new Cast(skill.slot(), target, legacy.enemy().generation, 220, 300);
            assertTrue(legacy.engine.cast(1, legacy.world, request, legacy.players));
            assertTrue(observed.engine.cast(1, observed.world, request, observed.players));
            assertEquals(legacy.world.networkState().stamina(), observed.world.networkState().stamina());
            legacy.advance(300); observed.advance(300);
            assertEquals(legacy.engine.state(1), observed.engine.state(1));
            assertEquals(legacy.engine.events(), observed.engine.events());
            assertEquals(legacy.enemy().hp, observed.enemy().hp);
            assertTrue(observed.received.isEmpty());
            assertEquals(LifecycleStatus.READY, observed.engine.readLifecycle().status());
        }));
    }

    /** Prepara somente pré-requisitos reais da técnica; não cria eventos ou dano substitutos. */
    private static void prepareSkill(Fixture f, RpgSkillCatalog.Definition skill) {
        if (skill.id().equals("wind_5")) {
            assertTrue(f.engine.cast(1, f.world, new Cast(4, 0, 0, 220, 300), f.players));
            for (int i = 0; i < 30 && !f.engine.state(1).windCheckpoint(); i++) f.advance(1);
            assertTrue(f.engine.state(1).windCheckpoint());
        }
        if (skill.kit().equals("light")) {
            var ally = f.makeWorld("light");
            assertTrue(ally.skillMove(new Position(140, 350)));
            f.encounter.join(2, ally); f.players.put(2, ally);
            ally.receiveDamage(skill.slot() == 3 ? 10_000 : 20);
        }
    }

    /** Inspeção estrita de estado interno para exercitar duplicatas e referências destacadas de work. */
    private static Object value(Object object, String name) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }
    /** Fixture de borda sem adicionar setters ou seams de produção para testes. */
    private static void set(Object object, String name, Object value) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(object, value);
    }
    @SuppressWarnings("unchecked")
    private static List<Object> pending(Fixture f) throws Exception { return (List<Object>) value(f.engine, "pending"); }
    private static Object pendingField(Fixture f) throws Exception { return pending(f).get(0); }
    /** Executa uma referência antiga sem expor API pública de avanço/cancelamento. */
    private static Object invoke(Object task, String operation) throws Exception {
        Method method = task.getClass().getDeclaredMethod(operation);
        method.setAccessible(true);
        return method.invoke(task);
    }
    private static List<ExecutionPhase> phases(Fixture f) { return f.received.stream().map(ExecutionTransition::phase).toList(); }
}
