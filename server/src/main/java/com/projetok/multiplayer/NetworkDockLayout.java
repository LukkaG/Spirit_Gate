package com.projetok.multiplayer;

import java.awt.Rectangle;

/** Geometria do dock experimental em coordenadas lógicas do viewport. */
record NetworkDockLayout(Rectangle frame, Rectangle portrait, Rectangle name, Rectangle bars,
                         Rectangle experience, Rectangle left, Rectangle hotbar, Rectangle right) {
    static final int HEIGHT = 104;
    private static final int BUTTON = 28;
    private static final int GAP = 4;
    private static final int STATUS = 216;
    private static final int HOTBAR = 318;

    /** Mantém a faixa de slots no centro e desloca a navegação se os grupos colidirem. */
    static NetworkDockLayout forWidth(int width) {
        int center = (width - HOTBAR) / 2;
        int leftWidth = 3 * BUTTON + 2 * GAP;
        int rightWidth = 4 * BUTTON + 3 * GAP;
        int frameWidth = Math.max(1, Math.min(width - 16, HOTBAR + 2 * (STATUS + leftWidth + 20)));
        int start = (width - frameWidth) / 2;
        boolean compact = center - start < STATUS + leftWidth + 20
            || width - start - center - HOTBAR < rightWidth + 16;
        int slotY = compact ? 47 : 32;
        int statusX = start + 10;
        int textX = statusX + 44;
        int textWidth = Math.max(1, Math.min(STATUS - 44, center - textX - 6));
        int leftX = compact ? center : center - leftWidth - 8;
        int rightX = compact ? center + HOTBAR - rightWidth : center + HOTBAR + 8;
        int navY = compact ? 14 : slotY + 4;
        if (!compact) frameWidth = rightX + rightWidth + 32 - start;
        return new NetworkDockLayout(
            new Rectangle(start, 8, frameWidth, 88),
            new Rectangle(statusX, 24, 40, 54),
            new Rectangle(textX + 4, 12, Math.max(1, textWidth - 8), 26),
            new Rectangle(textX, 39, textWidth, 38),
            new Rectangle(textX + 4, 78, Math.max(1, textWidth - 8), 13),
            new Rectangle(leftX, navY, leftWidth, BUTTON),
            new Rectangle(center, slotY, HOTBAR, 36),
            new Rectangle(rightX, navY, rightWidth, BUTTON));
    }

    /** A opção adicional vale somente dentro do preview multiplayer existente. */
    static boolean enabled() {
        return SpiritWindowStyle.previewEnabled() && Boolean.getBoolean("spiritgate.ui.preview.dock");
    }
}
