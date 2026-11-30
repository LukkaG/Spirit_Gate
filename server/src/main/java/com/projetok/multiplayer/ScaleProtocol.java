package com.projetok.multiplayer;

import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.security.*;
import java.util.*;

/** Codec experimental SCALE isolado: não modifica o parser nem os bytes das aplicações anteriores. */
public final class ScaleProtocol {
    public static final int APPLICATION=9, SCHEMA=1, REVISION=2, MAX_BODY=4096, FRAGMENT=3971;
    private ScaleProtocol() { }
    /** Autoridade compartilhada e contexto/geração da observação individual, sem autenticação de conta. */
    public record Identity(UUID authority,long context,long generation) {
        public Identity { Objects.requireNonNull(authority);positive(context);positive(generation); }
    }
    /** Participação atribuída exclusivamente pelo servidor. */
    public record Destination(int participant,long generation) {
        public Destination { if(participant<1)throw invalid();positive(generation); }
    }
    /** Valores imutáveis de um controle; o esquema de campos é determinado pelo opcode. */
    public record Control(int opcode,Identity identity,Destination destination,List<Object> fields) {
        public Control {
            if(opcode<32||opcode>56||opcode==35||opcode==36||opcode==39)throw invalid();
            fields=freeze(fields);
        }
        @Override public List<Object> fields(){return freeze(fields);}
    }
    /** Um fragmento não é uma baseline; metadados completos antecedem qualquer montagem. */
    public record Part(Identity identity,long cut,long tick,long frontier,byte[] hash,String region,
            int flags,int reason,int section,int index,int count,int total,Destination destination,byte[] data) {
        public Part { hash=hash.clone();data=data.clone(); }
        @Override public byte[] hash(){return hash.clone();}
        @Override public byte[] data(){return data.clone();}
    }
    /** Perfil negociado; não habilita transporte ou capacidade operacional. */
    public record Contract(Identity identity,byte[] hash,int capacity,int snapshotHz) {
        public Contract {
            Objects.requireNonNull(identity);hash=hash.clone();
            if(hash.length!=32||!List.of(2,5,10,20,30,50).contains(capacity)
                    ||!List.of(10,15,30).contains(snapshotHz))throw invalid();
        }
        @Override public byte[] hash(){return hash.clone();}
        public int maximum(int section){return switch(section){case 0->3745+388*capacity;case 1->97;case 2->2+76*capacity;default->throw invalid();};}
        public int assembly(){return 3844+464*capacity;}
        public int ledger(){return Math.max(32,16+capacity);}
        public int retention(){return Math.max(512,256*capacity);}
    }
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Campo SCALE inválido");}
    private static void positive(long n){if(n<1)throw invalid();}
    private static List<Object> freeze(List<Object> fields){
        Objects.requireNonNull(fields);var result=new ArrayList<Object>(fields.size());
        for(Object value:fields)result.add(value instanceof byte[] bytes?bytes.clone():Objects.requireNonNull(value));
        return Collections.unmodifiableList(result);
    }
    private static void check(boolean valid)throws IOException {if(!valid)throw new IOException("Mensagem SCALE inválida");}
    private static void identity(DataOutputStream out,Identity i)throws IOException {
        check(i!=null);out.writeLong(i.authority().getMostSignificantBits());out.writeLong(i.authority().getLeastSignificantBits());out.writeLong(i.context());out.writeLong(i.generation());
    }
    private static Identity identity(DataInputStream in)throws IOException {return new Identity(new UUID(in.readLong(),in.readLong()),in.readLong(),in.readLong());}
    private static void destination(DataOutputStream out,Destination d)throws IOException {check(d!=null);out.writeInt(d.participant());out.writeLong(d.generation());}
    private static Destination destination(DataInputStream in)throws IOException {return new Destination(in.readInt(),in.readLong());}
    private static void header(DataOutputStream out,int opcode)throws IOException {out.writeByte(1);out.writeByte(opcode);out.writeShort(SCHEMA);out.writeShort(REVISION);}
    private static int header(DataInputStream in)throws IOException {check(in.readUnsignedByte()==1);int op=in.readUnsignedByte();check(op>=32&&op<=56&&in.readUnsignedShort()==SCHEMA&&in.readUnsignedShort()==REVISION);return op;}
    private static byte[] exact(DataInputStream in,int size)throws IOException {check(size>=0&&size<=in.available());byte[] bytes=in.readNBytes(size);if(bytes.length!=size)throw new EOFException();return bytes;}
    private static void end(DataInputStream in)throws IOException {check(in.available()==0);}
    private static DataInputStream input(byte[] bytes)throws IOException {check(bytes!=null&&bytes.length>=6&&bytes.length<=MAX_BODY);return new DataInputStream(new ByteArrayInputStream(bytes));}
    /** O prefixo é recusado antes da alocação do corpo; leitura parcial jamais retorna um frame. */
    public static byte[] readFrame(InputStream stream)throws IOException {
        var in=new DataInputStream(stream);int n=in.readInt();check(n>=6&&n<=MAX_BODY);
        byte[] body=in.readNBytes(n);if(body.length!=n)throw new EOFException("Frame SCALE truncado");return body;
    }
    /** Escreve um único corpo validado; o chamador conserva a propriedade do writer. */
    public static void writeFrame(OutputStream stream,byte[] body)throws IOException {
        input(body);var out=new DataOutputStream(stream);out.writeInt(body.length);out.write(body);out.flush();
    }
    /** UTF-8 estrito com limite em bytes e gramática explícita; nunca substitui nem trunca. */
    static String text(DataInputStream in,int cap,String grammar)throws IOException {
        int n=in.readUnsignedByte();check(n<=cap);String value=StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(exact(in,n))).toString();
        check(value.indexOf(0)<0&&(grammar==null||value.matches(grammar)));return value;
    }
    static void text(DataOutputStream out,String value,int cap,String grammar)throws IOException {
        check(value!=null&&value.indexOf(0)<0&&(grammar==null||value.matches(grammar)));
        var data=StandardCharsets.UTF_8.newEncoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).encode(CharBuffer.wrap(value));
        check(data.remaining()<=cap);out.writeByte(data.remaining());while(data.hasRemaining())out.writeByte(data.get());
    }
    static final String KEY="[a-z][a-z0-9_]{0,30}";
    private static boolean addressed(int op){return op!=32&&op!=33&&op!=34&&op!=47&&op!=51&&op!=52;}
    // Tipos: l=contador não negativo, q=positivo, s=sequência de pedido, i=i32, u=u32 implementável,
    // b=u8, w=u16, f=f32 finito, h=SHA256, n=UUID, t=nome, k=chave, a=aparência, d=bloco CONTENT.
    private static String shape(int opcode){return switch(opcode){
        case 33->"h";case 34->"bh";case 37,41->"l";case 38->"ql";case 40->"uq qb".replace(" ","");
        case 42->"bllllinllwwub";case 43->"qllhn";case 44->"sbff";case 45,53->"sbk";
        case 46->"sb ulff".replace(" ","");case 47->"btkaa";case 48->"hln";
        case 49->"nbllllwwb";case 50->"bqhud";case 51,52->"q";case 54->"saa";
        case 55->"hiiiii";case 56->"hlliiii";default->throw invalid();};}
    private static long number(Object value)throws IOException {check(value instanceof Integer||value instanceof Long);return ((Number)value).longValue();}
    private static void field(DataOutputStream out,char type,Object value)throws IOException {
        if("lqsiubw".indexOf(type)>=0){long n=number(value);switch(type){
            case 'l'->{check(n>=0);out.writeLong(n);}case 'q'->{check(n>0);out.writeLong(n);}
            case 's'->{check(n>0&&n<=1_000_000_000_000L);out.writeLong(n);}
            case 'i'->{check(n>=Integer.MIN_VALUE&&n<=Integer.MAX_VALUE);out.writeInt((int)n);}
            case 'u'->{check(n>=0&&n<=Integer.MAX_VALUE);out.writeInt((int)n);}
            case 'b'->{check(n>=0&&n<=255);out.writeByte((int)n);}case 'w'->{check(n>=0&&n<=65535);out.writeShort((int)n);}
        }return;}
        switch(type){
            case 'f'->{check(value instanceof Float&&Float.isFinite((Float)value));out.writeFloat((Float)value);}
            case 'h'->{check(value instanceof byte[]&&((byte[])value).length==32);out.write((byte[])value);}
            case 'n'->{check(value instanceof UUID);var n=(UUID)value;out.writeLong(n.getMostSignificantBits());out.writeLong(n.getLeastSignificantBits());}
            case 't','k','a'->{check(value instanceof String);text(out,(String)value,type=='t'?240:31,type=='k'?KEY:type=='a'?"[a-z][a-z0-9_]{0,30}|none":null);}
            case 'd'->{check(value instanceof byte[]&&((byte[])value).length<=2800);out.writeShort(((byte[])value).length);out.write((byte[])value);}
            default->throw new IOException("Tipo interno SCALE desconhecido");
        }
    }
    private static Object field(DataInputStream in,char type)throws IOException {
        return switch(type){case 'l'->{long n=in.readLong();check(n>=0);yield n;}
            case 'q','s'->{long n=in.readLong();check(n>0&&(type!='s'||n<=1_000_000_000_000L));yield n;}
            case 'i'->in.readInt();case 'u'->{int n=in.readInt();check(n>=0);yield n;}
            case 'b'->in.readUnsignedByte();case 'w'->in.readUnsignedShort();
            case 'f'->{float n=in.readFloat();check(Float.isFinite(n));yield n;}
            case 'h'->exact(in,32);case 'n'->new UUID(in.readLong(),in.readLong());
            case 't'->text(in,240,null);case 'k'->text(in,31,KEY);case 'a'->text(in,31,"[a-z][a-z0-9_]{0,30}|none");
            case 'd'->{int n=in.readUnsignedShort();check(n<=2800);yield exact(in,n);}
            default->throw new IOException("Tipo interno SCALE desconhecido");};
    }
    private static long n(Control c,int index){return ((Number)c.fields.get(index)).longValue();}
    private static void semantics(Control c,Contract contract)throws IOException {
        int op=c.opcode();if(c.identity()!=null&&contract!=null)check(c.identity().equals(contract.identity()));
        switch(op){
            case 34->check(n(c,0)>=1&&n(c,0)<=8);
            case 40->check(n(c,0)>0&&n(c,3)==2);
            case 42->{check(n(c,0)<=4&&n(c,5)>=0&&n(c,5)<=63&&n(c,11)<=5000&&n(c,12)<=4);
                check(n(c,7)<=n(c,2)&&n(c,8)==n(c,2)-n(c,7));
                if(contract!=null)check(n(c,9)<=contract.ledger()&&n(c,10)<=contract.capacity());}
            case 44->{check(n(c,1)<=3);check(Math.abs((Float)c.fields.get(2))<=1&&Math.abs((Float)c.fields.get(3))<=1);}
            case 45->check(n(c,1)<=10);
            case 46->{check(n(c,1)>=1&&n(c,1)<=5&&n(c,2)<2_000_000);point((Float)c.fields.get(4),(Float)c.fields.get(5));}
            case 47->{check(n(c,0)==APPLICATION);try{new SessionCharacterSelection((String)c.fields.get(1),(String)c.fields.get(2),(String)c.fields.get(3),(String)c.fields.get(4));}catch(IllegalArgumentException bad){throw new IOException("Personagem SCALE inválido",bad);}}
            case 49->{check(n(c,1)>=1&&n(c,1)<=8&&n(c,8)<=1&&n(c,2)<=n(c,3));if(contract!=null)check(n(c,6)<=contract.ledger()&&n(c,7)<=contract.capacity());}
            case 50->{long kind=n(c,0),index=n(c,3);int length=((byte[])c.fields.get(4)).length;
                check(kind<=8&&kind!=7&&index<=4*1024*1024&&index+length<=4*1024*1024);
                if(kind!=1)check(length==0);if(kind>=4)check(index==0);}
            case 53->check(n(c,1)<=4);
            case 55->new GameplayProtocol.Attributes(HexFormat.of().formatHex((byte[])c.fields.get(0)),(int)n(c,1),(int)n(c,2),(int)n(c,3),(int)n(c,4),(int)n(c,5));
            case 56->{check(n(c,1)>=0&&n(c,2)>0&&n(c,2)<=1_000_000_000_000L&&n(c,3)>=0&&n(c,3)<=10000&&n(c,4)>=0&&n(c,4)<=n(c,5));
                check(n(c,5)==com.projetok.domain.combat.EnergyRules.maximum((int)n(c,3))&&n(c,6)==com.projetok.domain.combat.EnergyRules.regenerationPermille((int)n(c,3)));}
            default->{ }
        }
        if(contract!=null){
            int index=switch(op){case 33,48,55,56->0;case 43->3;case 50->2;default->-1;};
            if(index>=0)check(MessageDigest.isEqual((byte[])c.fields.get(index),
                    op==33||op==43||op==48?digest(offer(contract)):contract.hash));
        }
    }
    static void point(float x,float y)throws IOException {check(Float.isFinite(x)&&Float.isFinite(y)&&x>=0&&x<=960&&y>=0&&y<=640);}
    /** Serializa campos tipados pelo esquema e valida a mesma semântica exigida do leitor. */
    public static byte[] encode(Control c,Contract contract)throws IOException {
        try {
            check(c.opcode()!=32);semantics(c,contract);var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);header(out,c.opcode());
            if(c.opcode()==33||addressed(c.opcode()))identity(out,c.identity());
            if(addressed(c.opcode()))destination(out,c.destination());else check(c.destination()==null);
            String shape=shape(c.opcode());check(c.fields.size()==shape.length());
            for(int i=0;i<shape.length();i++)field(out,shape.charAt(i),c.fields.get(i));check(bytes.size()<=MAX_BODY);return bytes.toByteArray();
        }catch(IllegalArgumentException|ClassCastException|IndexOutOfBoundsException bad){throw new IOException("Controle SCALE malformado",bad);}
    }
    /** Contexto e destinatário são conferidos antes de expor o controle ao dispatcher. */
    public static Control decodeControl(byte[] body,Contract contract,Destination expected)throws IOException {
        try {
            var in=input(body);int op=header(in);check(op!=32&&op!=35&&op!=36&&op!=39);
            Identity i=op==33||addressed(op)?identity(in):null;Destination d=addressed(op)?destination(in):null;
            if(i!=null&&contract!=null)check(i.equals(contract.identity()));if(d!=null&&expected!=null)check(d.equals(expected));
            var fields=new ArrayList<Object>();for(char type:shape(op).toCharArray())fields.add(field(in,type));end(in);
            var result=new Control(op,i,d,fields);semantics(result,contract);return result;
        }catch(IllegalArgumentException bad){throw new IOException("Controle SCALE malformado",bad);}
    }
    /** Oferta canônica de 195 bytes, com todos os orçamentos aprovados explicitamente materializados. */
    public static byte[] offer(Contract c)throws IOException {
        var bytes=new ByteArrayOutputStream(195);var out=new DataOutputStream(bytes);header(out,32);identity(out,c.identity());out.write(new byte[32]);out.write(c.hash());
        int capacity=c.capacity(),g=c.maximum(0),k=c.maximum(1),p=c.maximum(2),f=(g+3970)/3971;
        out.writeByte(capacity);out.writeByte(Math.min(capacity,4));out.writeShort(capacity+6);
        for(int value:new int[]{capacity,30,c.snapshotHz(),8,4,4})out.writeByte(value);
        for(int value:new int[]{2000,10000,500,250,5000,100})out.writeInt(value);
        out.writeShort(4096);out.writeShort(3971);out.writeInt(c.assembly());out.writeInt(g);out.writeInt(k);out.writeInt(p);
        for(int value:new int[]{f,1,1,f+2})out.writeByte(value);
        out.writeShort(24);out.writeShort(4096);out.writeShort(160);out.writeInt(c.retention());out.writeInt(160*c.retention());
        out.writeByte(capacity);out.writeShort(c.ledger());out.writeShort(c.ledger());out.writeByte(24);
        for(int value:new int[]{1,1,4,4})out.writeByte(value);
        out.writeShort(40);out.writeShort(256);out.writeByte(7);out.writeByte(1);out.writeInt(5000);out.writeByte(capacity);
        byte[] result=bytes.toByteArray();check(result.length==195);System.arraycopy(digest(result),0,result,38,32);return result;
    }
    /** Digest exclui envelope/opcode e seu próprio campo; não aceita ofertas parcialmente equivalentes. */
    public static byte[] digest(byte[] offer)throws IOException {
        check(offer.length==195);try{var digest=MessageDigest.getInstance("SHA-256");digest.update(offer,2,36);digest.update(offer,70,125);return digest.digest();}
        catch(NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }
    public static Contract decodeOffer(byte[] body)throws IOException {
        try{var in=input(body);check(body.length==195&&header(in)==32);Identity i=identity(in);exact(in,32);byte[] hash=exact(in,32);
            int c=in.readUnsignedByte();exact(in,5);int hz=in.readUnsignedByte();var contract=new Contract(i,hash,c,hz);
            check(MessageDigest.isEqual(body,offer(contract)));return contract;
        }catch(IllegalArgumentException bad){throw new IOException("Oferta SCALE inválida",bad);}
    }
    /** Confere tamanho de seção, contagem e comprimento com aritmética long antes de reservar buffers. */
    static void validate(Part p,Contract c)throws IOException {
        check(p.identity()!=null&&p.identity().equals(c.identity())&&p.destination()!=null&&p.cut()>0&&p.tick()>=0&&p.frontier()>=0);
        check(p.hash.length==32&&MessageDigest.isEqual(p.hash,c.hash)&&List.of("forest","village").contains(p.region()));
        check((p.flags()&~31)==0&&((p.flags()&3)==1||(p.flags()&3)==2)&&p.reason()>=0&&p.reason()<=3&&((p.flags()&1)==0||p.reason()==0));
        check(p.section()>=0&&p.section()<3);long total=p.total(),count=(total+3970L)/3971L;
        check(total>0&&total<=c.maximum(p.section())&&p.count()==count&&p.index()>=0&&p.index()<count);
        long length=Math.min(3971L,total-p.index()*3971L);check(p.data.length==length);
    }
    /** O cabeçalho real mede 124B em forest e 125B em village; não há padding. */
    public static byte[] encodePart(Part p,Contract c)throws IOException {
        validate(p,c);var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);header(out,35);identity(out,p.identity());
        out.writeLong(p.cut());out.writeLong(p.tick());out.writeLong(p.frontier());out.write(p.hash);text(out,p.region(),7,"forest|village");
        out.writeByte(p.flags());out.writeByte(p.reason());out.writeByte(p.section());out.writeByte(p.index());out.writeByte(p.count());out.writeInt(p.total());out.writeShort(p.data.length);destination(out,p.destination());out.write(p.data);check(bytes.size()<=4096);return bytes.toByteArray();
    }
    public static Part decodePart(byte[] body,Contract c,Destination expected)throws IOException {
        try{var in=input(body);check(header(in)==35);var i=identity(in);check(i.equals(c.identity()));long cut=in.readLong(),tick=in.readLong(),frontier=in.readLong();
            byte[] hash=exact(in,32);check(MessageDigest.isEqual(hash,c.hash));String region=text(in,7,"forest|village");
            int flags=in.readUnsignedByte(),reason=in.readUnsignedByte(),section=in.readUnsignedByte(),index=in.readUnsignedByte(),count=in.readUnsignedByte();
            long total=Integer.toUnsignedLong(in.readInt());int length=in.readUnsignedShort();Destination d=destination(in);check(expected==null||d.equals(expected));
            check(section<3&&total>0&&total<=c.maximum(section)&&count==(total+3970)/3971&&index<count
                    &&length==Math.min(3971L,total-index*3971L)&&length==in.available());
            var part=new Part(i,cut,tick,frontier,hash,region,flags,reason,section,index,count,(int)total,d,exact(in,length));validate(part,c);end(in);return part;
        }catch(IllegalArgumentException bad){throw new IOException("Fragmento SCALE inválido",bad);}
    }
}
