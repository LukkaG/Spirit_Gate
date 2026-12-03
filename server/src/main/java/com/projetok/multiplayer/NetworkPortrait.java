package com.projetok.multiplayer;

import com.projetok.prototype.DirectionalAnimation.Direction;
import com.projetok.prototype.rpg.CosmeticCatalog;
import java.awt.*;
import javax.swing.*;

/** Retrato em pixel art composto com o atlas e a aparência da sessão. */
final class NetworkPortrait extends JComponent {
    private final ClientSession client;
    private final NetworkPlayerVisuals visuals;
    private final CosmeticCatalog catalog;

    NetworkPortrait(ClientSession client,NetworkPlayerVisuals visuals,CosmeticCatalog catalog){
        this.client=client;
        this.visuals=visuals;
        this.catalog=catalog;
        setToolTipText("Aparência do personagem");
    }

    /** Usa o quadro frontal em repouso e preserva os pixels do atlas. */
    @Override protected void paintComponent(Graphics original){
        var g=GameHudStyle.graphics(original);
        try{
            int w=getWidth(),h=getHeight();
            GameHudStyle.panel(g,w,h,10);
            g.setColor(GameHudStyle.CYAN);
            g.drawOval(w/6,h*3/4,w*2/3,h/6);
            var view=client.view();
            var look=view.appearances().get(view.id());
            var selected=view.characterSelection();
            String race=look!=null?look.race():selected!=null?selected.race():"human";
            var selection=look!=null?new CosmeticCatalog.Selection(look.hair(),look.clothing()):
                selected!=null?new CosmeticCatalog.Selection(selected.hair(),selected.clothing()):CosmeticCatalog.Selection.none();
            if(visuals.sprites(race)!=null){
                double scale=Math.min(w,h)/70.0;
                g.translate(w/2.0,h*.86);
                g.scale(scale,scale);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                visuals.draw(g,race,catalog,selection,Direction.FRONT,0,false,0,1,0,0);
            }else GameHudStyle.glyph(g,GameHudStyle.Glyph.PROFILE,w/4,h/4,Math.min(w,h)/2);
        }finally{g.dispose();}
    }
}
