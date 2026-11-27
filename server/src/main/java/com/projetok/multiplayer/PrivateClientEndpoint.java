package com.projetok.multiplayer;

import com.projetok.studio.AssetCatalog;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.Set;

/** Endpoint externo do ensaio privado; não contém credenciais nem muda o modo Radmin. */
public record PrivateClientEndpoint(InetAddress address, int port, int application,
                                    SessionCharacterSelection character) {
    public PrivateClientEndpoint {
        if (!(address instanceof java.net.Inet4Address)
                || !(address.isLoopbackAddress() || address.isSiteLocalAddress())
                || address.isAnyLocalAddress() || address.isMulticastAddress())
            throw new IllegalArgumentException("Informe IPv4 privado ou loopback do ensaio autorizado");
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Porta inválida");
        if (!address.isLoopbackAddress() && port != 54557)
            throw new IllegalArgumentException("Ensaio remoto privado exige TCP 54557");
        if (application != Protocol.GAMEPLAY_APPLICATION && application != Protocol.SKILL_APPLICATION)
            throw new IllegalArgumentException("Endpoint privado aceita somente aplicação 6 ou 7");
        java.util.Objects.requireNonNull(character, "personagem");
    }

    /** Lê configuração UTF-8 explícita e recusa nomes DNS, placeholders e opções desconhecidas. */
    public static PrivateClientEndpoint load(Path path) throws IOException {
        var properties = new Properties();
        try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) { properties.load(reader); }
        var allowed = Set.of("host", "port", "application", "name", "race", "hair", "clothing");
        for (String key : properties.stringPropertyNames())
            if (!allowed.contains(key)) throw new IllegalArgumentException("Opção desconhecida: " + key);
        String host = required(properties, "host");
        String[] octets = host.split("\\.", -1);
        if (octets.length != 4) throw new IllegalArgumentException("Host exige IPv4 literal");
        byte[] bytes = new byte[4];
        for (int i = 0; i < 4; i++) {
            if (!octets[i].matches("0|[1-9][0-9]{0,2}")) throw new IllegalArgumentException("IPv4 inválido");
            int value = Integer.parseInt(octets[i]);
            if (value > 255) throw new IllegalArgumentException("IPv4 inválido");
            bytes[i] = (byte) value;
        }
        return new PrivateClientEndpoint(InetAddress.getByAddress(bytes),
                Integer.parseInt(properties.getProperty("port", "54557").strip()),
                Integer.parseInt(properties.getProperty("application", "7").strip()),
                new SessionCharacterSelection(required(properties, "name"),
                        properties.getProperty("race", "reaper").strip(),
                        properties.getProperty("hair", "none").strip(),
                        properties.getProperty("clothing", "none").strip()));
    }

    /** Ausência de endereço ou nome não seleciona silenciosamente um destino de exemplo. */
    private static String required(Properties properties, String key) {
        String value = properties.getProperty(key, "").strip();
        if (value.isEmpty()) throw new IllegalArgumentException("Configuração obrigatória: " + key);
        return value;
    }

    /** Usa o transporte existente, com opt-in LAN privado e sem fallback para outra aplicação. */
    public LocalClient connect(AssetCatalog.Result assets) throws IOException {
        return application == Protocol.SKILL_APPLICATION
                ? LocalClient.skillGame(address, port, character, true, false, null, assets)
                : LocalClient.gameplay(address, port, character, true, false, null, assets);
    }
}
