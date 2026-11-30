package com.projetok.multiplayer;

import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Escrita e modelo de validação da proposta: não fornece codec nem transporte ao runtime. */
class ScaleWireRecoveryFixtureTest {
    interface Fields { void write(DataOutputStream out)throws IOException; }
    private static void identity(DataOutputStream o)throws IOException {o.writeLong(1);o.writeLong(2);o.writeLong(1);o.writeLong(1);}
    private static void recipient(DataOutputStream o)throws IOException {o.writeInt(1);o.writeLong(1);}
    private static void nonce(DataOutputStream o)throws IOException {o.writeLong(3);o.writeLong(4);}
    private static void hash(DataOutputStream o)throws IOException {o.write(new byte[32]);}
    private static void text(DataOutputStream o,String value,int cap)throws IOException {
        var encoded=StandardCharsets.UTF_8.newEncoder().onMalformedInput(CodingErrorAction.REPORT).encode(CharBuffer.wrap(value));
        if(cap>255||encoded.remaining()>cap)throw new IllegalArgumentException();
        o.writeByte(encoded.remaining());while(encoded.hasRemaining())o.writeByte(encoded.get());
    }
    private static byte[] frame(int opcode,boolean addressed,Fields fields)throws IOException {
        var bytes=new ByteArrayOutputStream();var o=new DataOutputStream(bytes);
        o.writeByte(1);o.writeByte(opcode);o.writeShort(1);o.writeShort(1);
        if(addressed){identity(o);recipient(o);}fields.write(o);return bytes.toByteArray();
    }
    private static void size(int op,int expected,boolean addressed,Fields fields)throws IOException {
        assertEquals(expected,frame(op,addressed,fields).length,"opcode="+op);
    }
    @Test void everyControlHasMaterializedFieldsAndExactMaximumLength()throws Exception {
        size(33,70,false,o->{identity(o);hash(o);});
        size(34,39,false,o->{o.writeByte(8);hash(o);});
        size(37,58,true,o->o.writeLong(1));size(38,66,true,o->{o.writeLong(1);o.writeLong(1);});
        size(40,71,true,o->{o.writeInt(1);o.writeLong(1);o.writeLong(1);o.writeByte(2);});
        size(41,58,true,o->o.writeLong(0));
        size(42,128,true,o->{o.writeByte(4);for(int i=0;i<4;i++)o.writeLong(1);o.writeInt(0);
            nonce(o);o.writeLong(0);o.writeLong(1);o.writeShort(66);o.writeShort(50);o.writeInt(0);o.writeByte(1);});
        size(43,122,true,o->{o.writeLong(1);o.writeLong(1);o.writeLong(1);hash(o);nonce(o);});
        size(44,67,true,o->{o.writeLong(1);o.writeByte(0);o.writeFloat(1);o.writeFloat(0);});
        for(int op:List.of(45,53))size(op,91,true,o->{o.writeLong(1);o.writeByte(0);text(o,"x".repeat(31),31);});
        size(46,79,true,o->{o.writeLong(1);o.writeByte(5);o.writeInt(100);o.writeLong(1);o.writeFloat(1);o.writeFloat(2);});
        size(47,344,false,o->{o.writeByte(9);text(o,"\u754c".repeat(80),240);for(int i=0;i<3;i++)text(o,"x".repeat(31),31);});
        size(48,106,true,o->{hash(o);o.writeLong(0);nonce(o);});
        size(49,104,true,o->{nonce(o);o.writeByte(8);for(int i=0;i<4;i++)o.writeLong(i);o.writeShort(66);o.writeShort(50);o.writeByte(1);});
        size(50,2897,true,o->{o.writeByte(1);o.writeLong(1);hash(o);o.writeInt(0);o.writeShort(2800);o.write(new byte[2800]);});
        for(int op:List.of(51,52))size(op,14,false,o->o.writeLong(1));
        size(54,122,true,o->{o.writeLong(1);text(o,"x".repeat(31),31);text(o,"y".repeat(31),31);});
        size(55,102,true,o->{hash(o);for(int i=0;i<5;i++)o.writeInt(1);});
        size(56,114,true,o->{hash(o);o.writeLong(1);o.writeLong(1);for(int i=0;i<4;i++)o.writeInt(1);});
        for(int c:List.of(2,5,10,20,30,50)){
            int g=3745+388*c,k=97,p=2+76*c,l=Math.max(32,16+c),r=Math.max(512,256*c);
            size(32,195,false,o->{identity(o);hash(o);hash(o);
                o.writeByte(c);o.writeByte(Math.min(c,4));o.writeShort(c+6);
                for(int n:new int[]{c,30,10,8,4,4})o.writeByte(n);
                for(int ms:new int[]{2000,10000,500,250,5000,100})o.writeInt(ms);
                o.writeShort(4096);o.writeShort(3971);o.writeInt(g+k+p);
                o.writeInt(g);o.writeInt(k);o.writeInt(p);
                int f=(g+3970)/3971+2;for(int n:new int[]{(g+3970)/3971,1,1,f})o.writeByte(n);
                o.writeShort(24);o.writeShort(4096);o.writeShort(160);o.writeInt(r);o.writeInt(160*r);
                o.writeByte(c);o.writeShort(l);o.writeShort(l);o.writeByte(24);
                for(int n:new int[]{1,1,4,4})o.writeByte(n);
                o.writeShort(40);o.writeShort(256);o.writeByte(7);o.writeByte(0);o.writeInt(5000);o.writeByte(c);
            });
            // Mesmo cabeçalho de página para eventos e términos, sem fragmentação.
            for(int op:List.of(36,39))size(op,80,true,o->{o.writeLong(0);o.writeLong(1);o.writeShort(1);o.writeInt(0);o.writeLong(1);});
            size(35,125,false,o->{identity(o);o.writeLong(1);o.writeLong(1);o.writeLong(1);hash(o);text(o,"village",7);
                for(int n:new int[]{1,0,0,0,(g+3970)/3971})o.writeByte(n);o.writeInt(g);o.writeShort(0);recipient(o);});
        }
    }
    /** Modelo checa todos os metadados antes de permitir a reserva; nenhuma multiplicação int sem cap. */
    private static int checkedSection(int c,int section,long total,long index,long count,long length,int body){
        if(!List.of(2,5,10,20,30,50).contains(c)||section<0||section>2||body<6||body>4096)throw new IllegalArgumentException();
        long cap=switch(section){case 0->3745L+388*c;case 1->97;default->2L+76*c;};
        if(total<1||total>cap||count!=(total+3970)/3971||index<0||index>=count)throw new IllegalArgumentException();
        long expected=Math.min(3971,total-index*3971);
        if(length!=expected||body!=125+length)throw new IllegalArgumentException();return Math.toIntExact(total);
    }
    @Test void multibyteStringsAndFragmentMetadataRejectOversizeBeforeReservation()throws Exception {
        var o=new DataOutputStream(new ByteArrayOutputStream());text(o,"\u754c".repeat(80),240);
        assertThrows(IllegalArgumentException.class,()->text(o,"\u754c".repeat(81),240));
        assertThrows(CharacterCodingException.class,()->text(o,"\uD800",240));
        assertThrows(IllegalArgumentException.class,()->text(o,"x".repeat(32),31));
        for(int c:List.of(2,5,10,20,30,50))for(int section=0;section<3;section++){
            int part=section,total=switch(part){case 0->3745+388*c;case 1->97;default->2+76*c;};
            int count=(total+3970)/3971;
            for(int index=0;index<count;index++){
                int length=Math.min(3971,total-index*3971);assertEquals(total,checkedSection(c,part,total,index,count,length,125+length));
            }
            assertThrows(IllegalArgumentException.class,()->checkedSection(c,part,0xffff_ffffL,0,255,3971,4096));
            assertThrows(IllegalArgumentException.class,()->checkedSection(c,part,total,0,count+1,3971,4096));
            assertThrows(IllegalArgumentException.class,()->checkedSection(c,part,total,count,count,1,126));
            assertThrows(IllegalArgumentException.class,()->checkedSection(c,part,total,0,count,65535,4096));
        }
    }
}
