package com.projetok.multiplayer;

import java.io.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Fixtures de escrita da proposta, em teste: não são codec TCP nem decodificador SCALE aprovado. */
class ScaleWireProposalFixtureTest {
    static void text(DataOutputStream out,String value)throws IOException {
        var bytes=value.getBytes(java.nio.charset.StandardCharsets.UTF_8);out.writeByte(bytes.length);out.write(bytes);
    }
    static String key(int n,int index){return "x".repeat(n-3)+String.format(java.util.Locale.ROOT,"%03d",index);}
    static byte[] g(int capacity)throws IOException {
        var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);
        out.writeByte(capacity+6);
        for(int id=1;id<=capacity+6;id++){
            out.writeInt(id);out.writeLong(1);out.writeByte(id<=capacity?0:1);text(out,"\u754c".repeat(80));
            out.writeFloat(140);out.writeFloat(300);out.writeInt(100);out.writeInt(100);out.writeFloat(100);
            out.writeInt(10);out.writeBoolean(id>capacity);out.writeFloat(1);out.writeFloat(0);out.writeByte(0);
        }
        out.writeByte(capacity);
        for(int id=1;id<=capacity;id++){out.writeInt(id);text(out,key(31,1));text(out,key(31,2));text(out,key(31,3));}
        out.writeByte(0);out.writeByte(8);
        for(int i=0;i<8;i++){text(out,key(31,i));text(out,"UNAVAILABLE");out.writeInt(1);out.writeInt(2);}
        out.writeByte(20);
        for(int i=0;i<20;i++){out.writeUTF(key(34,i));out.writeByte(1);}
        out.writeByte(4);
        for(int i=0;i<4;i++){out.writeUTF(key(9,i));out.writeUTF(key(31,i));}
        out.writeLong(1);out.writeInt(20);out.writeLong(2);out.writeInt(10);out.writeInt(10);out.writeUTF(key(31,1));
        for(int i=0;i<4;i++)out.writeInt(0);out.writeUTF("\u754c".repeat(200));return bytes.toByteArray();
    }
    static byte[] k()throws IOException {
        var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);
        out.writeUTF("a".repeat(64));out.writeLong(1);out.writeByte(0);
        for(int i=0;i<5;i++)out.writeInt(0);out.writeByte(0);out.writeBoolean(false);return bytes.toByteArray();
    }
    static byte[] p(int capacity)throws IOException {
        var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);out.writeByte(capacity);
        for(int id=1;id<=capacity;id++){out.writeInt(id);out.writeInt(id);out.writeLong(1);}
        out.writeByte(capacity);
        for(int id=1;id<=capacity;id++){
            out.writeInt(id);out.writeLong(1);out.writeLong(1);out.writeFloat(140);out.writeFloat(300);
            out.writeLong(0);out.writeLong(32);out.writeLong(1);out.writeLong(id);
        }
        return bytes.toByteArray();
    }
    @Test void proposedFieldsMaterializeSixProfilesAndRecalculateAssembly()throws Exception {
        for(int c:List.of(2,5,10,20,30,50)){
            int g=g(c).length,k=k().length,p=p(c).length;
            assertEquals(3745+388*c,g);assertEquals(97,k);assertEquals(2+76*c,p);
            int frames=(g+3970)/3971+(k+3970)/3971+(p+3970)/3971;
            assertEquals(3844+464*c,g+k+p);
            System.out.println("SCALE004 wire C="+c+" G="+g+" K="+k+" P="+p+" assembly="+(g+k+p)+" frames="+frames+" wire="+(g+k+p+frames*129));
        }
    }
    @Test void proposedPageHeaderAndLifecycleRecordHaveExactFieldWidths()throws Exception {
        var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);
        out.writeByte(1);out.writeByte(36);out.writeShort(1);out.writeShort(1);
        out.writeLong(1);out.writeLong(2);out.writeLong(1);out.writeLong(1);
        out.writeInt(1);out.writeLong(1);out.writeLong(0);out.writeLong(1);out.writeShort(1);out.writeInt(0);out.writeLong(1);
        assertEquals(80,bytes.size());
        bytes.reset();
        out.writeLong(1);out.writeLong(32);out.writeInt(1);out.writeLong(1);out.writeByte(2);
        out.writeLong(1);out.writeByte(1);out.writeByte(0);out.writeByte(2);text(out,"forest");text(out,"thunder");
        out.writeFloat(140);out.writeFloat(300);out.writeLong(0);out.writeLong(32);out.writeLong(32);
        assertEquals(87,bytes.size());
        assertTrue(80+24*160<=4096);
    }
}
