package com.projetok.multiplayer;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** Recursos opcionais da HUD, decodificados uma vez por processo. */
final class UiArtAssets {
    private static final String ROOT = "/rpg/ui/";
    private static final System.Logger LOG = System.getLogger(UiArtAssets.class.getName());

    /** Catálogo de execução dos recursos com consumidores ativos. */
    enum Asset {
        WINDOW_FRAME("frames/window-frame.png", 256, 192),
        WINDOW_TEXTURE("textures/window-texture.png", 512, 512),
        WINDOW_GLOW("frames/window-glow.png", 256, 192),
        DOCK_FRAME("hotbar/dock-frame.png", 384, 168),
        SKILL_SLOT("slots/skill-slot.png"),
        CHARACTER("icons/navigation/character.png"),
        INVENTORY("icons/navigation/inventory.png"),
        SKILLS("icons/navigation/skills.png"),
        QUESTS("icons/navigation/quests.png"),
        MAP("icons/navigation/map.png"),
        SETTINGS("icons/navigation/settings.png"),
        MENU("icons/navigation/menu.png"),
        RACIAL_ATTACK("icons/skills/racial-attack.png"),
        SHUNPO_OFFENSE("icons/skills/shunpo-offense.png"),
        SHUNPO_DEFENSE("icons/skills/shunpo-defense.png"),
        POTION("icons/items/potion.png"),
        SMALL_SWORD("icons/items/small_sword.png");

        private final String path;
        private final int width;
        private final int height;

        Asset(String path) {
            this(path, 64, 64);
        }

        Asset(String path, int width, int height) {
            this.path = ROOT + path;
            this.width = width;
            this.height = height;
        }

        /** Imagem compartilhada somente para leitura, ou ausência em cache. */
        BufferedImage image() {
            return (ordinal() < DOCK_FRAME.ordinal() ? WindowImages.IMAGES : DockImages.IMAGES)[ordinal()];
        }
    }

    private UiArtAssets() {}

    private static final class WindowImages {
        static final BufferedImage[] IMAGES = loadGroup(0, Asset.DOCK_FRAME.ordinal());
    }

    private static final class DockImages {
        static final BufferedImage[] IMAGES = loadGroup(Asset.DOCK_FRAME.ordinal(), Asset.values().length);
    }

    /** Mantém grupos independentes e cacheia inclusive os recursos ausentes. */
    private static BufferedImage[] loadGroup(int first, int end) {
        var assets = Asset.values();
        var images = new BufferedImage[assets.length];
        for (int i = first; i < end; i++) {
            images[i] = load(assets[i]);
        }
        return images;
    }

    /** Resolve somente a arte opt-in, respeitando o desligamento global. */
    static BufferedImage dockImage(Asset asset) {
        return NetworkDockLayout.enabled() && !Boolean.getBoolean("spiritgate.ui.art.disabled")
            ? asset.image() : null;
    }

    /** Carrega pelo mesmo classpath utilizado na execução e no JAR. */
    private static BufferedImage load(Asset asset) {
        try (var input = UiArtAssets.class.getResourceAsStream(asset.path)) {
            if (input == null) return null;
            var image = decode(input, asset.width, asset.height);
            if (asset.ordinal() < Asset.DOCK_FRAME.ordinal()) return image;
            int size = switch (asset) {
                case DOCK_FRAME -> 0;
                case SKILL_SLOT -> 30;
                case SMALL_SWORD -> 28;
                case RACIAL_ATTACK, SHUNPO_OFFENSE, SHUNPO_DEFENSE, POTION -> 18;
                default -> 24;
            };
            int width = size == 0 ? asset.width : size;
            int height = size == 0 ? asset.height : size;
            var normalized = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
            var graphics = normalized.createGraphics();
            try {
                graphics.setComposite(java.awt.AlphaComposite.Src);
                graphics.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                    java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics.drawImage(image, 0, 0, width, height, null);
            } finally {
                graphics.dispose();
            }
            return normalized;
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "Arte de HUD inválida em " + asset.path, e);
            return null;
        }
    }

    /** Confere cabeçalho e exige pixels visíveis e transparentes no PNG decodificado. */
    static BufferedImage decode(InputStream input, int width, int height) throws IOException {
        try (var stream = new MemoryCacheImageInputStream(input)) {
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw new IOException("Imagem ilegível");
            var reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                if (!"png".equalsIgnoreCase(reader.getFormatName())
                    || reader.getWidth(0) != width || reader.getHeight(0) != height) {
                    throw new IOException("Esperado PNG de " + width + " × " + height);
                }
                var image = reader.read(0);
                if (!hasUsableAlpha(image)) throw new IOException("Arte sem transparência ou sem pixels visíveis");
                return image;
            } finally {
                reader.dispose();
            }
        }
    }

    /** Rejeita a imagem opaca que cobriria o painel e a imagem inteiramente vazia. */
    private static boolean hasUsableAlpha(BufferedImage image) {
        if (!image.getColorModel().hasAlpha()) return false;
        boolean transparent = false;
        boolean visible = false;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int alpha = image.getRGB(x, y) >>> 24;
                transparent |= alpha < 255;
                visible |= alpha > 0;
                if (transparent && visible) return true;
            }
        }
        return false;
    }
}
