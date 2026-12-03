package com.projetok.multiplayer;

import java.io.IOException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/** Adapta o cliente legado e conserva seu mecanismo de sincroniza??o de conte?do. */
final class LocalClientSession implements ClientSession {
    private static final AtomicLong GENERATIONS = new AtomicLong();
    private final LocalClient client;
    private final long generation = GENERATIONS.incrementAndGet();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final CopyOnWriteArrayList<Subscription> subscriptions = new CopyOnWriteArrayList<>();
    private volatile View current;

    private LocalClientSession(LocalClient client) {
        this.client = client;
    }

    /** Cria a fachada usada na montagem inicial, na pr?via e na reconex?o. */
    static LocalClientSession of(LocalClient client) {
        return new LocalClientSession(client);
    }

    /** Reconecta com a sele??o e as capacidades originais do cliente. */
    LocalClientSession reconnect() throws IOException {
        return of(client.reconnect());
    }

    /** Publica uma vis?o por atualiza??o da EDT, incluindo a ado??o do corte 8. */
    void refresh() {
        current = client.capture(generation, true);
    }

    @Override public View view() {
        var value = current;
        return value == null || closed.get() ? client.capture(generation, false) : value;
    }

    @Override public synchronized Runnable subscribe(Runnable listener) {
        var subscription = new Subscription(listener);
        if (closed.get()) return () -> {};
        subscriptions.add(subscription);
        client.onSessionUpdate(this::signal);
        return () -> {
            subscription.active.set(false);
            subscriptions.remove(subscription);
        };
    }

    private void signal() {
        subscriptions.forEach(subscription -> subscription.refresh.run());
    }

    private final class Subscription {
        private final AtomicBoolean active = new AtomicBoolean(true);
        private final SnapshotRefresh refresh;

        private Subscription(Runnable listener) {
            refresh = new SnapshotRefresh(javax.swing.SwingUtilities::invokeLater, () -> {
                if (active.get() && !closed.get()) {
                    refresh();
                    if (active.get() && !closed.get()) listener.run();
                }
            });
        }
    }

    /** Ponte para o instalador de cenas legado. */
    ClientRevisionSync revisions() { return client.revisions(); }

    /** Ponte para a instrumenta??o do renderizador. */
    NetworkDiagnostics diagnostics() { return client.diagnostics(); }

    /** Consulta imediata usada pelos gates de input e fechamento. */
    boolean connected() { return client.connected(); }

    /** Revalida a proje??o no paint para respeitar o limite de frescor do wire 8. */
    PresentationConsumer.View presentationView() { return client.presentationView(); }

    @Override public synchronized void close() {
        if (!closed.compareAndSet(false, true)) return;
        subscriptions.clear();
        client.onSessionUpdate(null);
        client.close();
        current = null;
    }

    @Override public boolean send(Protocol.Action action,float x,float y) { return client.send(action,x,y); }
    @Override public boolean request(Protocol.WorldAction action,String target) { return client.request(action,target); }
    @Override public boolean gameplay(GameplayProtocol.Operation operation,String target) { return client.gameplay(operation,target); }
    @Override public boolean appearance(String hair,String clothing) { return client.appearance(hair,clothing); }
    @Override public boolean selectTarget(int actorId) { return client.selectTarget(actorId); }
    @Override public boolean cycleTarget() { return client.cycleTarget(); }
    @Override public boolean castSkill(int slot,int targetId,long generation,float x,float y) { return client.castSkill(slot,targetId,generation,x,y); }
    @Override public boolean castSelectedSkill(int slot) { return client.castSelectedSkill(slot); }
    @Override public boolean allocateAttribute(String attribute) { return client.allocateAttribute(attribute); }
    @Override public boolean requestEnergy() { return client.requestEnergy(); }
    @Override public boolean requestAttributes() { return client.requestAttributes(); }
    @Override public boolean measureLatency() { return client.measureLatency(); }
}
