package com.projetok.multiplayer;

import com.projetok.domain.entity.Position;
import com.projetok.rpg.RpgSkillEngine;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import static com.projetok.multiplayer.PresentationProtocol.*;

/** Layout plano G/K/P. Não aninha frames legados, não publica, não aplica GUI nem confirma ACK. */
public final class PresentationCutCodec {
    private PresentationCutCodec() { }
    /** Identidade wire efêmera; autoridade vem exclusivamente do cabeçalho. */
    public record Key(int participant,long generation,long execution) implements Comparable<Key> {
        public Key {if(participant<1||participant>1_000_000||generation<1||execution<1)throw invalid();}
        public int compareTo(Key other){int c=Integer.compare(participant,other.participant);if(c==0)c=Long.compare(generation,other.generation);return c==0?Long.compare(execution,other.execution):c;}
    }
    /** Dados suficientes para idade local, sem relógio inferido de evento global. */
    public record Active(Key key,Position center,long start,long deadline,long sample,long transition) {
        public Active {
            Objects.requireNonNull(key);Objects.requireNonNull(center);
            if(!Float.isFinite(center.x())||!Float.isFinite(center.y())||center.x()<18||center.x()>942
                    ||center.y()<18||center.y()>622||start<0||start>Long.MAX_VALUE-32||deadline!=start+32
                    ||sample<start||sample>=deadline||transition<1)throw invalid();
        }
    }
    /** Recibo não inventa centro, duração ou vítimas que não fazem parte do schema terminal. */
    public record Receipt(Key key,boolean normal,int reason,long worldTick,long transition) {
        public Receipt {Objects.requireNonNull(key);if(reason<0||reason>4||normal!=(reason==0)||worldTick<0||transition<1)throw invalid();}
    }
    /** Lote completo validado, ainda sem prova de aplicação/renderização pelo consumidor. */
    public record Decoded(Header header,GameplayProtocol.State gameplay,SkillProtocol.State skills,
            List<PresentationSnapshot.Participant> roster,List<Active> active,List<Receipt> receipts) {
        public Decoded {roster=List.copyOf(roster);active=List.copyOf(active);receipts=List.copyOf(receipts);}
    }
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Seção de apresentação inválida");}
    private static Key key(RpgSkillEngine.ExecutionIdentity identity){return new Key(identity.participant(),identity.generation(),identity.execution());}
    private static int reason(RpgSkillEngine.ExecutionReason reason){return switch(reason){case NONE->0;case REMOVAL->1;case CLEAR->2;case INCOMPATIBLE->3;case TOKEN_INVALID->4;};}

    /** Produz até quatro fragmentos do mesmo corte; indisponibilidade interna jamais vira frame. */
    public static List<Part> encode(PresentationSnapshot snapshot,boolean reset,boolean eligible)throws IOException {
        if(!snapshot.publishable())throw new IOException("Captura indisponível");
        int flags=(snapshot.coverage()==PresentationSnapshot.Coverage.FULL?FULL:DEGRADED)
                |(snapshot.frozen()?FROZEN:0)|(reset?RESET_BASELINE:0)|(eligible?0:ACK_INELIGIBLE);
        int reason=snapshot.reason()==PresentationSnapshot.Reason.NONE?0:snapshot.reason()==PresentationSnapshot.Reason.PRESSURE?1:snapshot.reason()==PresentationSnapshot.Reason.LEDGER?2:3;
        var h=new Header(snapshot.authority(),snapshot.context(),snapshot.cut(),snapshot.globalTick(),snapshot.frontier(),snapshot.hash(),snapshot.region(),flags,reason);
        if(!snapshot.gameplay().hash().equals(h.hash())||!snapshot.skills().hash().equals(h.hash())
                ||snapshot.gameplay().combat().session().world().tick()!=h.tick()||snapshot.skills().tick()!=h.tick()
                ||!snapshot.gameplay().combat().region().equals(h.region()))throw new IOException("Corte misturado");
        byte[][] sections={writeG(snapshot.gameplay()),writeK(snapshot.skills()),writeP(snapshot)};
        // Validação semântica também cobre construções internas incorretas, antes de gerar partes.
        decode(h,sections);
        return split(h,sections);
    }

    /** Fragmenta bytes já validados sem ampliar MAX_FRAME nem truncar nenhuma seção. */
    static List<Part> split(Header header,byte[][] sections)throws IOException {
        if(sections.length!=3)throw new IOException("Seções ausentes");
        var result=new ArrayList<Part>(4);
        for(int s=0;s<3;s++) {
            byte[] bytes=sections[s];if(bytes.length<1||bytes.length>maximum(s))throw new IOException("Seção excessiva");
            int count=(bytes.length+FRAGMENT_BYTES-1)/FRAGMENT_BYTES;
            for(int i=0;i<count;i++)result.add(new Part(header,s,i,count,bytes.length,
                    Arrays.copyOfRange(bytes,i*FRAGMENT_BYTES,Math.min(bytes.length,(i+1)*FRAGMENT_BYTES))));
        }
        return List.copyOf(result);
    }

    /** Seção física plana, com a ficha privada existente e seus encodings originais. */
    private static byte[] writeG(GameplayProtocol.State state)throws IOException {
        var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);var combat=state.combat();
        out.writeByte(combat.session().world().actors().size());
        for(var a:combat.session().world().actors()) {
            out.writeInt(a.id());text(out,a.name(),240,false);out.writeFloat(a.x());out.writeFloat(a.y());
            out.writeInt(a.hp());out.writeInt(a.maxHp());out.writeFloat(a.stamina());out.writeInt(a.coins());
            out.writeBoolean(a.boss());out.writeFloat(a.facingX());out.writeFloat(a.facingY());out.writeByte(a.flags());
        }
        out.writeByte(combat.session().appearances().size());
        for(var a:combat.session().appearances()){out.writeInt(a.id());text(out,a.race(),31,true);text(out,a.hair(),31,true);text(out,a.clothing(),31,true);}
        out.writeByte(combat.events().size());
        for(var e:combat.events()){out.writeLong(e.sequence());out.writeLong(e.tick());text(out,e.kind(),16,true);
            out.writeInt(e.player());out.writeInt(e.enemy());out.writeLong(e.generation());out.writeInt(e.amount());}
        out.writeByte(combat.quests().size());
        for(var q:combat.quests()){text(out,q.id(),31,true);text(out,q.state(),11,true);out.writeInt(q.progress());out.writeInt(q.required());}
        GameplayProtocol.writeSheet(out,state.sheet());return bytes.toByteArray();
    }
    /** Hash/tick continuam explícitos em K; os marcadores legados thunder_5 não entram no canal novo. */
    private static byte[] writeK(SkillProtocol.State state)throws IOException {
        var filtered=new SkillProtocol.State(state.hash(),state.tick(),state.events().stream().filter(e->!e.skill().equals("thunder_5")).toList(),state.cooldowns(),state.sentryShots(),state.windCheckpoint());
        var bytes=new ByteArrayOutputStream();SkillProtocol.writeState(new DataOutputStream(bytes),filtered);return bytes.toByteArray();
    }
    /** Identidade e ordem canônicas; terminal não carrega campos privados nem coordenadas fictícias. */
    private static byte[] writeP(PresentationSnapshot snapshot)throws IOException {
        if(snapshot.roster().size()>2||snapshot.active().size()>2||snapshot.terminals().size()>18)throw new IOException("Lifecycle excessivo");
        var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);
        var roster=snapshot.roster().stream().sorted(Comparator.comparingInt(PresentationSnapshot.Participant::id)).toList();
        out.writeByte(roster.size());
        for(var p:roster){out.writeInt(p.id());out.writeInt(p.id());out.writeLong(p.generation());}
        out.writeByte(snapshot.active().size());
        for(var ordered:snapshot.active().stream().sorted(Comparator.comparing(t->key(t.execution().identity()))).toList()) {
            var e=ordered.execution();if(e.phase()!=RpgSkillEngine.ExecutionPhase.ATIVA||!e.identity().authority().equals(snapshot.authority()))throw new IOException("Ativo incompatível");
            writeKey(out,key(e.identity()));out.writeFloat(e.center().x());out.writeFloat(e.center().y());
            out.writeLong(e.startTick());out.writeLong(e.deadlineTick());out.writeLong(e.sampleTick());out.writeLong(ordered.frontier());
        }
        out.writeByte(snapshot.terminals().size());
        for(var ordered:snapshot.terminals().stream().sorted(Comparator.comparing(t->key(t.execution().identity()))).toList()) {
            var e=ordered.execution();if(e.phase()==RpgSkillEngine.ExecutionPhase.ATIVA||!e.identity().authority().equals(snapshot.authority()))throw new IOException("Terminal incompatível");
            writeKey(out,key(e.identity()));out.writeByte(e.phase()==RpgSkillEngine.ExecutionPhase.NORMAL?1:2);
            out.writeByte(reason(e.reason()));out.writeLong(e.sampleTick());out.writeLong(ordered.frontier());
        }
        return bytes.toByteArray();
    }
    private static void writeKey(DataOutputStream out,Key key)throws IOException {out.writeInt(key.participant());out.writeLong(key.generation());out.writeLong(key.execution());}
    private static Key readKey(DataInputStream in)throws IOException {return new Key(in.readInt(),in.readLong(),in.readLong());}

    /** Decodifica apenas os três corpos completos e recusa qualquer incoerência entre G/K/P. */
    private static Decoded decode(Header h,byte[][] sections)throws IOException {
        try {
            var g=input(sections[0],G_BYTES);var gameplay=readG(h,g);end(g);
            var k=input(sections[1],K_BYTES);
            if(sections[1][sections[1].length-1]!=0&&sections[1][sections[1].length-1]!=1)throw new IOException("Booleano K inválido");
            var skills=SkillProtocol.readState(k);end(k);
            if(!skills.hash().equals(h.hash())||skills.tick()!=h.tick()||skills.events().stream().anyMatch(e->e.skill().equals("thunder_5")))throw new IOException("K incompatível com corte");
            var p=input(sections[2],P_BYTES);var roster=new ArrayList<PresentationSnapshot.Participant>();
            int n=count(p,2),last=0;
            for(int i=0;i<n;i++){int actor=p.readInt(),id=p.readInt();long gen=p.readLong();
                if(actor!=id||id<=last||id>1_000_000||gen<1)throw new IOException("Roster inválido");
                roster.add(new PresentationSnapshot.Participant(id,gen));last=id;}
            Set<Integer> physical=new HashSet<>();for(var actor:gameplay.combat().session().world().actors())if(!actor.boss())physical.add(actor.id());
            if(!physical.equals(new HashSet<>(roster.stream().map(PresentationSnapshot.Participant::id).toList())))throw new IOException("Roster/G divergentes");
            var active=new ArrayList<Active>();var receipts=new ArrayList<Receipt>();var keys=new HashSet<Key>();
            var activeParticipants=new HashSet<Integer>();Key previous=null;
            n=count(p,2);if(!h.full()&&n!=0)throw new IOException("Ativos em corte degradado");
            for(int i=0;i<n;i++) {
                var key=readKey(p);var a=new Active(key,new Position(p.readFloat(),p.readFloat()),p.readLong(),p.readLong(),p.readLong(),p.readLong());
                if(previous!=null&&previous.compareTo(key)>=0||!keys.add(key)||!activeParticipants.add(key.participant())||a.transition()>h.frontier()
                        ||roster.stream().noneMatch(r->r.id()==key.participant()&&r.generation()==key.generation()))throw new IOException("Ativo sem geração/fronteira");
                var actor=gameplay.combat().session().world().actors().stream().filter(v->v.id()==key.participant()).findFirst().orElseThrow();
                if(actor.hp()==0||actor.x()!=a.center().x()||actor.y()!=a.center().y())throw new IOException("Ativo/físico divergentes");
                active.add(a);previous=key;
            }
            previous=null;n=count(p,18);
            for(int i=0;i<n;i++) {
                var key=readKey(p);int outcome=p.readUnsignedByte(),reason=p.readUnsignedByte();
                if(outcome!=1&&outcome!=2)throw new IOException("Resultado inválido");
                var receipt=new Receipt(key,outcome==1,reason,p.readLong(),p.readLong());
                if(previous!=null&&previous.compareTo(key)>=0||!keys.add(key)||receipt.transition()>h.frontier())throw new IOException("Recibo duplicado/incompatível");
                receipts.add(receipt);previous=key;
            }
            end(p);return new Decoded(h,gameplay,skills,roster,active,receipts);
        } catch(IllegalArgumentException bad){throw new IOException("Seção malformada",bad);}
    }
    private static GameplayProtocol.State readG(Header h,DataInputStream in)throws IOException {
        var actors=new ArrayList<Protocol.Actor>();int n=count(in,8);
        for(int i=0;i<n;i++)actors.add(new Protocol.Actor(in.readInt(),text(in,240,false),in.readFloat(),in.readFloat(),in.readInt(),in.readInt(),in.readFloat(),in.readInt(),bool(in),in.readFloat(),in.readFloat(),in.readUnsignedByte()));
        var appearances=new ArrayList<Protocol.Appearance>();n=count(in,2);
        for(int i=0;i<n;i++)appearances.add(new Protocol.Appearance(in.readInt(),text(in,31,true),text(in,31,true),text(in,31,true)));
        var events=new ArrayList<Protocol.CombatEvent>();n=count(in,16);
        for(int i=0;i<n;i++)events.add(new Protocol.CombatEvent(in.readLong(),in.readLong(),text(in,16,true),in.readInt(),in.readInt(),in.readLong(),in.readInt()));
        var quests=new ArrayList<Protocol.QuestProgress>();n=count(in,8);
        for(int i=0;i<n;i++)quests.add(new Protocol.QuestProgress(text(in,31,true),text(in,11,true),in.readInt(),in.readInt()));
        var combat=new Protocol.CombatState(new Protocol.SessionState(new Protocol.State(h.tick(),actors),appearances),events,h.region(),quests);
        return new GameplayProtocol.State(h.hash(),combat,GameplayProtocol.readSheet(in));
    }
    private static DataInputStream input(byte[] bytes,int max)throws IOException {if(bytes==null||bytes.length<1||bytes.length>max)throw new IOException("Seção excessiva/ausente");return new DataInputStream(new ByteArrayInputStream(bytes));}
    private static void end(DataInputStream in)throws IOException {if(in.available()!=0)throw new IOException("Dados excedentes");}
    private static int count(DataInputStream in,int max)throws IOException {int n=in.readUnsignedByte();if(n>max)throw new IOException("Contagem excessiva");return n;}
    private static boolean bool(DataInputStream in)throws IOException {int n=in.readUnsignedByte();if(n>1)throw new IOException("Booleano inválido");return n==1;}
    private static void text(DataOutputStream out,String value,int max,boolean ascii)throws IOException {
        byte[] bytes=value.getBytes(StandardCharsets.UTF_8);if(bytes.length>max)throw new IOException("Texto excessivo");
        if(ascii)for(byte b:bytes)if(b<32||b>126)throw new IOException("Chave inválida");
        out.writeByte(bytes.length);out.write(bytes);
    }
    private static String text(DataInputStream in,int max,boolean ascii)throws IOException {
        int n=in.readUnsignedByte();if(n>max)throw new IOException("Texto excessivo");byte[] bytes=PresentationProtocol.exact(in,n);
        if(ascii)for(byte b:bytes)if(b<32||b>126)throw new IOException("Chave inválida");
        return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
    }

    /** Uma montagem limitada; duplicata não renova prazo e nenhum fragmento isolado produz lote. */
    public static final class Assembly {
        private final long timeoutNanos;
        private Header pending,applied,seen,expired;
        private final Part[][] parts={new Part[2],new Part[1],new Part[1]};
        private final Map<String,byte[]> fingerprints=new HashMap<>();
        private long started;
        public Assembly(){this(500_000_000L);}
        /** Prazo de ensaio injetável; tempo de parede não confirma fim de skill. */
        public Assembly(long timeoutNanos){if(timeoutNanos<1)throw invalid();this.timeoutNanos=timeoutNanos;}
        /** Expirar apenas invalida montagem; não aplica lista vazia, não gera ACK e não muda física. */
        public boolean expire(long now){if(pending!=null&&now-started>=timeoutNanos){expired=pending;clear();return true;}return false;}
        private void clear(){pending=null;for(var section:parts)Arrays.fill(section,null);}
        private IOException reject(String message){clear();return new IOException(message);}
        /** Mesmo contexto conserva escopo; reset não retrocede os contadores da autoridade. */
        private void forward(Header before,Header next)throws IOException {
            if(next.tick()<before.tick()||next.frontier()<before.frontier())throw reject("Fronteira/relógio regressivo");
            if(next.context()==before.context()) {
                if(!next.hash().equals(before.hash())||!next.region().equals(before.region()))throw reject("Escopo mudou sem contexto");
            } else if(next.context()>before.context()) {
                if((next.flags()&RESET_BASELINE)==0||next.cut()<=before.cut())throw reject("Contexto sem reset/corte novo");
            }
        }
        private static String id(Part p){return p.section()+":"+p.index();}
        private static byte[] digest(Part p)throws IOException {
            try {var md=MessageDigest.getInstance("SHA-256");md.update((byte)p.count());md.update((byte)(p.total()>>8));md.update((byte)p.total());return md.digest(p.payload());}
            catch(NoSuchAlgorithmException unavailable){throw new IOException("SHA-256 indisponível",unavailable);}
        }
        /** Retorna somente o lote completo. Cabeçalho/payload divergentes invalidam a montagem. */
        public Decoded offer(Part part,long now)throws IOException {
            if(expire(now))throw new IOException("Montagem expirada");
            var h=part.header();
            // O fence de epoch/cut observado sobrevive a timeout e montagem incompleta.
            if(seen!=null) {
                if(!h.authority().equals(seen.authority()))throw reject("Autoridade mudou no socket");
                if(h.context()<seen.context()||h.context()==seen.context()&&h.cut()<seen.cut())return null;
                if(h.context()==seen.context()&&h.cut()==seen.cut()) {
                    if(!h.equals(seen))throw reject("Cabeçalho observado divergente");
                } else forward(seen,h);
            } else if((h.flags()&RESET_BASELINE)==0)throw reject("Baseline inicial sem reset");
            if(expired!=null&&h.context()==expired.context()&&h.cut()<=expired.cut())return null;
            if(applied==null&&(h.flags()&RESET_BASELINE)==0)throw reject("Primeiro baseline incompleto sem reset");
            seen=h;
            if(applied!=null) {
                if(!h.authority().equals(applied.authority()))throw new IOException("Autoridade mudou no socket");
                if(h.context()<applied.context()||h.context()==applied.context()&&h.cut()<applied.cut())return null;
                if(h.context()==applied.context()&&h.cut()==applied.cut()) {
                    if(!h.equals(applied)||!Arrays.equals(fingerprints.get(id(part)),digest(part)))throw new IOException("Duplicata divergente");
                    return null;
                }
                forward(applied,h);
            }
            if(pending!=null&&!pending.equals(h)) {
                if(h.authority().equals(pending.authority())&&h.context()==pending.context()&&h.cut()==pending.cut()) {
                    clear();throw new IOException("Cabeçalho divergente");
                }
                if(!h.authority().equals(pending.authority())){clear();throw new IOException("Autoridade divergente");}
                if(h.context()<pending.context()||h.context()==pending.context()&&h.cut()<pending.cut())return null;
                forward(pending,h);
                clear();
            }
            if(pending==null){pending=h;started=now;}
            var previous=parts[part.section()][part.index()];
            if(previous!=null) {
                if(previous.total()!=part.total()||previous.count()!=part.count()||!Arrays.equals(previous.payload(),part.payload())) {
                    clear();throw new IOException("Fragmento duplicado divergente");
                }
                return null;
            }
            var sibling=parts[part.section()][0];
            if(sibling!=null&&(sibling.total()!=part.total()||sibling.count()!=part.count())){clear();throw new IOException("Metadados da seção divergentes");}
            if(part.index()==0&&parts[part.section()].length>1&&parts[part.section()][1]!=null
                    &&parts[part.section()][1].total()!=part.total()){clear();throw new IOException("Metadados da seção divergentes");}
            parts[part.section()][part.index()]=part;
            byte[][] sections=new byte[3][];
            for(int s=0;s<3;s++) {
                var first=parts[s][0];if(first==null)return null;
                for(int i=0;i<first.count();i++)if(parts[s][i]==null)return null;
                var bytes=new ByteArrayOutputStream(first.total());for(int i=0;i<first.count();i++)bytes.write(parts[s][i].payload());
                sections[s]=bytes.toByteArray();
            }
            try {
                var decoded=decode(h,sections);fingerprints.clear();
                for(var section:parts)for(var p:section)if(p!=null)fingerprints.put(id(p),digest(p));
                applied=h;return decoded;
            } finally {clear();}
        }
    }
}
