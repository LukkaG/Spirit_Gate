package com.projetok.multiplayer;

import java.net.InetAddress;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Exercita a publicação da sessão e o descarte de callbacks na EDT com TCP local. */
class ClientSessionTest {
    @Test
    void retainsImmutableViewAndDropsQueuedNotificationsOnClose() throws Exception {
        var loopback = InetAddress.getLoopbackAddress();
        var timeout = Duration.ofSeconds(5);
        try (var server = new LocalSimulationServer(loopback, 0)) {
            server.start();
            try (var legacy = new LocalClient(loopback, server.port(), "Sessao");
                 var session = LocalClientSession.of(legacy)) {
                legacy.await(snapshot -> !snapshot.actors().isEmpty(), timeout);
                SwingUtilities.invokeAndWait(session::refresh);
                var first = session.view();
                assertThrows(UnsupportedOperationException.class, first.snapshot().actors()::clear);
                assertThrows(UnsupportedOperationException.class, first.appearances()::clear);
                assertThrows(UnsupportedOperationException.class, first.quests()::clear);
                var delivered = new CountDownLatch(1);
                var cancel = session.subscribe(() -> {
                    assertTrue(SwingUtilities.isEventDispatchThread());
                    delivered.countDown();
                });
                assertTrue(delivered.await(5, TimeUnit.SECONDS));
                cancel.run();
                var published = session.view();

                var entered = new CountDownLatch(1);
                var release = new CountDownLatch(1);
                SwingUtilities.invokeLater(() -> {
                    entered.countDown();
                    try {
                        assertTrue(release.await(10, TimeUnit.SECONDS));
                    } catch (InterruptedException error) {
                        Thread.currentThread().interrupt();
                    }
                });
                try {
                    assertTrue(entered.await(5, TimeUnit.SECONDS));
                    var calls = new AtomicInteger();
                    session.subscribe(calls::incrementAndGet);
                    long tick = legacy.snapshot().tick();
                    assertTrue(session.send(Protocol.Action.MOVE, 1, 0));
                    // O callback da recepção anterior já foi enfileirado quando o tick seguinte chega.
                    legacy.await(snapshot -> snapshot.tick() >= tick + 2, timeout);
                    assertSame(published, session.view());
                    session.close();
                    assertFalse(session.view().connected());
                    assertFalse(session.send(Protocol.Action.MOVE, 1, 0));
                    release.countDown();
                    SwingUtilities.invokeAndWait(() -> assertEquals(0, calls.get()));
                } finally {
                    release.countDown();
                }
                try (var next = session.reconnect()) {
                    assertTrue(next.view().connected());
                    assertNotEquals(first.generation(), next.view().generation());
                }
            }
        }
    }
}
