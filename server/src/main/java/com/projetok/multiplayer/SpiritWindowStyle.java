package com.projetok.multiplayer;

import java.awt.BasicStroke;
import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.TexturePaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/** Paleta e moldura angular do piloto visual de Missões. */
final class SpiritWindowStyle {
    static final Color TEXT = new Color(0xEAF6FF);
    static final Color CYAN = new Color(0x6CDEFF);
    static final Color SELECTION = new Color(0x12334F);
    private static final Color OCEAN_BLUE = new Color(0x247DAD);
    private static final Color NEON = new Color(0x00BFFF);
    private static final Color SURFACE_TOP = new Color(11, 29, 50, 240);
    private static final Color SURFACE_BOTTOM = new Color(6, 15, 29, 229);
    private static final Color ART_SURFACE_TOP = new Color(11, 29, 50, 247);
    private static final Color ART_SURFACE_BOTTOM = new Color(6, 15, 29, 242);
    private static final Color HALO = new Color(0, 191, 255, 43);
    private static final BasicStroke HALO_STROKE = new BasicStroke(5, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final BasicStroke OUTLINE_STROKE = new BasicStroke(1);
    private static final BasicStroke ACCENT_STROKE = new BasicStroke(2);
    private static final int MAX_CACHED_PIXELS = 1_200_000;
    private static final boolean CACHE_DISABLED = Boolean.getBoolean("spiritgate.ui.art.cache.disabled");

    private final Path2D outline = new Path2D.Float();
    private final Path2D accents = new Path2D.Float();
    private int width;
    private int height;
    private GradientPaint surface;
    private final UiNineSlice frame;
    private final TexturePaint texture;
    private final UiNineSlice glow;
    private BufferedImage composition;
    private RenderingHints compositionHints;
    private Projection projection;

    /** Descreve a grade física e a fase subpixel da origem lógica. */
    private record Projection(double scaleX, double scaleY, double phaseX, double phaseY,
                              int rasterWidth, int rasterHeight) {
    }

    /** Mantém o desenho programático nas superfícies sem moldura artística dedicada. */
    SpiritWindowStyle() {
        this(false);
    }

    /** Resolve a arte opcional durante a montagem da janela, antes da pintura. */
    SpiritWindowStyle(boolean useWindowArt) {
        boolean loadArt = useWindowArt && !Boolean.getBoolean("spiritgate.ui.art.disabled");
        frame = loadArt ? slice(UiArtAssets.Asset.WINDOW_FRAME) : null;
        BufferedImage textureImage = frame == null ? null : UiArtAssets.Asset.WINDOW_TEXTURE.image();
        texture = textureImage == null ? null : new TexturePaint(textureImage,
            new Rectangle(0, 0, textureImage.getWidth() / 2, textureImage.getHeight() / 2));
        glow = frame == null ? null : slice(UiArtAssets.Asset.WINDOW_GLOW);
    }

    /** Converte 32 pixels de origem em 16 unidades lógicas por canto. */
    private static UiNineSlice slice(UiArtAssets.Asset asset) {
        return asset.image() == null ? null : new UiNineSlice(asset.image(), 32, 16);
    }

    /** Habilita a aparência Alpha-UI neste processo, com retorno ao padrão ao reiniciar. */
    /** Monta a navegação lateral e mantém a rolagem independente por seção. */
    static void navigation(javax.swing.JPanel parent,String[] labels,javax.swing.JComponent... sections) {
        var cards=new javax.swing.JPanel(new java.awt.CardLayout());
        var rail=new javax.swing.JPanel(new java.awt.GridLayout(0,1,0,5));
        var group=new javax.swing.ButtonGroup();
        for(int i=0;i<labels.length;i++){
            String id=labels[i];
            var page=new SectionPage();
            page.add(sections[i],java.awt.BorderLayout.NORTH);
            var scroll=new javax.swing.JScrollPane(page);
            scroll.setHorizontalScrollBarPolicy(javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
            cards.add(scroll,id);
            var button=new javax.swing.JToggleButton(id,i==0);
            button.setOpaque(false);
            button.setRolloverEnabled(true);
            group.add(button);
            button.addActionListener(e->((java.awt.CardLayout)cards.getLayout()).show(cards,id));
            rail.add(button);
        }
        var sidebar=new javax.swing.JPanel(new java.awt.BorderLayout());
        sidebar.add(rail,java.awt.BorderLayout.NORTH);
        parent.add(sidebar,java.awt.BorderLayout.WEST);
        parent.add(cards,java.awt.BorderLayout.CENTER);
    }

    /** Acompanha a largura da janela e deixa a altura crescer para a rolagem. */
    private static final class SectionPage extends javax.swing.JPanel implements javax.swing.Scrollable {
        SectionPage(){
            super(new BorderLayout());
            setBorder(javax.swing.BorderFactory.createEmptyBorder(8,8,8,8));
        }
        @Override public Dimension getPreferredScrollableViewportSize(){return getPreferredSize();}
        @Override public int getScrollableUnitIncrement(Rectangle area,int orientation,int direction){return 18;}
        @Override public int getScrollableBlockIncrement(Rectangle area,int orientation,int direction){return Math.max(18,area.height-18);}
        @Override public boolean getScrollableTracksViewportWidth(){return true;}
        @Override public boolean getScrollableTracksViewportHeight(){return false;}
    }

    static boolean previewEnabled() {
        return Boolean.getBoolean("spiritgate.ui.preview");
    }

    /** Desenha um slot visual, inclusive uma posição vazia sem alvo de clique. */
    static void paintSlot(Graphics2D graphics, int x, int y, int size) {
        if (size < 4) return;
        graphics.setColor(SURFACE_BOTTOM);
        graphics.fillRect(x, y, size, size);
        graphics.setColor(OCEAN_BLUE);
        graphics.drawRect(x, y, size - 1, size - 1);
    }

    /** Pinta a superfície translúcida e reaproveita a geometria entre repinturas. */
    void paint(Graphics2D graphics, int width, int height) {
        if (width < 24 || height < 24) return;
        if (width != this.width || height != this.height) resize(width, height);
        if (frame != null && !CACHE_DISABLED) {
            var current = projection(graphics, width, height);
            if (current != null && current.equals(projection)) {
                paintComposition(graphics, current, width, height);
                return;
            }
            composition = null;
            compositionHints = null;
            projection = current;
        }
        paintLayers(graphics, width, height);
    }

    /** Resolve o raster físico somente para escala positiva e SrcOver padrão. */
    private static Projection projection(Graphics2D graphics, int width, int height) {
        if (!AlphaComposite.SrcOver.equals(graphics.getComposite())) return null;
        var transform = graphics.getTransform();
        double sx = transform.getScaleX(), sy = transform.getScaleY();
        if (transform.getShearX() != 0 || transform.getShearY() != 0
            || sx < 1 || sy < 1 || sx > 2 || sy > 2) return null;
        double px = transform.getTranslateX() - Math.floor(transform.getTranslateX());
        double py = transform.getTranslateY() - Math.floor(transform.getTranslateY());
        int rasterWidth = (int) Math.ceil(width * sx + px);
        int rasterHeight = (int) Math.ceil(height * sy + py);
        if ((long) rasterWidth * rasterHeight > MAX_CACHED_PIXELS) return null;
        return new Projection(sx, sy, px, py, rasterWidth, rasterHeight);
    }

    /** Retém somente a composição estática do tamanho atual, após uma pintura estável. */
    private void paintComposition(Graphics2D graphics, Projection target, int width, int height) {
        var hints = graphics.getRenderingHints();
        if (composition == null || !hints.equals(compositionHints)) {
            var layer = new BufferedImage(target.rasterWidth(), target.rasterHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
            var staging = layer.createGraphics();
            try {
                staging.setRenderingHints(hints);
                staging.translate(target.phaseX(), target.phaseY());
                staging.scale(target.scaleX(), target.scaleY());
                paintLayers(staging, width, height);
            } finally {
                staging.dispose();
            }
            composition = layer;
            compositionHints = hints;
        }
        var rasterToLogical = new AffineTransform(1 / target.scaleX(), 0, 0, 1 / target.scaleY(),
            -target.phaseX() / target.scaleX(), -target.phaseY() / target.scaleY());
        graphics.drawImage(composition, rasterToLogical, null);
    }

    /** Pinta o fundo e as camadas decorativas em ordem de composição. */
    private void paintLayers(Graphics2D graphics, int width, int height) {
        graphics.setPaint(surface);
        graphics.fill(outline);
        if (frame != null) {
            paintArt(graphics, width, height);
            return;
        }
        graphics.setStroke(HALO_STROKE);
        graphics.setColor(HALO);
        graphics.draw(accents);
        graphics.setStroke(OUTLINE_STROKE);
        graphics.setColor(OCEAN_BLUE);
        graphics.draw(outline);
        graphics.setStroke(ACCENT_STROKE);
        graphics.setColor(NEON);
        graphics.draw(accents);
        graphics.setStroke(OUTLINE_STROKE);
        graphics.setColor(CYAN);
        graphics.draw(accents);
    }

    /** Compõe textura recortada, borda com cantos e brilho atrás dos filhos Swing. */
    private void paintArt(Graphics2D graphics, int width, int height) {
        if (texture != null) {
            graphics.setPaint(texture);
            graphics.fill(outline);
        }
        frame.paint(graphics, width, height);
        if (glow != null) glow.paint(graphics, width, height);
    }

    /** Recalcula os recortes dentro da área disponível após redimensionar. */
    private void resize(int width, int height) {
        composition = null;
        compositionHints = null;
        projection = null;
        this.width = width;
        this.height = height;
        surface = new GradientPaint(0, 0, frame == null ? SURFACE_TOP : ART_SURFACE_TOP,
            0, height, frame == null ? SURFACE_BOTTOM : ART_SURFACE_BOTTOM);
        int left = 4, right = width - 5, top = 4, bottom = height - 5;
        int cut = Math.min(14, Math.min(width, height) / 4);
        int edge = Math.min(width / 3, 108);
        int side = Math.min(height / 3, 44);
        outline.reset();
        outline.moveTo(left + cut, top);
        outline.lineTo(right - cut, top);
        outline.lineTo(right, top + cut);
        outline.lineTo(right, bottom - cut);
        outline.lineTo(right - cut, bottom);
        outline.lineTo(left + cut, bottom);
        outline.lineTo(left, bottom - cut);
        outline.lineTo(left, top + cut);
        outline.closePath();

        accents.reset();
        accents.moveTo(left, top + side);
        accents.lineTo(left, top + cut);
        accents.lineTo(left + cut, top);
        accents.lineTo(left + edge, top);
        accents.moveTo(right, bottom - side);
        accents.lineTo(right, bottom - cut);
        accents.lineTo(right - cut, bottom);
        accents.lineTo(right - edge, bottom);
    }
}
