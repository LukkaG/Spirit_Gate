package com.projetok.multiplayer;

import com.projetok.domain.entity.GameEntity;
import com.projetok.domain.entity.Position;
import com.projetok.domain.movement.CollisionService;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Busca inicial de admissão SCALE; não é política de respawn ou de portais. */
final class ScaleSpawnSearch {
    static final int STEP=40,MAX_CANDIDATES=256;
    private record Offset(int x,int y){}
    private static final List<Offset> OFFSETS=offsets();
    private ScaleSpawnSearch(){}

    /** Mantém o prefixo horizontal e percorre anéis quadrados em ordem horária, sem duplicatas. */
    private static List<Offset> offsets(){
        var result=new LinkedHashSet<Offset>();
        for(int x:new int[]{0,40,-40,80,-80})result.add(new Offset(x,0));
        for(int r=1;result.size()<MAX_CANDIDATES;r++){
            for(int x=-r;x<=r;x++)result.add(new Offset(x*STEP,-r*STEP));
            for(int y=-r+1;y<=r;y++)result.add(new Offset(r*STEP,y*STEP));
            for(int x=r-1;x>=-r;x--)result.add(new Offset(x*STEP,r*STEP));
            for(int y=r-1;y>-r;y--)result.add(new Offset(-r*STEP,y*STEP));
        }
        return List.copyOf(new ArrayList<>(result).subList(0,MAX_CANDIDATES));
    }

    /** Ordem fixa e finita, útil também para verificar a capacidade de um mapa em laboratório. */
    static List<Position> candidates(Position origin){
        return OFFSETS.stream().map(o->new Position(origin.x()+o.x,origin.y()+o.y)).toList();
    }

    /** Recusa por ausência de apoio legal; não move nem ignora nenhum ocupante existente. */
    static Position find(GameEntity probe,Position origin,float radius,CollisionService.Space space){
        var collision=new CollisionService();
        for(var candidate:candidates(origin))if(collision.isFree(probe,candidate.x(),candidate.y(),radius,space))return candidate;
        return null;
    }
}
