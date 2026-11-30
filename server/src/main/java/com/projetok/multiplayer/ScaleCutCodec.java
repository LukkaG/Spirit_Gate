package com.projetok.multiplayer;

import java.io.*;
import java.util.*;

/** Estado G/K/P SCALE completo; não usa os DTOs legados limitados a dois participantes. */
public final class ScaleCutCodec {
    private ScaleCutCodec() { }
    public record Actor(int id,long generation,int kind,String name,float x,float y,int hp,int maxHp,
            float energy,int coins,boolean boss,float facingX,float facingY,int flags) { }
    public record Roster(int actor,int participant,long generation) { }
    public record Active(int participant,long generation,long execution,float x,float y,long start,
            long deadline,long sample,long frontier) { }
    /** K tem relógio SCALE sem o teto histórico do DTO da aplicação7. */
    public record Skills(String hash,long tick,List<Integer> cooldowns,int sentrySeconds,boolean checkpoint) {
        public Skills {cooldowns=List.copyOf(cooldowns);if(hash==null||!hash.matches("[a-f0-9]{64}")||tick<0||cooldowns.size()!=5||cooldowns.stream().anyMatch(n->n<0||n>36000)||sentrySeconds<0||sentrySeconds>5)throw new IllegalArgumentException("K inválido");}
    }
    /** O estado privado pertence somente ao destinatário do cabeçalho. */
    public record State(List<Actor> actors,List<Protocol.Appearance> appearances,List<Protocol.QuestProgress> quests,
            GameplayProtocol.Sheet sheet,Skills skills,List<Roster> roster,List<Active> active) {
        public State {actors=List.copyOf(actors);appearances=List.copyOf(appearances);quests=List.copyOf(quests);roster=List.copyOf(roster);active=List.copyOf(active);}
    }
    private static void check(boolean valid)throws IOException {if(!valid)throw new IOException("Corte SCALE inválido");}
    private static int count(DataInputStream in,int cap)throws IOException {int n=in.readUnsignedByte();check(n<=cap);return n;}
    private static boolean bool(DataInputStream in)throws IOException {int n=in.readUnsignedByte();check(n<2);return n==1;}
    private static void actor(Actor a)throws IOException {
        check(a.id()>0&&a.generation()>0&&a.kind()>=0&&a.kind()<=2&&a.boss()==(a.kind()!=0)
                &&a.hp()>=0&&a.maxHp()>0&&a.hp()<=a.maxHp()&&a.maxHp()<=10000&&a.coins()>=0&&a.coins()<=1_000_000
                &&Float.isFinite(a.energy())&&a.energy()>=0&&a.energy()<=1000
                &&Float.isFinite(a.facingX())&&Float.isFinite(a.facingY())&&Math.hypot(a.facingX(),a.facingY())<=1.001
                &&a.flags()>=0&&a.flags()<=7&&a.x()>=18&&a.x()<=942&&a.y()>=18&&a.y()<=622);ScaleProtocol.point(a.x(),a.y());
    }
    /** Modified UTF privado permanece no layout aprovado; valida comprimento antes do array. */
    private static String modified(DataInputStream in,int cap,String grammar)throws IOException {
        int size=in.readUnsignedShort();check(size<=cap&&size<=in.available());byte[] bytes=in.readNBytes(size);
        var encoded=new ByteArrayOutputStream(size+2);var out=new DataOutputStream(encoded);out.writeShort(size);out.write(bytes);
        String value=new DataInputStream(new ByteArrayInputStream(encoded.toByteArray())).readUTF();
        check(value.indexOf(0)<0&&(grammar==null||value.matches(grammar)));
        for(int i=0;i<value.length();i++)check(!Character.isSurrogate(value.charAt(i)));
        var canonical=new ByteArrayOutputStream();new DataOutputStream(canonical).writeUTF(value);check(Arrays.equals(encoded.toByteArray(),canonical.toByteArray()));return value;
    }
    private static GameplayProtocol.Sheet sheet(DataInputStream in)throws IOException {
        var inventory=new TreeMap<String,Integer>();int n=count(in,20);String last="";
        for(int i=0;i<n;i++){String key=modified(in,34,"(?:[0-9]|1[0-9]):[a-z][a-z0-9_]{0,30}");check(key.compareTo(last)>0);last=key;inventory.put(key,in.readUnsignedByte());}
        var equipment=new TreeMap<String,String>();n=count(in,4);last="";
        for(int i=0;i<n;i++){String key=modified(in,9,"weapon|torso|legs|accessory");check(key.compareTo(last)>0);last=key;equipment.put(key,modified(in,31,ScaleProtocol.KEY));}
        var progress=new GameplayProtocol.Progress(in.readLong(),in.readInt(),in.readLong(),in.readInt(),in.readInt(),modified(in,31,ScaleProtocol.KEY));
        var abilities=new GameplayProtocol.Abilities(in.readInt(),in.readInt(),in.readInt(),in.readInt());
        return new GameplayProtocol.Sheet(inventory,equipment,progress,abilities,modified(in,600,null));
    }
    /** Decodifica todas as seções e cruza IDs, gerações, fronteira, hash e corpo físico. */
    public static State decode(byte[][] sections,ScaleProtocol.Part h,ScaleProtocol.Contract c)throws IOException {
        try{
            ScaleProtocol.validate(h,c);
            check(sections.length==3);for(int i=0;i<3;i++)check(sections[i]!=null&&sections[i].length>0&&sections[i].length<=c.maximum(i));
            var g=new DataInputStream(new ByteArrayInputStream(sections[0]));var actors=new ArrayList<Actor>();int n=count(g,c.capacity()+6),last=0;
            for(int i=0;i<n;i++){
                int id=g.readInt();long generation=g.readLong();int kind=g.readUnsignedByte();String name=ScaleProtocol.text(g,240,null);
                var a=new Actor(id,generation,kind,name,g.readFloat(),g.readFloat(),g.readInt(),g.readInt(),g.readFloat(),g.readInt(),bool(g),g.readFloat(),g.readFloat(),g.readUnsignedByte());
                check(id>last);last=id;actor(a);actors.add(a);
            }
            check(actors.stream().filter(a->a.kind()!=0).count()<=6);
            var appearances=new ArrayList<Protocol.Appearance>();n=count(g,c.capacity());last=0;
            for(int i=0;i<n;i++){
                int id=g.readInt();check(id>last);last=id;check(actors.stream().anyMatch(a->a.id()==id&&a.kind()==0));
                appearances.add(new Protocol.Appearance(id,ScaleProtocol.text(g,31,ScaleProtocol.KEY),ScaleProtocol.text(g,31,ScaleProtocol.KEY),ScaleProtocol.text(g,31,ScaleProtocol.KEY)));
            }
            check(g.readUnsignedByte()==0);var quests=new ArrayList<Protocol.QuestProgress>();n=count(g,8);String previous="";
            for(int i=0;i<n;i++){String key=ScaleProtocol.text(g,31,ScaleProtocol.KEY);check(key.compareTo(previous)>0);previous=key;quests.add(new Protocol.QuestProgress(key,ScaleProtocol.text(g,11,"UNAVAILABLE|AVAILABLE|ACTIVE|READY|COMPLETED"),g.readInt(),g.readInt()));}
            var sheet=sheet(g);check(g.available()==0);
            var k=new DataInputStream(new ByteArrayInputStream(sections[1]));String hash=modified(k,64,"[a-f0-9]{64}");long tick=k.readLong();
            check(hash.equals(HexFormat.of().formatHex(h.hash()))&&tick==h.tick()&&k.readUnsignedByte()==0);
            var cooldowns=new ArrayList<Integer>();for(int i=0;i<5;i++)cooldowns.add(k.readInt());int sentry=k.readUnsignedByte();boolean checkpoint=bool(k);check(k.available()==0);
            var skills=new Skills(hash,tick,cooldowns,sentry,checkpoint);
            var p=new DataInputStream(new ByteArrayInputStream(sections[2]));var roster=new ArrayList<Roster>();n=count(p,c.capacity());last=0;
            for(int i=0;i<n;i++){var r=new Roster(p.readInt(),p.readInt(),p.readLong());check(r.actor()==r.participant()&&r.actor()>last&&r.generation()>0);last=r.actor();
                check(actors.stream().anyMatch(a->a.id()==r.actor()&&a.kind()==0&&a.generation()==r.generation()));roster.add(r);}
            check(actors.stream().filter(a->a.kind()==0).count()==roster.size());
            var active=new ArrayList<Active>();n=count(p,c.capacity());check((h.flags()&2)==0||n==0);last=0;
            for(int i=0;i<n;i++){
                var a=new Active(p.readInt(),p.readLong(),p.readLong(),p.readFloat(),p.readFloat(),p.readLong(),p.readLong(),p.readLong(),p.readLong());
                check(a.participant()>last&&a.execution()>0&&a.start()>=0&&a.start()<=Long.MAX_VALUE-32&&a.deadline()==a.start()+32
                        &&a.sample()>=a.start()&&a.sample()<a.deadline()&&a.frontier()>0&&a.frontier()<=h.frontier());last=a.participant();ScaleProtocol.point(a.x(),a.y());
                check(roster.stream().anyMatch(r->r.participant()==a.participant()&&r.generation()==a.generation()));
                check(actors.stream().anyMatch(v->v.id()==a.participant()&&v.hp()>0&&v.x()==a.x()&&v.y()==a.y()));active.add(a);
            }
            check(p.available()==0);return new State(actors,appearances,quests,sheet,skills,roster,active);
        }catch(IllegalArgumentException bad){throw new IOException("Seção SCALE malformada",bad);}
    }
    /** Escrita canônica seguida da mesma validação cruzada usada para bytes recebidos. */
    public static byte[][] encode(State s,ScaleProtocol.Part h,ScaleProtocol.Contract c)throws IOException {
        check(s.actors().size()<=c.capacity()+6&&s.appearances().size()<=c.capacity()&&s.quests().size()<=8&&s.roster().size()<=c.capacity()&&s.active().size()<=c.capacity());
        var gb=new ByteArrayOutputStream();var g=new DataOutputStream(gb);g.writeByte(s.actors().size());
        for(var a:s.actors()){
            actor(a);
            g.writeInt(a.id());g.writeLong(a.generation());g.writeByte(a.kind());ScaleProtocol.text(g,a.name(),240,null);
            g.writeFloat(a.x());g.writeFloat(a.y());g.writeInt(a.hp());g.writeInt(a.maxHp());g.writeFloat(a.energy());g.writeInt(a.coins());g.writeBoolean(a.boss());g.writeFloat(a.facingX());g.writeFloat(a.facingY());g.writeByte(a.flags());
        }
        g.writeByte(s.appearances().size());for(var a:s.appearances()){g.writeInt(a.id());ScaleProtocol.text(g,a.race(),31,ScaleProtocol.KEY);ScaleProtocol.text(g,a.hair(),31,ScaleProtocol.KEY);ScaleProtocol.text(g,a.clothing(),31,ScaleProtocol.KEY);}
        g.writeByte(0);g.writeByte(s.quests().size());for(var q:s.quests()){ScaleProtocol.text(g,q.id(),31,ScaleProtocol.KEY);ScaleProtocol.text(g,q.state(),11,null);g.writeInt(q.progress());g.writeInt(q.required());}
        GameplayProtocol.writeSheet(g,s.sheet());var kb=new ByteArrayOutputStream();var k=new DataOutputStream(kb);k.writeUTF(s.skills().hash());k.writeLong(s.skills().tick());k.writeByte(0);
        for(int cooldown:s.skills().cooldowns())k.writeInt(cooldown);k.writeByte(s.skills().sentrySeconds());k.writeBoolean(s.skills().checkpoint());
        var pb=new ByteArrayOutputStream();var p=new DataOutputStream(pb);p.writeByte(s.roster().size());for(var r:s.roster()){p.writeInt(r.actor());p.writeInt(r.participant());p.writeLong(r.generation());}
        p.writeByte(s.active().size());for(var a:s.active()){p.writeInt(a.participant());p.writeLong(a.generation());p.writeLong(a.execution());p.writeFloat(a.x());p.writeFloat(a.y());p.writeLong(a.start());p.writeLong(a.deadline());p.writeLong(a.sample());p.writeLong(a.frontier());}
        byte[][] result={gb.toByteArray(),kb.toByteArray(),pb.toByteArray()};decode(result,h,c);return result;
    }
    public static List<ScaleProtocol.Part> split(byte[][] sections,ScaleProtocol.Part h,ScaleProtocol.Contract c)throws IOException {
        decode(sections,h,c);var parts=new ArrayList<ScaleProtocol.Part>();
        for(int section=0;section<3;section++){byte[] bytes=sections[section];int count=(bytes.length+3970)/3971;
            for(int index=0;index<count;index++){var part=new ScaleProtocol.Part(h.identity(),h.cut(),h.tick(),h.frontier(),h.hash(),h.region(),h.flags(),h.reason(),section,index,count,bytes.length,h.destination(),Arrays.copyOfRange(bytes,index*3971,Math.min(bytes.length,(index+1)*3971)));ScaleProtocol.validate(part,c);parts.add(part);}}
        return List.copyOf(parts);
    }
}
