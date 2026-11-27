package com.projetok.multiplayer;

import com.projetok.studio.WorldContent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Verifica entrada externa e bootstrap real 6/7 sem janelas, contas ou recursos pessoais. */
class PrivateClientEndpointTest {
    @TempDir Path temporary;

    /** Reescreve somente o arquivo temporário da rodada para simular troca externa de endereço. */
    private PrivateClientEndpoint load(String text) throws Exception {
        Path config = temporary.resolve("client.properties");
        Files.writeString(config, text);
        return PrivateClientEndpoint.load(config);
    }

    @Test void readsUtf8AndReloadsAddressWithoutChangingBinary() throws Exception {
        var first = load("host=127.0.0.1\nname=João\n");
        assertEquals(54557, first.port());assertEquals(7, first.application());
        assertEquals("João", first.character().name());
        var next = load("host=192.168.42.7\nport=54557\napplication=6\nname=Outro\n");
        assertEquals("192.168.42.7", next.address().getHostAddress());assertEquals(6, next.application());
        // Endereço sintético apenas parseado; nenhuma conexão é feita a ele.
    }

    @Test void rejectsPublicWildcardDnsMissingHostAndApplication8() {
        for (String host : List.of("", "IP_DO_ENSAIO", "example.com", "0.0.0.0", "8.8.8.8",
                "26.1.2.3", "224.0.0.1", "192.168.1.256", "127.1", "127.000.0.1", "::1"))
            assertThrows(IllegalArgumentException.class, () -> load("host=" + host + "\nname=Teste\n"), host);
        for (String suffix : List.of("application=8", "application=5", "port=0", "port=65536",
                "name=", "allowPublic=true", "hair=../../saves"))
            assertThrows(IllegalArgumentException.class, () -> load("host=127.0.0.1\nname=Teste\n" + suffix));
        assertThrows(IllegalArgumentException.class,
                () -> load("host=192.168.42.7\nport=54558\nname=Teste\n"));
    }

    /** Exercita exatamente o preparo usado pelo SwingWorker, sem catálogo opcional instalado. */
    private LocalClient prepareStartup(PrivateClientEndpoint endpoint) throws Exception {
        String[] args = {endpoint.address().getHostAddress(), Integer.toString(endpoint.port()),
                endpoint.character().name(), "--cosmetics", "--hair", endpoint.character().hair(),
                "--clothing", endpoint.character().clothing()};
        var prepared = RpgNetworkClientLauncher.prepareConnection(args,
                RpgNetworkClientLauncher.options(args), endpoint, temporary);
        assertNull(prepared[2], "Catálogo ausente deve usar apenas fallback visual existente");
        return (LocalClient) prepared[0];
    }

    @Test void startupRequiresCatalogWhenSelectedAppearanceUsesAccessories() throws Exception {
        var selected = load("host=127.0.0.1\nname=Teste\nrace=human\nhair=hair_short");
        var error = assertThrows(java.io.IOException.class, () -> prepareStartup(selected));
        assertTrue(error.getMessage().contains("catálogo cosmético"));
    }

    @Test void installedMalformedCatalogIsNotSilentlyIgnored() throws Exception {
        var endpoint = load("host=127.0.0.1\nname=Teste");
        Files.createDirectories(temporary.resolve("assets/dev/generated/corujao-iv-v1"));
        assertThrows(java.io.IOException.class, () -> prepareStartup(endpoint));
    }

    @Test void startupConnectsTwoActualLegacyApplicationsWithoutOptionalCatalogOrPresentationOptIn() throws Exception {
        var world = new RpgSessionWorld(List.of("reaper", "reaper"), null, true, 20);
        world.enableRevisions(WorldContent.baseline());
        try (var server = new LocalSimulationServer(java.net.InetAddress.getLoopbackAddress(), 0, world)) {
            server.start();
            var six = load("host=127.0.0.1\nport=" + server.port() + "\napplication=6\nname=Cliente 6");
            var seven = load("host=127.0.0.1\nport=" + server.port() + "\napplication=7\nname=Cliente 7");
            try (var a = prepareStartup(six); var b = prepareStartup(seven)) {
                a.revisions().renderer(p -> CompletableFuture.completedFuture(null));
                b.revisions().renderer(p -> CompletableFuture.completedFuture(null));
                Task201CharacterSessionTest.waitFor(() -> a.playerSheet() != null && b.playerSheet() != null
                        && !a.revisions().blocked() && !b.revisions().blocked() && b.skills() != null, a, b);
                assertTrue(a.supportsGameplay());assertTrue(b.supportsGameplay());
                assertFalse(a.skillApplication());assertTrue(b.skillApplication());
                assertFalse(a.presentationApplication());assertFalse(b.presentationApplication());
                assertEquals(2, server.players());assertNull(server.failure());
            }
        }
    }
}
