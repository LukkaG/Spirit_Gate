package com.projetok.multiplayer;

import java.io.IOException;
import java.security.*;
import java.util.*;
import java.util.function.LongSupplier;

/** Uma montagem finita por consumidor; duplicatas não renovam o prazo absoluto de 500ms. */
public final class ScaleAssembly {
    public record Complete(ScaleProtocol.Part header,ScaleCutCodec.State state) { }
    private final ScaleProtocol.Contract contract;
    private final ScaleProtocol.Destination destination;
    private final LongSupplier clock;
    private ScaleProtocol.Part header,completed;
    private final byte[][] sections=new byte[3][];
    private final boolean[][] present=new boolean[3][];
    private final Map<String,byte[]> completedHashes=new HashMap<>(),hashes=new HashMap<>();
    private long started;
    private int reserved;
    private boolean failed;
    public ScaleAssembly(ScaleProtocol.Contract contract,ScaleProtocol.Destination destination,LongSupplier clock){
        this.contract=Objects.requireNonNull(contract);this.destination=Objects.requireNonNull(destination);this.clock=Objects.requireNonNull(clock);
    }
    private static void check(boolean valid)throws IOException {if(!valid)throw new IOException("Montagem SCALE inválida");}
    private static String key(ScaleProtocol.Part p){return p.section()+":"+p.index();}
    private byte[] hash(ScaleProtocol.Part p)throws IOException {
        try{return MessageDigest.getInstance("SHA-256").digest(ScaleProtocol.encodePart(p,contract));}
        catch(NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }
    private static boolean same(ScaleProtocol.Part a,ScaleProtocol.Part b){
        return a.identity().equals(b.identity())&&a.destination().equals(b.destination())&&a.cut()==b.cut()&&a.tick()==b.tick()&&a.frontier()==b.frontier()
                &&Arrays.equals(a.hash(),b.hash())&&a.region().equals(b.region())&&a.flags()==b.flags()&&a.reason()==b.reason();
    }
    /** Expiração invalida o estado parcial; nenhuma aplicação ou ACK é produzido. */
    public void checkDeadline()throws IOException {
        if(header!=null&&clock.getAsLong()-started>=500_000_000L){discard();failed=true;throw new IOException("Prazo absoluto da montagem SCALE");}
        check(!failed);
    }
    private void discard(){header=null;Arrays.fill(sections,null);Arrays.fill(present,null);hashes.clear();reserved=0;}
    /** Metadados já decodificados são revalidados antes da reserva da seção. */
    public Complete accept(ScaleProtocol.Part part)throws IOException {
        try{
            checkDeadline();ScaleProtocol.validate(part,contract);check(part.destination().equals(destination));
            if(completed!=null&&part.cut()<=completed.cut()){
                check(same(part,completed)&&MessageDigest.isEqual(hash(part),completedHashes.getOrDefault(key(part),new byte[0])));return null;
            }
            if(header==null){header=part;started=clock.getAsLong();}else check(same(header,part));
            int section=part.section();
            if(sections[section]==null){
                check((long)reserved+part.total()<=contract.assembly());reserved+=part.total();
                sections[section]=new byte[part.total()];present[section]=new boolean[part.count()];
            }
            check(sections[section].length==part.total()&&present[section].length==part.count());
            byte[] bytes=part.data();int offset=part.index()*ScaleProtocol.FRAGMENT;
            if(present[section][part.index()])check(Arrays.equals(bytes,Arrays.copyOfRange(sections[section],offset,offset+bytes.length)));
            else{System.arraycopy(bytes,0,sections[section],offset,bytes.length);present[section][part.index()]=true;hashes.put(key(part),hash(part));}
            for(int s=0;s<3;s++){if(present[s]==null)return null;for(boolean received:present[s])if(!received)return null;}
            var result=new Complete(header,ScaleCutCodec.decode(sections,header,contract));checkDeadline();completed=header;completedHashes.clear();completedHashes.putAll(hashes);discard();return result;
        }catch(IOException bad){discard();failed=true;throw bad;}
    }
    /** Contexto descartado não preserva bytes, fingerprints ou baseline anterior. */
    public void close(){discard();completed=null;completedHashes.clear();failed=true;}
    public int reservedBytes(){return reserved;}
}
