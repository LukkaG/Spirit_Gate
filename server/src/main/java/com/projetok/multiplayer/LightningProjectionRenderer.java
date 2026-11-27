package com.projetok.multiplayer;

import com.projetok.domain.entity.Position;
import com.projetok.rpg.RpgSkillCatalog;
import java.awt.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.List;

/** Quatro segmentos decorativos da execução recebida. Nenhuma posição é escrita no ator físico. */
public final class LightningProjectionRenderer {
    /** Um eco reaproveita corpo/cosméticos já carregados; alfa e posição pertencem só ao desenho. */
    public record Echo(Position position,float alpha) { }
    /** Somente a fase corrente existe: não há fila de segmentos perdidos para reexecutar. */
    public record Dash(int participant,Position center,int phase,Position from,Position to,List<Echo> echoes,boolean reduced) {
        public Dash {echoes=List.copyOf(echoes);}
    }
    private static final double[] ANGLES={0,Math.PI/2,Math.PI/4,3*Math.PI/4};
    private NetworkSkillPresentation.EchoRenderer echoRenderer;
    private boolean reducedMotion;

    /** Instala callback de sprites em cache; não carrega nem transforma imagens. */
    public void echoRenderer(NetworkSkillPresentation.EchoRenderer value){echoRenderer=value;}
    /** Preferência só altera apresentação; reduced usa um flash estático por fase. */
    public void reducedMotion(boolean value){reducedMotion=value;}

    /** Geometria pura, limitada a dois atores e quatro ecos por ator, dentro do raio configurado. */
    public static List<Dash> plan(PresentationConsumer.View view,boolean reduced){
        if(view==null||view.reason()!=PresentationConsumer.Reason.NONE||view.projections().size()>2)return List.of();
        int radius=RpgSkillCatalog.get("thunder_5").radius();var result=new ArrayList<Dash>();
        for(var projection:view.projections()) {
            double age=projection.ageTicks();if(!Double.isFinite(age)||age<0||age>=32)continue;
            int phase=(int)(age/8);double x=Math.cos(ANGLES[phase]),y=Math.sin(ANGLES[phase]);
            var center=projection.center();
            var from=new Position((float)(center.x()-radius*x),(float)(center.y()-radius*y));
            var to=new Position((float)(center.x()+radius*x),(float)(center.y()+radius*y));
            var echoes=new ArrayList<Echo>();
            if(!reduced) {
                double progress=(age-phase*8)/8;
                for(int i=0;i<4;i++) {
                    double position=progress-i*.08;if(position<0)break;
                    double distance=radius*(2*position-1);
                    echoes.add(new Echo(new Position((float)(center.x()+distance*x),(float)(center.y()+distance*y)),.62f-i*.13f));
                }
            }
            result.add(new Dash(projection.key().participant(),center,phase,from,to,echoes,reduced));
        }
        return List.copyOf(result);
    }

    /** Desenha somente o plano atual, com gráficos isolados por camada e por callback. */
    public void draw(Graphics2D original,PresentationConsumer.View view){
        int radius=RpgSkillCatalog.get("thunder_5").radius();
        for(var dash:plan(view,reducedMotion)) {
            var g=(Graphics2D)original.create();
            try {
                var center=dash.center();g.setColor(new Color(255,190,45,18));
                g.fill(new Ellipse2D.Float(center.x()-radius,center.y()-radius,radius*2,radius*2));
                g.setColor(new Color(255,211,91,150));g.setStroke(new BasicStroke(1.5f));
                g.draw(new Ellipse2D.Float(center.x()-radius,center.y()-radius,radius*2,radius*2));
                g.setColor(new Color(255,225,130,dash.reduced()?130:80));g.setStroke(new BasicStroke(dash.reduced()?3:2));
                g.draw(new Line2D.Float(dash.from().x(),dash.from().y(),dash.to().x(),dash.to().y()));
                if(dash.reduced()){g.fill(new Ellipse2D.Float(center.x()-5,center.y()-5,10,10));continue;}
                for(var pose:dash.echoes()) {
                    var echo=(Graphics2D)g.create();
                    try {
                        echo.setComposite(AlphaComposite.SrcOver.derive(pose.alpha()));
                        echo.setColor(new Color(170,235,255));echo.fill(new Ellipse2D.Float(pose.position().x()-4,pose.position().y()-4,8,8));
                        if(echoRenderer!=null)echoRenderer.draw(echo,dash.participant(),pose.position().x(),pose.position().y());
                    }finally {echo.dispose();}
                }
            }finally {g.dispose();}
        }
    }
}
