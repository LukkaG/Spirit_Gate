package com.projetok.multiplayer;

import java.io.IOException;
import java.util.*;
import java.util.function.LongSupplier;

/** Consumidor headless independente. Somente callbacks concluídos permitem devolver recibos. */
public final class ScaleConsumer implements AutoCloseable {
    /** Aplicação síncrona: a implementação deve concluir atomicamente o estado antes de retornar. */
    public interface Application {
        void snapshot(ScaleCutCodec.State state)throws IOException;
        void event(ScalePageCodec.Event event)throws IOException;
        void terminal(ScalePageCodec.Lifecycle terminal)throws IOException;
    }
    private final Thread owner=Thread.currentThread();
    private final ScaleProtocol.Contract contract;
    private final ScaleProtocol.Destination destination;
    private final UUID nonce;
    private final Application application;
    private final LongSupplier clock;
    private final ScaleAssembly assembly;
    private final LinkedHashMap<Long,ScalePageCodec.Event> applied=new LinkedHashMap<>();
    private final LinkedHashMap<String,ScalePageCodec.Lifecycle> ledger=new LinkedHashMap<>();
    private final Map<String,ScalePageCodec.Lifecycle> pendingTerminals=new LinkedHashMap<>();
    private final Set<String> announced=new HashSet<>();
    private ScalePageCodec.Page waitingTerminals;
    private ScaleAssembly.Complete current;
    private long cursor,recoveryStarted;
    private boolean recovering,closed,resumed,applying;
    /** Baseline vem exclusivamente de WELCOME; nunca de um snapshot recebido posteriormente. */
    public ScaleConsumer(ScaleProtocol.Contract contract,ScaleProtocol.Destination destination,UUID nonce,
            long baseline,Application application,LongSupplier clock){
        if(baseline<0)throw new IllegalArgumentException();this.contract=Objects.requireNonNull(contract);this.destination=Objects.requireNonNull(destination);
        this.nonce=Objects.requireNonNull(nonce);this.application=Objects.requireNonNull(application);this.clock=Objects.requireNonNull(clock);cursor=baseline;assembly=new ScaleAssembly(contract,destination,clock);
    }
    private void requireOwner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("Fora do consumidor SCALE");}
    private static void check(boolean valid)throws IOException {if(!valid)throw new IOException("Consumidor SCALE inválido");}
    private ScaleProtocol.Control control(int op,Object...fields){return new ScaleProtocol.Control(op,contract.identity(),destination,Arrays.asList(fields));}
    private static String key(ScalePageCodec.Lifecycle e){return e.participant()+":"+e.generation()+":"+e.execution();}
    /** O watchdog pode ser consultado mesmo sem tráfego; duplicatas não renovam nenhum prazo. */
    public void checkDeadline()throws IOException {
        requireOwner();check(!closed);try{assembly.checkDeadline();check(!recovering||clock.getAsLong()-recoveryStarted<5_000_000_000L);}
        catch(IOException bad){close();throw bad;}
    }
    private void debt(){if(!recovering){recovering=true;recoveryStarted=clock.getAsLong();}}
    private void applyTerminals(List<ScaleProtocol.Control> replies)throws IOException {
        if(waitingTerminals==null)return;
        var remaining=new ArrayList<ScalePageCodec.Lifecycle>();
        for(var terminal:waitingTerminals.terminals()){
            String key=key(terminal);var previous=ledger.get(key);var pending=pendingTerminals.get(key);
            check(previous==null||previous.equals(terminal));check(pending==null||pending.equals(terminal));
            if(previous==null&&pending==null){remaining.add(terminal);continue;}
            if(previous==null){application.terminal(terminal);checkDeadline();ledger.put(key,terminal);while(ledger.size()>contract.ledger())ledger.remove(ledger.keySet().iterator().next());}
            pendingTerminals.remove(key);announced.remove(key);
            replies.add(control(40,terminal.participant(),terminal.generation(),terminal.execution(),terminal.version()));
        }
        waitingTerminals=remaining.isEmpty()?null:new ScalePageCodec.Page(waitingTerminals.identity(),waitingTerminals.destination(),0,0,waitingTerminals.head(),List.of(),remaining,true);
    }
    private void resume(List<ScaleProtocol.Control> replies)throws IOException {
        if(!resumed&&current!=null&&(current.header().flags()&8)==0&&cursor>=current.header().frontier()&&pendingTerminals.isEmpty()&&waitingTerminals==null){
            replies.add(control(43,current.header().cut(),current.header().frontier(),cursor,ScaleProtocol.digest(ScaleProtocol.offer(contract)),nonce));resumed=true;
        }
    }
    /** Retorno contém só recibos de aplicação bem-sucedida; erro encerra sem confirmação inventada. */
    public List<ScaleProtocol.Control> accept(byte[] body)throws IOException {
        requireOwner();checkDeadline();check(!applying);applying=true;
        try{
            var replies=new ArrayList<ScaleProtocol.Control>();int opcode=body.length>1?body[1]&255:-1;
            if(opcode==35){
                var complete=assembly.accept(ScaleProtocol.decodePart(body,contract,destination));
                if(complete!=null){application.snapshot(complete.state());checkDeadline();current=complete;
                    for(var active:complete.state().active()){String key=active.participant()+":"+active.generation()+":"+active.execution();if(!ledger.containsKey(key)&&!pendingTerminals.containsKey(key))announced.add(key);}
                    check(announced.size()+pendingTerminals.size()<=contract.ledger());
                    if((complete.header().flags()&8)==0)replies.add(control(38,complete.header().cut(),complete.header().frontier()));
                    if(cursor<complete.header().frontier())debt();resume(replies);}
            }else if(opcode==36||opcode==39){
                check(current!=null);var page=ScalePageCodec.decode(body,contract,destination);
                if(page.terminal()){
                    if(page.terminals().stream().anyMatch(t->!ledger.containsKey(key(t))))debt();
                    check(waitingTerminals==null||page.terminals().containsAll(waitingTerminals.terminals()));waitingTerminals=page;
                    applyTerminals(replies);if(waitingTerminals!=null)replies.add(control(41,cursor));
                    if(cursor>=page.head()&&pendingTerminals.isEmpty()&&waitingTerminals==null)recovering=false;resume(replies);
                }else{
                    if(page.head()>cursor)debt();
                    if(page.after()>cursor){replies.add(control(41,cursor));return List.copyOf(replies);}
                    for(var event:page.events()){
                        if(event.sequence()<=cursor){check(event.equals(applied.get(event.sequence())));continue;}
                        check(cursor<Long.MAX_VALUE&&event.sequence()==cursor+1);
                        if(event.kind()!=3)application.event(event);checkDeadline();
                        if(event.kind()==2){var terminal=(ScalePageCodec.Lifecycle)event.payload();if(terminal.phase()==0)announced.add(key(terminal));else{
                            var fact=ledger.get(key(terminal));check(fact==null||fact.equals(terminal));if(fact==null)pendingTerminals.put(key(terminal),terminal);
                            announced.remove(key(terminal));}check(announced.size()+pendingTerminals.size()<=contract.ledger());}
                        cursor=ScalePageCodec.through(event);applied.put(event.sequence(),event);
                        while(applied.size()>contract.retention())applied.remove(applied.keySet().iterator().next());
                    }
                    if(!page.events().isEmpty())replies.add(control(37,page.through()));applyTerminals(replies);
                    if(cursor>=page.head()&&pendingTerminals.isEmpty()&&waitingTerminals==null)recovering=false;resume(replies);
                }
            }else{
                var c=ScaleProtocol.decodeControl(body,contract,destination);var fields=c.fields();
                if(opcode==42){check(nonce.equals(fields.get(6)));int status=((Number)fields.get(0)).intValue();if(status==3||status==4){close();return List.of();}
                    if(status==1||((Number)fields.get(8)).longValue()>0||((Number)fields.get(9)).intValue()>0)debt();}
                else if(opcode==49){check(nonce.equals(fields.get(0)));close();return List.of();}
                else if(opcode==51)replies.add(new ScaleProtocol.Control(52,null,null,fields));
                else check(opcode==52||opcode==55||opcode==56);
            }
            return List.copyOf(replies);
        }catch(IOException|RuntimeException bad){close();if(bad instanceof IOException io)throw io;throw new IOException("Falha ao aplicar SCALE",bad);}
        finally{applying=false;}
    }
    public long cursor(){requireOwner();return cursor;}
    public boolean closed(){requireOwner();return closed;}
    public ScaleCutCodec.State state(){requireOwner();return current==null?null:current.state();}
    public String region(){requireOwner();return current==null?null:current.header().region();}
    /** Saída descarta contexto completo; nova entrada requer outra instância/nonce/baseline explícita. */
    @Override public void close(){requireOwner();closed=true;assembly.close();current=null;applied.clear();ledger.clear();pendingTerminals.clear();announced.clear();waitingTerminals=null;}
}
