package com.projetok.multiplayer;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Pinta bordas e centro em regiões independentes, em unidades lógicas Swing. */
final class UiNineSlice {
    private final BufferedImage image;
    private final int sourceEdge;
    private final int destinationEdge;

    /** Recebe cortes simétricos e uma espessura lógica para o destino. */
    UiNineSlice(BufferedImage image, int sourceEdge, int destinationEdge) {
        if (sourceEdge < 1 || sourceEdge > (Math.min(image.getWidth(), image.getHeight()) - 1) / 2
            || destinationEdge < 1) {
            throw new IllegalArgumentException("Cortes Nine-Slice inválidos");
        }
        this.image = image;
        this.sourceEdge = sourceEdge;
        this.destinationEdge = destinationEdge;
    }

    /** Conserva cantos quadrados e os reduz juntos quando o espaço exige. */
    void paint(Graphics2D graphics, int width, int height) {
        if (width <= 0 || height <= 0) return;
        int edge = Math.min(destinationEdge, Math.min(width, height) / 2);
        for (int row = 0; row < 3; row++) {
            int top = cut(row, height, edge);
            int bottom = cut(row + 1, height, edge);
            for (int column = 0; column < 3; column++) {
                int left = cut(column, width, edge);
                int right = cut(column + 1, width, edge);
                if (left == right || top == bottom) continue;
                graphics.drawImage(image, left, top, right, bottom,
                    cut(column, image.getWidth(), sourceEdge), cut(row, image.getHeight(), sourceEdge),
                    cut(column + 1, image.getWidth(), sourceEdge),
                    cut(row + 1, image.getHeight(), sourceEdge), null);
            }
        }
    }

    /** Converte o índice de uma divisão na coordenada correspondente. */
    private static int cut(int index, int length, int edge) {
        return switch (index) {
            case 0 -> 0;
            case 1 -> edge;
            case 2 -> length - edge;
            default -> length;
        };
    }
}
