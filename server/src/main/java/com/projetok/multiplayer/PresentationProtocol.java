package com.projetok.multiplayer;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Schema 1 opt-in: frames limitados, sem alterar os layouts das aplicações 6/7. */
public final class PresentationProtocol {
    public static final int APPLICATION=8, SCHEMA=1, PROOF=23, CUT_PART=24, ACK=25, REFUSAL=26;
    public static final int FRAGMENT_BYTES=3971, G_BYTES=5297, K_BYTES=1201, P_BYTES=839;
    public static final int FULL=1, DEGRADED=2, FROZEN=4, ACK_INELIGIBLE=8, RESET_BASELINE=16;
    private PresentationProtocol() { }

    /** Parâmetros fechados do ensaio; não são capabilities genéricas nem habilitam renderer. */
    public record Proof(UUID authority,long context,int hz) implements Protocol.Message {
        public Proof {Objects.requireNonNull(authority);if(context<1||hz!=10&&hz!=15&&hz!=30)throw invalid();}
    }
    /** Confirma somente um corte completo da conexão/contexto corretos. */
    public record Ack(UUID authority,long context,long cut,long frontier) implements Protocol.Message {
        public Ack {Objects.requireNonNull(authority);if(context<1||cut<1||frontier<0)throw invalid();}
    }
    /** Recusa exclusiva da aplicação nova, antes de admissão; sem fallback automático. */
    public record Refusal(int reason) implements Protocol.Message {
        public Refusal {if(reason<1||reason>4)throw invalid();}
    }
    /** Cabeçalho comum exato a todos os fragmentos de G/K/P do corte. */
    public record Header(UUID authority,long context,long cut,long tick,long frontier,String hash,
            String region,int flags,int reason) {
        public Header {
            Objects.requireNonNull(authority);
            if(context<1||cut<1||tick<0||tick>1_000_000_000L||frontier<0||hash==null
                    ||!hash.matches("[a-f0-9]{64}")||region==null||!Set.of("forest","village").contains(region)
                    ||flags<0||(flags&~31)!=0||Integer.bitCount(flags&3)!=1||reason<0||reason>3
                    ||((flags&FULL)!=0&&reason!=0)||((flags&DEGRADED)!=0&&reason==0))throw invalid();
        }
        public boolean full(){return (flags&FULL)!=0;}
    }
    /** Payload defensivo; o fragmento só existe se comprimentos/contagens forem canônicos. */
    public record Part(Header header,int section,int index,int count,int total,byte[] payload) implements Protocol.Message {
        public Part {
            Objects.requireNonNull(header);Objects.requireNonNull(payload);
            int maximum=maximum(section);
            int expected=total>0?(total+FRAGMENT_BYTES-1)/FRAGMENT_BYTES:0;
            if(total<1||total>maximum||count!=expected||index<0||index>=count
                    ||payload.length!=Math.min(FRAGMENT_BYTES,total-index*FRAGMENT_BYTES))throw invalid();
            payload=payload.clone();
        }
        @Override public byte[] payload(){return payload.clone();}
    }
    /** Teto da seção validado antes de qualquer buffer de remontagem. */
    static int maximum(int section){return switch(section){case 0->G_BYTES;case 1->K_BYTES;case 2->P_BYTES;default->throw invalid();};}
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Contrato de apresentação inválido");}
    private static void uuid(DataOutputStream out,UUID id)throws IOException {out.writeLong(id.getMostSignificantBits());out.writeLong(id.getLeastSignificantBits());}
    private static UUID uuid(DataInputStream in)throws IOException {return new UUID(in.readLong(),in.readLong());}

    /** Escreve apenas tipos novos; o Protocol continua responsável pelo prefixo/envelope e MAX_FRAME. */
    static void write(DataOutputStream out,Protocol.Message message)throws IOException {
        int type=message instanceof Proof?PROOF:message instanceof Part?CUT_PART:message instanceof Ack?ACK:REFUSAL;
        out.writeByte(type);out.writeShort(SCHEMA);
        if(message instanceof Proof p){uuid(out,p.authority());out.writeLong(p.context());out.writeInt(APPLICATION);
            out.writeShort(Protocol.MAX_FRAME);for(int n:new int[]{7,2,18,32,p.hz(),1})out.writeByte(n);}
        else if(message instanceof Ack a){uuid(out,a.authority());out.writeLong(a.context());out.writeLong(a.cut());out.writeLong(a.frontier());}
        else if(message instanceof Refusal r){out.writeInt(APPLICATION);out.writeByte(r.reason());}
        else if(message instanceof Part p){var h=p.header();uuid(out,h.authority());out.writeLong(h.context());
            out.writeLong(h.cut());out.writeLong(h.tick());out.writeLong(h.frontier());out.write(HexFormat.of().parseHex(h.hash()));
            byte[] region=h.region().getBytes(StandardCharsets.US_ASCII);out.writeByte(region.length);out.write(region);
            out.writeByte(h.flags());out.writeByte(h.reason());out.writeByte(p.section());out.writeByte(p.index());
            out.writeByte(p.count());out.writeShort(p.total());out.writeShort(p.payload.length);out.write(p.payload);}
        else throw new IOException("Mensagem de apresentação desconhecida");
    }

    /** Parser estrito: valida teto e metadados antes de ler/alocar payloads declarados pela rede. */
    static Protocol.Message read(DataInputStream in,int type)throws IOException {
        if(in.readUnsignedShort()!=SCHEMA)throw new IOException("Schema incompatível");
        if(type==REFUSAL){if(in.readInt()!=APPLICATION)throw new IOException("Aplicação incompatível");return new Refusal(in.readUnsignedByte());}
        var authority=uuid(in);long context=in.readLong();
        if(type==ACK)return new Ack(authority,context,in.readLong(),in.readLong());
        if(type==PROOF){if(in.readInt()!=APPLICATION||in.readUnsignedShort()!=Protocol.MAX_FRAME)
                throw new IOException("Prova incompatível");
            int sections=in.readUnsignedByte(),participants=in.readUnsignedByte(),slots=in.readUnsignedByte(),ledger=in.readUnsignedByte();
            int hz=in.readUnsignedByte(),flags=in.readUnsignedByte();
            if(sections!=7||participants!=2||slots!=18||ledger!=32||flags!=1)throw new IOException("Limites incompatíveis");
            return new Proof(authority,context,hz);}
        if(type!=CUT_PART)throw new IOException("Tipo de apresentação desconhecido");
        long cut=in.readLong(),tick=in.readLong(),frontier=in.readLong();
        String hash=HexFormat.of().formatHex(exact(in,32));int regionSize=in.readUnsignedByte();
        if(regionSize<1||regionSize>31)throw new IOException("Região excessiva");
        byte[] region=exact(in,regionSize);for(byte b:region)if(b<32||b>126)throw new IOException("Região inválida");
        var header=new Header(authority,context,cut,tick,frontier,hash,new String(region,StandardCharsets.US_ASCII),in.readUnsignedByte(),in.readUnsignedByte());
        int section=in.readUnsignedByte(),index=in.readUnsignedByte(),count=in.readUnsignedByte(),total=in.readUnsignedShort(),length=in.readUnsignedShort();
        int maximum=maximum(section);
        if(total<1||total>maximum||count!=(total+FRAGMENT_BYTES-1)/FRAGMENT_BYTES||index>=count
                ||length!=Math.min(FRAGMENT_BYTES,total-index*FRAGMENT_BYTES)||length>in.available())throw new IOException("Fragmento inválido");
        return new Part(header,section,index,count,total,exact(in,length));
    }
    static byte[] exact(DataInputStream in,int size)throws IOException {
        byte[] bytes=in.readNBytes(size);if(bytes.length!=size)throw new EOFException("Dados interrompidos");return bytes;
    }
}
