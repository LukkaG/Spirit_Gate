package com.projetok.multiplayer;

import java.io.*;
import java.util.*;
import com.projetok.rpg.ScaleEventStream;
import com.projetok.rpg.RpgSkillEngine;
import com.projetok.rpg.SharedRpgEncounter;

/** Páginas finitas dos dois canais independentes; não aplica dano nem produz recibos. */
public final class ScalePageCodec {
    private ScalePageCodec() { }
    /** Fato de execução com versão local, centro e relógio do mundo autoritativo. */
    public record Lifecycle(int participant,long generation,long execution,long sample,int phase,int reason,
            int version,String region,String domain,float x,float y,long start,long deadline) { }
    /** Payload visual e combate preservam os campos originais em estruturas imutáveis. */
    public record Visual(long source,String skill,float fromX,float fromY,float x,float y) { }
    public record Combat(long source,int type,int enemy,long generation,int amount) { }
    /** Exclusão autoritativa sem origem, relógio ou payload de gameplay de outra região. */
    public record NotDestined(long through) { }
    public record Event(long sequence,long tick,int participant,long generation,int kind,Object payload) { }
    public static long through(Event e){return e.kind()==3?((NotDestined)e.payload()).through():e.sequence();}
    public record Page(ScaleProtocol.Identity identity,ScaleProtocol.Destination destination,long after,
            long through,long head,List<Event> events,List<Lifecycle> terminals,boolean terminal) {
        public Page {events=List.copyOf(events);terminals=List.copyOf(terminals);}
    }
    private static void check(boolean valid)throws IOException {if(!valid)throw new IOException("Página SCALE inválida");}
    private static void lifecycle(DataOutputStream out,Lifecycle e,boolean terminal)throws IOException {
        check(e.participant()>0&&e.generation()>0&&e.execution()>0&&e.phase()>=0&&e.phase()<=2
                &&e.reason()>=0&&e.reason()<=4&&e.version()==(e.phase()==0?1:2)
                &&(e.phase()==2?e.reason()!=0:e.reason()==0)&&(!terminal||e.phase()!=0));
        check(e.start()>=0&&e.start()<=Long.MAX_VALUE-32&&e.deadline()==e.start()+32
                &&e.sample()>=e.start()&&(e.phase()!=0||e.sample()<e.deadline())
                &&(e.phase()!=1||e.sample()==e.deadline()));ScaleProtocol.point(e.x(),e.y());
        if(terminal){out.writeInt(e.participant());out.writeLong(e.generation());out.writeLong(e.execution());out.writeLong(e.sample());}
        else out.writeLong(e.execution());
        out.writeByte(e.phase());out.writeByte(e.reason());out.writeByte(e.version());
        ScaleProtocol.text(out,e.region(),7,"forest|village");ScaleProtocol.text(out,e.domain(),32,"[a-z][a-z0-9_]{0,31}");
        out.writeFloat(e.x());out.writeFloat(e.y());out.writeLong(e.start());out.writeLong(e.deadline());if(!terminal)out.writeLong(e.sample());
    }
    private static Lifecycle lifecycle(DataInputStream in,boolean terminal,int participant,long generation)throws IOException {
        if(terminal){participant=in.readInt();generation=in.readLong();}
        long execution=in.readLong(),sample=terminal?in.readLong():0;int phase=in.readUnsignedByte(),reason=in.readUnsignedByte(),version=in.readUnsignedByte();
        String region=ScaleProtocol.text(in,7,"forest|village"),domain=ScaleProtocol.text(in,32,"[a-z][a-z0-9_]{0,31}");
        float x=in.readFloat(),y=in.readFloat();long start=in.readLong(),deadline=in.readLong();if(!terminal)sample=in.readLong();
        var e=new Lifecycle(participant,generation,execution,sample,phase,reason,version,region,domain,x,y,start,deadline);
        lifecycle(new DataOutputStream(OutputStream.nullOutputStream()),e,terminal);return e;
    }
    private static void event(DataOutputStream out,Event e)throws IOException {
        check(e.sequence()>0&&e.tick()>=0&&e.participant()>0&&e.generation()>0&&e.kind()>=0&&e.kind()<=3);
        out.writeLong(e.sequence());out.writeLong(e.tick());out.writeInt(e.participant());out.writeLong(e.generation());out.writeByte(e.kind());
        switch(e.kind()){
            case 0->{check(e.payload() instanceof Visual);var v=(Visual)e.payload();check(v.source()>0);ScaleProtocol.point(v.fromX(),v.fromY());ScaleProtocol.point(v.x(),v.y());
                out.writeLong(v.source());ScaleProtocol.text(out,v.skill(),31,ScaleProtocol.KEY);out.writeFloat(v.fromX());out.writeFloat(v.fromY());out.writeFloat(v.x());out.writeFloat(v.y());}
            case 1->{check(e.payload() instanceof Combat);var c=(Combat)e.payload();check(c.source()>0&&c.type()>=1&&c.type()<=4&&c.enemy()>0&&c.generation()>0&&c.amount()>=0);
                out.writeLong(c.source());out.writeByte(c.type());out.writeInt(c.enemy());out.writeLong(c.generation());out.writeInt(c.amount());}
            case 2->{check(e.payload() instanceof Lifecycle);var l=(Lifecycle)e.payload();check(l.participant()==e.participant()&&l.generation()==e.generation()&&l.sample()==e.tick());lifecycle(out,l,false);}
            case 3->{check(e.payload() instanceof NotDestined&&e.tick()==0);long end=((NotDestined)e.payload()).through();check(end>=e.sequence());out.writeLong(end);}
            default->throw new IOException("Kind inválido");
        }
    }
    private static Event event(DataInputStream in)throws IOException {
        long sequence=in.readLong(),tick=in.readLong();int participant=in.readInt();long generation=in.readLong();int kind=in.readUnsignedByte();Object payload=switch(kind){
            case 0->new Visual(in.readLong(),ScaleProtocol.text(in,31,ScaleProtocol.KEY),in.readFloat(),in.readFloat(),in.readFloat(),in.readFloat());
            case 1->new Combat(in.readLong(),in.readUnsignedByte(),in.readInt(),in.readLong(),in.readInt());
            case 2->lifecycle(in,false,participant,generation);case 3->new NotDestined(in.readLong());default->throw new IOException("Kind inválido");};
        var result=new Event(sequence,tick,participant,generation,kind,payload);event(new DataOutputStream(OutputStream.nullOutputStream()),result);return result;
    }
    /** Serializa somente páginas contíguas e até 24 fatos; terminais nunca carregam cursor de eventos. */
    public static byte[] encode(Page p,ScaleProtocol.Contract contract)throws IOException {
        check(p.identity().equals(contract.identity())&&p.destination()!=null&&p.head()>=0&&p.after()>=0&&p.through()>=p.after()&&p.through()<=p.head());
        check(p.events().size()<=24&&p.terminals().size()<=24&&(p.terminal()?p.events().isEmpty()&&p.after()==0&&p.through()==0:p.terminals().isEmpty()));
        var payload=new ByteArrayOutputStream();var data=new DataOutputStream(payload);long sequence=p.after();var keys=new HashSet<String>();
        for(Event e:p.events()){check(sequence<Long.MAX_VALUE&&e.sequence()==sequence+1);int before=payload.size();event(data,e);sequence=through(e);
            check(sequence<=p.head()&&(e.kind()!=3||e.participant()==p.destination().participant()&&e.generation()==p.destination().generation()));check(payload.size()-before<=160);}
        check(p.terminal()||sequence==p.through());
        for(Lifecycle e:p.terminals()){check(keys.add(e.participant()+":"+e.generation()+":"+e.execution()));int before=payload.size();lifecycle(data,e,true);check(payload.size()-before<=96);}
        var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);out.writeByte(1);out.writeByte(p.terminal()?39:36);out.writeShort(1);out.writeShort(ScaleProtocol.REVISION);
        var i=p.identity();out.writeLong(i.authority().getMostSignificantBits());out.writeLong(i.authority().getLeastSignificantBits());out.writeLong(i.context());out.writeLong(i.generation());
        out.writeInt(p.destination().participant());out.writeLong(p.destination().generation());out.writeLong(p.after());out.writeLong(p.through());
        out.writeShort(p.terminal()?p.terminals().size():p.events().size());out.writeInt(payload.size());out.writeLong(p.head());out.write(payload.toByteArray());
        check(bytes.size()<=(p.terminal()?2384:3920));return bytes.toByteArray();
    }
    /** Comprimentos e contexto são checados antes de criar listas de registros. */
    public static Page decode(byte[] body,ScaleProtocol.Contract contract,ScaleProtocol.Destination expected)throws IOException {
        try{
            check(body.length>=80&&body.length<=3920);var in=new DataInputStream(new ByteArrayInputStream(body));check(in.readUnsignedByte()==1);
            int opcode=in.readUnsignedByte();check((opcode==36||opcode==39)&&in.readUnsignedShort()==1&&in.readUnsignedShort()==ScaleProtocol.REVISION);
            var i=new ScaleProtocol.Identity(new UUID(in.readLong(),in.readLong()),in.readLong(),in.readLong());check(i.equals(contract.identity()));
            var d=new ScaleProtocol.Destination(in.readInt(),in.readLong());check(expected==null||expected.equals(d));
            long after=in.readLong(),through=in.readLong();int count=in.readUnsignedShort();long length=Integer.toUnsignedLong(in.readInt());long head=in.readLong();
            check(count<=24&&length==in.available()&&length<=count*(opcode==39?96L:160L));
            var events=new ArrayList<Event>(count);var terminals=new ArrayList<Lifecycle>(count);
            for(int n=0;n<count;n++){int before=in.available();if(opcode==36)events.add(event(in));else terminals.add(lifecycle(in,true,0,0));check(before-in.available()<=(opcode==39?96:160));}
            check(in.available()==0);var p=new Page(i,d,after,through,head,events,terminals,opcode==39);encode(p,contract);return p;
        }catch(IllegalArgumentException bad){throw new IOException("Página SCALE malformada",bad);}
    }
    /** Converte fatos capturados no owner, sem ler o mundo ou produzir dados sintéticos. */
    public static Event from(ScaleEventStream.Entry e)throws IOException {
        Object payload=switch(e.kind()){
            case VISUAL->{var v=(RpgSkillEngine.Event)e.payload();yield new Visual(v.sequence(),v.skill(),v.fromX(),v.fromY(),v.x(),v.y());}
            case COMBAT->{var v=(SharedRpgEncounter.Event)e.payload();int type=switch(v.kind()){case "HIT"->1;case "DEATH"->2;case "REWARD_REFUSED"->3;case "SYNTHETIC_REWARD"->4;default->throw new IOException("Combate desconhecido");};yield new Combat(v.sequence(),type,1_000_000+v.enemy(),v.generation(),v.amount());}
            case LIFECYCLE->from((RpgSkillEngine.ExecutionTransition)e.payload());};
        return new Event(e.sequence(),e.tick(),e.participant(),e.generation(),e.kind().ordinal(),payload);
    }
    public static Lifecycle from(RpgSkillEngine.ExecutionTransition e){
        return new Lifecycle(e.identity().participant(),e.identity().generation(),e.identity().execution(),e.sampleTick(),e.phase().ordinal(),e.reason().ordinal(),e.localVersion(),e.region(),e.domain(),e.center().x(),e.center().y(),e.startTick(),e.deadlineTick());
    }
}
