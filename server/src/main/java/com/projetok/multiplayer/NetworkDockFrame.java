package com.projetok.multiplayer;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;

/** Camada decorativa do dock, independente da pintura e da entrada dos filhos Swing. */
final class NetworkDockFrame {
    private static final Color EDGE = new Color(53, 151, 195, 175);
    private static final Color ENERGY = new Color(32, 204, 255, 150);
    private final UiNineSlice frame;
    private BufferedImage raster;

    NetworkDockFrame() {
        var art = UiArtAssets.dockImage(UiArtAssets.Asset.DOCK_FRAME);
        frame = art == null ? null : new UiNineSlice(art, 32, 16);
    }

    /** Conserva somente o tamanho efetivamente pintado, em resolução lógica. */
    void paint(Graphics2D graphics, Rectangle bounds) {
        if (raster == null || raster.getWidth() != bounds.width || raster.getHeight() != bounds.height) {
            raster = new BufferedImage(bounds.width, bounds.height, BufferedImage.TYPE_INT_ARGB_PRE);
            var original = raster.createGraphics();
            var layer = GameHudStyle.graphics(original);
            try {
                if (frame == null) paintFallback(layer, bounds.width, bounds.height);
                else frame.paint(layer, bounds.width, bounds.height);
            } finally {
                layer.dispose();
                original.dispose();
            }
        }
        graphics.drawImage(raster, bounds.x, bounds.y, null);
    }

    /** Mantém cantos e linhas de energia quando a moldura externa está ausente. */
    private static void paintFallback(Graphics2D g, int width, int height) {
        int edge = Math.min(14, width / 2);
        int right = width - 1;
        int bottom = height - 1;
        int[] x = {edge, right - edge, right, right, right - edge, edge, 0, 0};
        int[] y = {0, 0, edge, bottom - edge, bottom, bottom, bottom - edge, edge};
        g.setColor(new Color(5, 17, 31, 210));
        g.fillPolygon(x, y, x.length);
        g.setColor(EDGE);
        g.drawPolygon(x, y, x.length);
        g.setColor(ENERGY);
        g.drawLine(edge + 6, bottom - 3, Math.min(right / 2, edge + 74), bottom - 3);
        g.drawLine(right - edge - 6, bottom - 3, Math.max(right / 2, right - edge - 74), bottom - 3);
    }
}
