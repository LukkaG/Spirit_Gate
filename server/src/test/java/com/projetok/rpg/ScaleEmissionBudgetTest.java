package com.projetok.rpg;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Guardas dos parâmetros usados na demonstração conservadora; amostra local não é benchmark de TPS. */
class ScaleEmissionBudgetTest {
    @Test void catalogFitsEmissionProofAndSixProfilesStayWithinFiniteStorage(){
        var catalog=RpgSkillCatalog.all();assertEquals(40,catalog.size());
        for(var skill:catalog){
            assertTrue(skill.range()<=320,skill.id());assertTrue(skill.mechanics().durationTicks()<=120,skill.id());
            assertTrue(skill.mechanics().hits()<=7,skill.id());assertTrue(skill.cooldownTicks()>=36,skill.id());
            for(var effect:skill.effects())if(effect.type()==RpgSkillCatalog.EffectType.BURN||effect.type()==RpgSkillCatalog.EffectType.BLEED){
                assertEquals(30,effect.intervalTicks());assertEquals(90,effect.durationTicks());
            }
        }
        for(int c:List.of(2,5,10,20,30,50)){
            int r=Math.max(512,256*c),l=Math.max(32,16+c),w=Math.max(c,16)+66;
            long upper4=(4L*257+1)*c*w+24L*c+12;
            long upper8=(8L*257+1)*c*w+24L*c+12;
            assertTrue(upper8>=upper4);assertTrue(upper4>400);
            var stream=new ScaleEventStream(new ScaleEventStream.Identity(UUID.randomUUID(),1,1),c,r,160*r,()->0);
            for(int id=1;id<=c;id++){stream.bind(id,id);stream.subscribe(id,id,0);}
            long started=System.nanoTime();ScaleEventStreamTest.visual(stream,4*r);long elapsed=System.nanoTime()-started;
            assertEquals(r,stream.retainedEvents());assertTrue(stream.retainedBytes()<=160*r);
            assertEquals(c,stream.lossCount());assertEquals(c,stream.losses().size());assertFalse(stream.promotionBlocked());
            System.out.println("SCALE004A1 budget C="+c+" L="+l+" R="+r+" upper4="+upper4+" upper8="+upper8
                    +" emit4Rns="+elapsed+" logicalBytes="+stream.retainedBytes());stream.close();
        }
    }
}
