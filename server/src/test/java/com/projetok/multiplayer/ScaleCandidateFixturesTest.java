package com.projetok.multiplayer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Fixtures estruturais candidatas SCALE-001, exclusivamente em memória.
 * Não são DTOs, layout wire, golden bytes, prova de heap ou codec SCALE.
 */
class ScaleCandidateFixturesTest {
    private record Block(String kind,int ordinal,int budget) {}
    private record Fixture(List<Block> g,List<Block> k,List<Block> p,int slots) {
        int bytes(List<Block> section){return section.stream().mapToInt(Block::budget).sum();}
        int fragments(List<Block> section){return (bytes(section)+3970)/3971;}
        int frames(){return fragments(g)+fragments(k)+fragments(p);}
    }

    /** Materializa contagens máximas por seção, sem atribuir campos a bytes ainda não aprovados. */
    private static Fixture candidate(int capacity) {
        if(capacity<2||capacity>50)throw new IllegalArgumentException("C candidato: 2..50");
        var g=new ArrayList<Block>();var k=new ArrayList<Block>();var p=new ArrayList<Block>();
        g.add(new Block("base-G-legada",0,5297));
        add(g,"ator-adicional",capacity-2,279);add(g,"aparencia-adicional",capacity-2,100);
        add(g,"evento-adicional",4*capacity,53);
        k.add(new Block("base-K-legada",0,1201));add(k,"evento-adicional",2*capacity,69);
        p.add(new Block("contagens",0,3));add(p,"roster",capacity,16);add(p,"ativo",capacity,60);
        add(p,"recibo",16+capacity,38);
        return new Fixture(List.copyOf(g),List.copyOf(k),List.copyOf(p),16+capacity);
    }
    private static void add(List<Block> blocks,String kind,int count,int size) {
        for(int i=0;i<count;i++)blocks.add(new Block(kind,i,size));
    }

    @Test void candidateSectionsMatchInventoriedProfilesAndAbsoluteCaps() {
        int[][] profiles={
                {2,5721,1477,839,4,8553}, {5,7494,1891,1181,4,11082},
                {10,10449,2581,1751,5,15426}, {20,16359,3961,2891,7,24114},
                {30,22269,5341,4031,10,32931}, {50,34089,8101,6311,14,50307}};
        for(var row:profiles) {
            var fixture=candidate(row[0]);
            assertEquals(row[1],fixture.bytes(fixture.g));assertEquals(row[2],fixture.bytes(fixture.k));
            assertEquals(row[3],fixture.bytes(fixture.p));assertEquals(row[4],fixture.frames());
            int logical=fixture.bytes(fixture.g)+fixture.bytes(fixture.k)+fixture.bytes(fixture.p);
            assertEquals(row[5],logical+fixture.frames()*129);
            assertTrue(logical<=65536);assertTrue(fixture.frames()<=18);
            assertTrue(fixture.fragments(fixture.g)<=12);assertTrue(fixture.fragments(fixture.k)<=3);
            assertTrue(fixture.fragments(fixture.p)<=3);
            assertEquals(16+row[0],fixture.slots);
        }
        assertThrows(IllegalArgumentException.class,()->candidate(1));
        assertThrows(IllegalArgumentException.class,()->candidate(51));
    }

    @Test void simultaneousTerminalsReuseReservedSlotsInEveryCandidateCapacity() {
        for(int capacity=2;capacity<=50;capacity++) {
            var fixture=candidate(capacity);
            var terminals=new HashSet<String>();var active=new HashSet<String>();
            for(int i=0;i<16;i++)terminals.add("authority/context/old/"+i);
            for(int i=0;i<capacity;i++)active.add("authority/context/new/"+i);
            var reserved=new HashSet<>(terminals);reserved.addAll(active);
            assertEquals(fixture.slots,reserved.size());
            terminals.addAll(active);active.clear();
            assertEquals(reserved,terminals,"Conversão simultânea não precisa de slot adicional");
            var ledger=new ArrayList<java.util.Set<String>>();
            for(int i=0;i<32;i++)ledger.add(java.util.Set.copyOf(terminals));
            assertEquals(32*fixture.slots,ledger.stream().mapToInt(java.util.Set::size).sum());
        }
    }
}
