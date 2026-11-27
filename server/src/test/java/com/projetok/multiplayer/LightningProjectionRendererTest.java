package com.projetok.multiplayer;

import com.projetok.domain.entity.Position;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;

/** Geometria e callback Java2D em memória; nenhum PNG, asset ou arquivo é gerado. */
class LightningProjectionRendererTest {
    private static PresentationConsumer.View view(double age){
        return new PresentationConsumer.View(null,List.of(new PresentationConsumer.Projection(new PresentationCutCodec.Key(1,1,1),new Position(140,300),age)),PresentationConsumer.Reason.NONE,0);
    }
    @ParameterizedTest @CsvSource({"0,0","7,0","7.999,0","8,1","15,1","16,2","23,2","24,3","31,3"})
    void exactPhaseBordersAndRadius(double age,int phase){
        var plan=LightningProjectionRenderer.plan(view(age),false);assertEquals(1,plan.size());var dash=plan.get(0);
        assertEquals(phase,dash.phase());assertFalse(dash.echoes().isEmpty());assertTrue(dash.echoes().size()<=4);
        for(var echo:dash.echoes()) {
            assertTrue(Float.isFinite(echo.position().x()));assertTrue(Float.isFinite(echo.position().y()));
            assertTrue(Math.hypot(echo.position().x()-140,echo.position().y()-300)<=110.001);
        }
        float[][] expected={{30,300,250,300},{140,190,140,410},{62.21825f,222.21825f,217.78175f,377.78175f},{217.78175f,222.21825f,62.21825f,377.78175f}};
        assertEquals(expected[phase][0],dash.from().x(),.001);assertEquals(expected[phase][1],dash.from().y(),.001);
        assertEquals(expected[phase][2],dash.to().x(),.001);assertEquals(expected[phase][3],dash.to().y(),.001);
    }

    @Test void skippedFramesNeverReplayPastSegmentsAndDeadlineDrawsNothing(){
        var first=LightningProjectionRenderer.plan(view(0),false);assertEquals(1,first.get(0).echoes().size());assertEquals(new Position(30,300),first.get(0).echoes().get(0).position());
        var late=LightningProjectionRenderer.plan(view(19),false);assertEquals(1,late.size());assertEquals(2,late.get(0).phase());
        assertEquals(late,LightningProjectionRenderer.plan(view(19),false));
        assertEquals(3,LightningProjectionRenderer.plan(view(31),false).get(0).phase());
        assertTrue(LightningProjectionRenderer.plan(view(32),false).isEmpty());
        assertTrue(LightningProjectionRenderer.plan(view(33),false).isEmpty());
        assertTrue(LightningProjectionRenderer.plan(view(Double.NaN),false).isEmpty());
        assertTrue(LightningProjectionRenderer.plan(view(-1),false).isEmpty());
    }

    @Test void reducedMotionIsStaticWithinPhaseAndNeverCallsMovingEcho(){
        var atStart=LightningProjectionRenderer.plan(view(16),true);
        assertEquals(atStart,LightningProjectionRenderer.plan(view(19),true));assertEquals(atStart,LightningProjectionRenderer.plan(view(23),true));
        assertTrue(atStart.get(0).echoes().isEmpty());assertNotEquals(atStart,LightningProjectionRenderer.plan(view(24),true));
        var renderer=new LightningProjectionRenderer();renderer.reducedMotion(true);
        renderer.echoRenderer((g,id,x,y)->fail("Reduced motion não desenha eco móvel"));
        var image=new BufferedImage(400,600,BufferedImage.TYPE_INT_ARGB);var g=image.createGraphics();
        try{renderer.draw(g,view(19));}finally{g.dispose();}
        assertTrue(java.util.Arrays.stream(image.getRGB(0,0,400,600,null,0,400)).anyMatch(pixel->(pixel>>>24)!=0));
    }

    @Test void twoAreasRemainIndependentWithAtMostEightEchoesAndNoPhysicalMutation(){
        var first=view(7).projections().get(0);
        var second=new PresentationConsumer.Projection(new PresentationCutCodec.Key(2,8,3),new Position(600,300),19);
        var both=new PresentationConsumer.View(null,List.of(first,second),PresentationConsumer.Reason.NONE,0);
        var plan=LightningProjectionRenderer.plan(both,false);assertEquals(2,plan.size());assertEquals(8,plan.stream().mapToInt(d->d.echoes().size()).sum());
        assertEquals(0,plan.get(0).phase());assertEquals(2,plan.get(1).phase());
        assertEquals(List.of(plan.get(1)),LightningProjectionRenderer.plan(new PresentationConsumer.View(null,List.of(second),PresentationConsumer.Reason.NONE,0),false));
        assertEquals(new Position(140,300),first.center());assertEquals(new Position(600,300),second.center());
        var newGeneration=new PresentationConsumer.Projection(new PresentationCutCodec.Key(1,2,1),new Position(700,400),0);
        var replacement=LightningProjectionRenderer.plan(new PresentationConsumer.View(null,List.of(newGeneration),PresentationConsumer.Reason.NONE,0),false);
        assertEquals(new Position(590,400),replacement.get(0).from());assertEquals(0,replacement.get(0).phase());
    }

    @Test void java2dCallbackCannotContaminateNextEchoOrOriginalGraphics(){
        var renderer=new LightningProjectionRenderer();var frame=view(7);var expected=LightningProjectionRenderer.plan(frame,false).get(0).echoes();
        var image=new BufferedImage(500,600,BufferedImage.TYPE_INT_ARGB);var g=image.createGraphics();
        try {
            g.translate(5,7);g.setClip(0,0,400,500);g.setComposite(AlphaComposite.SrcOver.derive(.8f));
            var transform=g.getTransform();var clip=g.getClipBounds();var composite=g.getComposite();var stroke=g.getStroke();
            var observed=new ArrayList<Position>();
            renderer.echoRenderer((echo,id,x,y)->{
                assertEquals(1,id);assertEquals(transform,echo.getTransform());observed.add(new Position(x,y));
                echo.setTransform(new AffineTransform());echo.setClip(0,0,1,1);echo.setComposite(AlphaComposite.Clear);
            });
            renderer.draw(g,frame);
            assertEquals(expected.stream().map(LightningProjectionRenderer.Echo::position).toList(),observed);
            assertEquals(transform,g.getTransform());assertEquals(clip,g.getClipBounds());assertEquals(composite,g.getComposite());assertEquals(stroke,g.getStroke());
        } finally {g.dispose();}
        assertTrue(java.util.Arrays.stream(image.getRGB(0,0,500,600,null,0,500)).anyMatch(pixel->(pixel>>>24)!=0));
    }

    @Test void staleDegradedAndEmptyViewsHaveNoResidualDrawings(){
        var renderer=new LightningProjectionRenderer();renderer.echoRenderer((g,id,x,y)->fail("Vista indisponível não desenha ecos"));
        var image=new BufferedImage(400,600,BufferedImage.TYPE_INT_ARGB);var g=image.createGraphics();
        try {
            for(var reason:List.of(PresentationConsumer.Reason.STALE,PresentationConsumer.Reason.DEGRADED,PresentationConsumer.Reason.DISCONNECTED,PresentationConsumer.Reason.INCONSISTENT))
                renderer.draw(g,new PresentationConsumer.View(null,view(19).projections(),reason,1));
            renderer.draw(g,new PresentationConsumer.View(null,List.of(),PresentationConsumer.Reason.NONE,0));
        }finally{g.dispose();}
        assertTrue(java.util.Arrays.stream(image.getRGB(0,0,400,600,null,0,400)).allMatch(pixel->pixel==0));
    }
}
