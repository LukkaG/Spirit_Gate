package com.projetok.multiplayer;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
/** Protocolo experimental V1: frames limitados e DTOs explicitos, sem serializacao Java. */
public final class Protocol {
    public static final int VERSION=1,MAX_FRAME=4096,MAX_ACTORS=8;
    public static final int COSMETIC_APPLICATION=2;
    public static final int COMBAT_APPLICATION=3;
    public static final int CONTENT_APPLICATION=4;
    /** Aplicacao 5 acrescenta criacao efemera ao transporte de conteudo existente. */
    public static final int CHARACTER_APPLICATION=5;
    public static final int GAMEPLAY_APPLICATION=6;
    /** Aplicação 7 acrescenta skills sem alterar os bytes das aplicações anteriores. */
    public static final int SKILL_APPLICATION=7;
    public static boolean supportsGameplayApplication(int application){return application==GAMEPLAY_APPLICATION||supportsSkillsApplication(application);}
    /** Herança explícita:8 conserva comandos de7, mas exige backend/transport integral opt-in. */
    public static boolean supportsSkillsApplication(int application){return application==SKILL_APPLICATION||application==PresentationProtocol.APPLICATION;}
    public static boolean supportsCharacterApplication(int application){return application==CHARACTER_APPLICATION||supportsGameplayApplication(application);}
    public sealed interface Message permits Hello,Welcome,Intent,State,Bye,Error,AppearanceRequest,SessionState,CombatState,WorldRequest,Ping,Pong,Content,RevisionState,RevisionCommand,CharacterCreate,GameplayProtocol.Request,GameplayProtocol.State,GameplayProtocol.Attributes,GameplayProtocol.Energy,SkillProtocol.Request,SkillProtocol.State,PresentationProtocol.Proof,PresentationProtocol.Part,PresentationProtocol.Ack,PresentationProtocol.Refusal { }
    /** Escolha inicial sem identidade, atributos de combate ou caminhos enviados pelo cliente. */
    public record CharacterCreate(String race,String hair,String clothing) implements Message {
        public CharacterCreate {
            com.projetok.rpg.CharacterRaces.get(race);
            var selection=new com.projetok.prototype.rpg.CosmeticCatalog.Selection(hair,clothing);
            if("reaper".equals(race)&&!compatibleReaperCosmetics(selection))
                throw new IllegalArgumentException("Reaper aceita apenas acessorios REA de teste ou none");
        }
    }
    /** Reaper aceita somente opções REA de teste; a disponibilidade é validada pelo servidor. */
    public static boolean compatibleReaperCosmetics(com.projetok.prototype.rpg.CosmeticCatalog.Selection selection) {
        return (selection.hair().equals("none")||selection.hair().matches("rea_h[0-9]{3}"))
            &&(selection.clothing().equals("none")||selection.clothing().matches("rea_[pc][0-9]{3}"));
    }
    /** A capacidade de conteudo e compartilhada sem mudar os frames das aplicacoes anteriores. */
    public static boolean supportsContentApplication(int application){return application==CONTENT_APPLICATION||supportsCharacterApplication(application);}
    public enum ContentKind { BEGIN,CHUNK,END,READY,ACTIVATE,ACTIVE,ABORT,RESUME,REJECT }
    public record Content(ContentKind kind,long transaction,String hash,int index,byte[] data) implements Message {
        public Content {Objects.requireNonNull(kind);if(transaction<1||!hash.matches("[a-f0-9]{64}")||index<0||index>4*1024*1024||data==null||data.length>2800)throw new IllegalArgumentException("Conteudo invalido");data=data.clone();}
        @Override public byte[] data(){return data.clone();}
    }
    public record RevisionCommand(String hash,Message command) implements Message {public RevisionCommand{if(!hash.matches("[a-f0-9]{64}")||!(command instanceof Intent||command instanceof WorldRequest||command instanceof AppearanceRequest||command instanceof GameplayProtocol.Request||command instanceof SkillProtocol.Request))throw new IllegalArgumentException("Comando sem revisao valida");}}
    public record RevisionState(String hash,CombatState state) implements Message {public RevisionState{if(!hash.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("Hash invalido");Objects.requireNonNull(state);}}
    public record Ping(long nonce)implements Message{public Ping{if(nonce<1)throw new IllegalArgumentException("Nonce invalido");}}
    public record Pong(long nonce)implements Message{public Pong{if(nonce<1)throw new IllegalArgumentException("Nonce invalido");}}
    public enum WorldAction { RESPAWN, INTERACT, ACCEPT_QUEST, COMPLETE_QUEST, TRAVEL }
    public record WorldRequest(long sequence,WorldAction action,String target)implements Message{
        public WorldRequest{if(sequence<1||sequence>1_000_000_000_000L||action==null||target==null||!target.matches("[a-z][a-z0-9_]{0,30}"))throw new IllegalArgumentException("Pedido de mundo invalido");}
    }
    public record CombatEvent(long sequence,long tick,String kind,int player,int enemy,long generation,int amount){
        public CombatEvent{if(sequence<1||tick<0||tick>1_000_000_000L||player<1||player>1_000_000||enemy<1_000_001||generation<1||amount<0||amount>10000||!Set.of("HIT","DEATH","SYNTHETIC_REWARD","REWARD_REFUSED").contains(kind))throw new IllegalArgumentException("Evento invalido");}
    }
    /** Aplicação 3 negocia explicitamente combate PvE; o envelope continua V1. */
    public record QuestProgress(String id,String state,int progress,int required){public QuestProgress{if(id==null||!id.matches("[a-z][a-z0-9_]{0,30}")||state==null||!Set.of("UNAVAILABLE","AVAILABLE","ACTIVE","READY","COMPLETED").contains(state)||progress<0||required<1||required>800||progress>required)throw new IllegalArgumentException("Missao invalida");}}
    public record CombatState(SessionState session,List<CombatEvent> events,String region,List<QuestProgress> quests)implements Message{
        public CombatState(SessionState session,List<CombatEvent> events){this(session,events,"forest",List.of());}
        public CombatState{Objects.requireNonNull(session);events=List.copyOf(events);quests=List.copyOf(quests);if(!Set.of("forest","village").contains(region)||quests.size()>8||quests.stream().map(QuestProgress::id).distinct().count()!=quests.size()||events.size()>16)throw new IllegalArgumentException("Estado excessivo/invalido");long last=0;for(var e:events){if(e.sequence()<=last||e.tick()>session.world().tick())throw new IllegalArgumentException("Eventos fora de ordem");last=e.sequence();}}
    }
    /** Pedido sem ID de outro jogador, raça, domínio ou caminho de arquivo. */
    public record AppearanceRequest(long sequence,String hair,String clothing)implements Message {public AppearanceRequest{if(sequence<1||sequence>1_000_000_000_000L)throw new IllegalArgumentException("Sequência inválida");new com.projetok.prototype.rpg.CosmeticCatalog.Selection(hair,clothing);}}
    public record Appearance(int id,String race,String hair,String clothing){public Appearance{if(id<1)throw new IllegalArgumentException("Sessão inválida");com.projetok.rpg.CharacterRaces.get(race);new com.projetok.prototype.rpg.CosmeticCatalog.Selection(hair,clothing);}}
    /** Extensão negociada; nunca enviada a um peer de aplicação V1. */
    public record SessionState(State world,List<Appearance> appearances)implements Message {public SessionState{appearances=List.copyOf(appearances);if(appearances.size()>2||appearances.stream().map(Appearance::id).distinct().count()!=appearances.size()||appearances.stream().anyMatch(a->world.actors().stream().noneMatch(actor->actor.id()==a.id()&&!actor.boss())))throw new IllegalArgumentException("Aparências de sessão inválidas");}}
    public enum Action { MOVE,ATTACK,LIGHTNING_STEP,CRYOSTASIS }
    public record Hello(int version,String name)implements Message{public Hello{if(version<0||version>65535)throw new IllegalArgumentException("Versao invalida");Protocol.name(name);}}
    public record Welcome(int id)implements Message{public Welcome{if(id<1)throw new IllegalArgumentException("ID invalido");}}
    public record Intent(long sequence,Action action,float x,float y)implements Message{public Intent{if(sequence<1||sequence>1_000_000_000_000L||action==null||!Float.isFinite(x)||!Float.isFinite(y)||Math.abs(x)>8192||Math.abs(y)>8192)throw new IllegalArgumentException("Intencao invalida");}}
    public record Actor(int id,String name,float x,float y,int hp,int maxHp,float stamina,int coins,boolean boss,float facingX,float facingY,int flags) {
        public Actor(int id,String name,float x,float y,int hp,int maxHp,float stamina,int coins,boolean boss){this(id,name,x,y,hp,maxHp,stamina,coins,boss,1,0,0);}
        public Actor{Protocol.name(name);if(id<1||!Float.isFinite(x)||!Float.isFinite(y)||x<18||x>942||y<18||y>622||hp<0||hp>maxHp||maxHp<1||maxHp>10000||!Float.isFinite(stamina)||stamina<0||stamina>1000||coins<0||coins>1_000_000||!Float.isFinite(facingX)||!Float.isFinite(facingY)||Math.hypot(facingX,facingY)>1.001||flags<0||flags>7)throw new IllegalArgumentException("Ator invalido");}
    }
    public record State(long tick,List<Actor> actors)implements Message{
        public State{actors=List.copyOf(actors);if(tick<0||tick>1_000_000_000||actors.size()>MAX_ACTORS||actors.stream().map(Actor::id).distinct().count()!=actors.size())throw new IllegalArgumentException("Snapshot invalido");}
    }
    public record Bye()implements Message{ }
    public record Error(String reason)implements Message{public Error{if(reason==null||reason.length()>120)throw new IllegalArgumentException("Erro invalido");}}
    private Protocol(){ }
    private static void name(String value){if(value==null||!value.matches("[\\p{L}][\\p{L}\\p{N} _-]{2,23}"))throw new IllegalArgumentException("Nome invalido");}
    public static void write(OutputStream stream,Message message)throws IOException{
        var buffer=new ByteArrayOutputStream();var out=new DataOutputStream(buffer);out.writeByte(VERSION);
        if(message instanceof Hello m){out.writeByte(1);out.writeInt(m.version());text(out,m.name());}
        else if(message instanceof Welcome m){out.writeByte(2);out.writeInt(m.id());}
        else if(message instanceof Intent m){out.writeByte(3);out.writeLong(m.sequence());out.writeByte(m.action().ordinal()+1);out.writeFloat(m.x());out.writeFloat(m.y());}
        else if(message instanceof State m){out.writeByte(4);out.writeLong(m.tick());out.writeByte(m.actors().size());for(Actor a:m.actors()){out.writeInt(a.id());text(out,a.name());out.writeFloat(a.x());out.writeFloat(a.y());out.writeInt(a.hp());out.writeInt(a.maxHp());out.writeFloat(a.stamina());out.writeInt(a.coins());out.writeBoolean(a.boss());out.writeFloat(a.facingX());out.writeFloat(a.facingY());out.writeByte(a.flags());}}
        else if(message instanceof Bye){out.writeByte(5);}
        else if(message instanceof Error m){out.writeByte(6);text(out,m.reason());}
        else if(message instanceof AppearanceRequest m){out.writeByte(7);out.writeLong(m.sequence());text(out,m.hair());text(out,m.clothing());}
        else if(message instanceof SessionState m){out.writeByte(8);write(out,m.world());out.writeByte(m.appearances().size());for(var a:m.appearances()){out.writeInt(a.id());text(out,a.race());text(out,a.hair());text(out,a.clothing());}}
        else if(message instanceof CombatState m){out.writeByte(9);write(out,m.session());out.writeByte(m.events().size());for(var e:m.events()){out.writeLong(e.sequence());out.writeLong(e.tick());text(out,e.kind());out.writeInt(e.player());out.writeInt(e.enemy());out.writeLong(e.generation());out.writeInt(e.amount());}text(out,m.region());out.writeByte(m.quests().size());for(var q:m.quests()){text(out,q.id());text(out,q.state());out.writeInt(q.progress());out.writeInt(q.required());}}
        else if(message instanceof WorldRequest m){out.writeByte(10);out.writeLong(m.sequence());out.writeByte(m.action().ordinal());text(out,m.target());}
        else if(message instanceof Ping m){out.writeByte(11);out.writeLong(m.nonce());}
        else if(message instanceof Pong m){out.writeByte(12);out.writeLong(m.nonce());}
        else if(message instanceof Content m){out.writeByte(13);out.writeByte(m.kind().ordinal());out.writeLong(m.transaction());text(out,m.hash());out.writeInt(m.index());out.writeShort(m.data().length);out.write(m.data());}
        else if(message instanceof RevisionState m){out.writeByte(14);text(out,m.hash());write(out,m.state());}
        else if(message instanceof RevisionCommand m){out.writeByte(15);text(out,m.hash());write(out,m.command());}
        else if(message instanceof CharacterCreate m){out.writeByte(16);text(out,m.race());text(out,m.hair());text(out,m.clothing());}
        else if(message instanceof GameplayProtocol.State m){out.writeByte(17);text(out,m.hash());write(out,m.combat());GameplayProtocol.writeSheet(out,m.sheet());}
        else if(message instanceof GameplayProtocol.Request m){out.writeByte(18);out.writeLong(m.sequence());out.writeByte(m.operation().ordinal());text(out,m.target());}
        else if(message instanceof GameplayProtocol.Attributes m){out.writeByte(19);text(out,m.hash());out.writeInt(m.strength());out.writeInt(m.intelligence());out.writeInt(m.agility());out.writeInt(m.level());out.writeInt(m.points());}
        else if(message instanceof GameplayProtocol.Energy m){out.writeByte(20);text(out,m.hash());out.writeLong(m.tick());out.writeLong(m.sequence());out.writeInt(m.trained());out.writeInt(m.current());out.writeInt(m.maximum());out.writeInt(m.regenerationPermille());}
        else if(message instanceof SkillProtocol.Request m){out.writeByte(21);out.writeLong(m.sequence());out.writeByte(m.slot());out.writeInt(m.targetId());out.writeLong(m.generation());out.writeFloat(m.x());out.writeFloat(m.y());}
        else if(message instanceof SkillProtocol.State m){out.writeByte(22);SkillProtocol.writeState(out,m);}
        else if(message instanceof PresentationProtocol.Proof||message instanceof PresentationProtocol.Part
                ||message instanceof PresentationProtocol.Ack||message instanceof PresentationProtocol.Refusal)PresentationProtocol.write(out,message);
        else throw new IOException("Mensagem desconhecida");
        byte[] bytes=buffer.toByteArray();if(bytes.length>MAX_FRAME)throw new IOException("Frame excessivo");var target=new DataOutputStream(stream);target.writeInt(bytes.length);target.write(bytes);target.flush();
    }
    public static Message read(InputStream stream)throws IOException{
        return read(stream,3);
    }
    private static Message read(InputStream stream,int depth)throws IOException{
        var source=new DataInputStream(stream);int size=source.readInt();if(size<2||size>MAX_FRAME)throw new IOException("Tamanho de frame invalido");byte[] bytes=source.readNBytes(size);if(bytes.length!=size)throw new EOFException("Frame interrompido");
        var in=new DataInputStream(new ByteArrayInputStream(bytes));if(in.readUnsignedByte()!=VERSION)throw new IOException("Versao de envelope incompativel");
        try{
            Message message=switch(in.readUnsignedByte()){
                case 1->new Hello(in.readInt(),text(in));case 2->new Welcome(in.readInt());
                case 3->{long sequence=in.readLong();int action=in.readUnsignedByte();if(action<1||action>4)throw new IOException("Acao desconhecida");yield new Intent(sequence,Action.values()[action-1],in.readFloat(),in.readFloat());}
                case 4->{long tick=in.readLong();int count=in.readUnsignedByte();if(count>MAX_ACTORS)throw new IOException("Atores excessivos");List<Actor> actors=new ArrayList<>();for(int i=0;i<count;i++)actors.add(new Actor(in.readInt(),text(in),in.readFloat(),in.readFloat(),in.readInt(),in.readInt(),in.readFloat(),in.readInt(),in.readBoolean(),in.readFloat(),in.readFloat(),in.readUnsignedByte()));yield new State(tick,actors);}
                case 5->new Bye();case 6->new Error(text(in));
                case 7->new AppearanceRequest(in.readLong(),text(in),text(in));
                case 8->{if(depth<1)throw new IOException("Extensão aninhada recusada");var nested=read(in,0);if(!(nested instanceof State state))throw new IOException("Snapshot aninhado inválido");int count=in.readUnsignedByte();if(count>2)throw new IOException("Aparências excessivas");var appearances=new ArrayList<Appearance>();for(int i=0;i<count;i++)appearances.add(new Appearance(in.readInt(),text(in),text(in),text(in)));yield new SessionState(state,appearances);}
                case 9->{if(depth<2)throw new IOException("Extensao aninhada recusada");var nested=read(in,1);if(!(nested instanceof SessionState session))throw new IOException("Snapshot de combate invalido");int count=in.readUnsignedByte();if(count>16)throw new IOException("Eventos excessivos");var events=new ArrayList<CombatEvent>();for(int i=0;i<count;i++)events.add(new CombatEvent(in.readLong(),in.readLong(),text(in),in.readInt(),in.readInt(),in.readLong(),in.readInt()));String region=text(in);int n=in.readUnsignedByte();if(n>8)throw new IOException("Missoes excessivas");var quests=new ArrayList<QuestProgress>();for(int i=0;i<n;i++)quests.add(new QuestProgress(text(in),text(in),in.readInt(),in.readInt()));yield new CombatState(session,events,region,quests);}
                case 10->{long seq=in.readLong();int action=in.readUnsignedByte();if(action>=WorldAction.values().length)throw new IOException("Pedido desconhecido");yield new WorldRequest(seq,WorldAction.values()[action],text(in));}
                case 11->new Ping(in.readLong());case 12->new Pong(in.readLong());
                case 13->{int k=in.readUnsignedByte();if(k>=ContentKind.values().length)throw new IOException("Tipo de conteudo invalido");long t=in.readLong();String h=text(in);int index=in.readInt(),n=in.readUnsignedShort();if(n>2800)throw new IOException("Bloco excessivo");byte[] data=in.readNBytes(n);if(data.length!=n)throw new EOFException();yield new Content(ContentKind.values()[k],t,h,index,data);}
                case 14->{if(depth<3)throw new IOException("Extensao recursiva");String hash=text(in);var nested=read(in,2);if(!(nested instanceof CombatState c))throw new IOException("Snapshot de revisao invalido");yield new RevisionState(hash,c);}
                case 15->{if(depth<1)throw new IOException("Comando recursivo");String hash=text(in);yield new RevisionCommand(hash,read(in,0));}
                case 16->new CharacterCreate(text(in),text(in),text(in));
                case 17->{if(depth<3)throw new IOException("Ficha aninhada recusada");String hash=text(in);var nested=read(in,2);if(!(nested instanceof CombatState combat))throw new IOException("Combate ausente");yield new GameplayProtocol.State(hash,combat,GameplayProtocol.readSheet(in));}
                case 18->{long sequence=in.readLong();int operation=in.readUnsignedByte();if(operation>=GameplayProtocol.Operation.values().length)throw new IOException("Operacao desconhecida");yield new GameplayProtocol.Request(sequence,GameplayProtocol.Operation.values()[operation],text(in));}
                case 19->new GameplayProtocol.Attributes(text(in),in.readInt(),in.readInt(),in.readInt(),in.readInt(),in.readInt());
                case 20->new GameplayProtocol.Energy(text(in),in.readLong(),in.readLong(),in.readInt(),in.readInt(),in.readInt(),in.readInt());
                case 21->new SkillProtocol.Request(in.readLong(),in.readUnsignedByte(),in.readInt(),in.readLong(),in.readFloat(),in.readFloat());
                case 22->SkillProtocol.readState(in);
                case 23,24,25,26->PresentationProtocol.read(in,bytes[1]&255);
                default->throw new IOException("Tipo desconhecido");};
            if(in.available()!=0)throw new IOException("Dados excedentes");return message;
        }catch(IllegalArgumentException error){throw new IOException("Mensagem malformada",error);}
    }
    private static void text(DataOutputStream out,String text)throws IOException{byte[] bytes=text.getBytes(StandardCharsets.UTF_8);if(bytes.length>240)throw new IOException("Texto excessivo");out.writeByte(bytes.length);out.write(bytes);}
    private static String text(DataInputStream in)throws IOException{int length=in.readUnsignedByte();if(length>240)throw new IOException("Texto excessivo");byte[] bytes=in.readNBytes(length);if(bytes.length!=length)throw new EOFException();return StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();}
}
