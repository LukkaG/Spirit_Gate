package com.projetok.multiplayer;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Exercita a arte em memória, sem arquivos de produção ou capturas. */
class UiArtTest {
    /** Verifica centralização, áreas clicáveis e ausência de colisões na região inferior. */
    @Test
    void encaixaDockEmTodasAsLarguras() {
        for (int width : new int[]{626, 640, 981, 982, 988, 989, 990, 991, 1280, 1366, 1600, 1920, 2560}) {
            var layout = NetworkDockLayout.forWidth(width);
            var elements = java.util.List.of(layout.portrait(), layout.name(), layout.bars(),
                layout.experience(), layout.left(), layout.hotbar(), layout.right());
            assertEquals(width / 2.0, layout.hotbar().getCenterX(), 0.5);
            assertEquals(318, layout.hotbar().width);
            assertEquals(28, layout.left().height);
            assertEquals(28, layout.right().height);
            for (int i = 0; i < elements.size(); i++) {
                assertTrue(layout.frame().contains(elements.get(i)), width + " " + elements.get(i));
                for (int j = i + 1; j < elements.size(); j++) {
                    assertFalse(elements.get(i).intersects(elements.get(j)), width + " " + i + "/" + j);
                }
            }
            if (width >= 990) {
                assertTrue(layout.left().getMaxX() < layout.hotbar().x);
                assertTrue(layout.right().x > layout.hotbar().getMaxX());
            } else {
                assertTrue(layout.left().getMaxY() < layout.hotbar().y);
                assertTrue(layout.right().getMaxY() < layout.hotbar().y);
            }
        }
    }
    /** Compara pintura direta e cache sobre fundos com contraste e fase de HiDPI diferentes. */
    @Test
    void preservaComposicaoAoCachearEmHiDpi() throws ReflectiveOperationException {
        org.junit.jupiter.api.Assumptions.assumeFalse(Boolean.getBoolean("spiritgate.ui.art.disabled")
            || Boolean.getBoolean("spiritgate.ui.art.cache.disabled"));
        org.junit.jupiter.api.Assumptions.assumeTrue(UiArtAssets.Asset.WINDOW_FRAME.image() != null);
        var style = new SpiritWindowStyle(true);
        var cache = SpiritWindowStyle.class.getDeclaredField("composition");
        cache.setAccessible(true);
        for (double scale : new double[]{1, 1.5}) {
            for (Color background : new Color[]{new Color(225, 230, 208), new Color(9, 20, 33)}) {
                int width = background.getRed() > 100 ? 470 : 471;
                var direct = paintedSurface(style, width, scale, background);
                assertNull(cache.get(style), "A primeira pintura após resize deve ser direta");
                var cached = paintedSurface(style, width, scale, background);
                Object layer = cache.get(style);
                assertNotNull(layer);
                paintedSurface(style, width, scale, background);
                assertSame(layer, cache.get(style));
                int maxDelta = 0;
                for (int y = 0; y < direct.getHeight(); y++) {
                    for (int x = 0; x < direct.getWidth(); x++) {
                        int a = direct.getRGB(x, y), b = cached.getRGB(x, y);
                        for (int channel = 0; channel < 24; channel += 8) {
                            maxDelta = Math.max(maxDelta, Math.abs(((a >>> channel) & 255) - ((b >>> channel) & 255)));
                        }
                    }
                }
                assertTrue(maxDelta <= 3, "Diferença por canal ao pré-compor alfa: " + maxDelta);
            }
        }
    }

    /** Pinta o estilo com a mesma translação e escala em uma superfície nova. */
    private static BufferedImage paintedSurface(SpiritWindowStyle style, int width, double scale, Color background) {
        var image = new BufferedImage(720, 410, BufferedImage.TYPE_INT_RGB);
        var target = image.createGraphics();
        try {
            target.setColor(background);
            target.fillRect(0, 0, image.getWidth(), image.getHeight());
            target.translate(scale, scale);
            target.scale(scale, scale);
            var graphics = GameHudStyle.graphics(target);
            try {
                style.paint(graphics, width, 260);
            } finally {
                graphics.dispose();
            }
        } finally {
            target.dispose();
        }
        return image;
    }

    @Test
    void validaFormatoDimensoesEAlfa() throws IOException {
        var rgba = new BufferedImage(8, 6, BufferedImage.TYPE_INT_ARGB);
        rgba.setRGB(0, 0, 0x808080ff);
        assertEquals(0x808080ff, UiArtAssets.decode(encode(rgba, "png"), 8, 6).getRGB(0, 0));
        assertThrows(IOException.class, () -> UiArtAssets.decode(encode(rgba, "png"), 7, 6));
        var rgb = new BufferedImage(8, 6, BufferedImage.TYPE_INT_RGB);
        assertThrows(IOException.class, () -> UiArtAssets.decode(encode(rgb, "png"), 8, 6));
        assertThrows(IOException.class, () -> UiArtAssets.decode(encode(rgb, "gif"), 8, 6));
        assertThrows(IOException.class, () -> UiArtAssets.decode(new ByteArrayInputStream(new byte[8]), 8, 6));
        var empty = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        assertThrows(IOException.class, () -> UiArtAssets.decode(encode(empty, "png"), 1, 1));
        empty.setRGB(0, 0, 0xffffffff);
        assertThrows(IOException.class, () -> UiArtAssets.decode(encode(empty, "png"), 1, 1));
    }

    @Test
    void preservaCantosEAlfaEmDestinosAmplosECompactos() {
        var source = new BufferedImage(6, 6, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 6; y++) {
            for (int x = 0; x < 6; x++) {
                if (y < 2 || y >= 4 || x < 2 || x >= 4) {
                    source.setRGB(x, y, x < 2 ? 0x80ff0000 : 0xff0000ff);
                }
            }
        }
        var slice = new UiNineSlice(source, 2, 2);
        var wide = paint(slice, 18, 11);
        assertEquals(0x80ff0000, wide.getRGB(1, 3));
        assertEquals(0xff0000ff, wide.getRGB(2, 1));
        assertEquals(0xff0000ff, wide.getRGB(17, 10));
        assertEquals(0, wide.getRGB(2, 2));
        var small = paint(slice, 2, 6);
        assertEquals(0x80ff0000, small.getRGB(0, 5));
        assertEquals(0xff0000ff, small.getRGB(1, 5));
    }

    /** Simula um recurso empacotado usando apenas memória. */
    private static ByteArrayInputStream encode(BufferedImage image, String format) throws IOException {
        var output = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(image, format, output));
        return new ByteArrayInputStream(output.toByteArray());
    }

    /** Renderiza no destino indicado para inspecionar os pixels resultantes. */
    private static BufferedImage paint(UiNineSlice slice, int width, int height) {
        var target = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        var graphics = target.createGraphics();
        try {
            slice.paint(graphics, width, height);
        } finally {
            graphics.dispose();
        }
        return target;
    }
}
