package com.projetok.multiplayer;

import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import com.projetok.domain.network.SessionCapacity;
import com.projetok.rpg.*;
import com.projetok.studio.*;

/** Transporte de laboratório explicitamente opt-in, somente loopback/C2; nunca substitui o servidor legado. */
public final class ScaleTcpServer implements AutoCloseable {
    private static final long TICK_NS=33_333_333L;
    private enum Phase { HELLO, ACCEPT, CONTENT, ACTIVE, BOOTSTRAP, RUNNING, DRAIN, CONTEXT_ACCEPT, CLOSING }
    @FunctionalInterface private interface Wire {List<byte[]> encode()throws IOException;}
    private record Cut(ScaleProtocol.Contract contract,ScaleProtocol.Part header,ScaleCutCodec.State state) { }
    private final int requestedPort, snapshotHz;
    private final LiveRevision content;
    private final byte[] contentBytes;
    private final Runnable beforePeerPublish;
    private java.util.function.BiConsumer<RpgSessionWorld,Integer> beforeRespawn;

    /** Barreira de teste no owner, imediatamente antes da decis?o autoritativa de respawn. */
    void beforeRespawn(java.util.function.BiConsumer<RpgSessionWorld,Integer> hook){
        if(started)throw new IllegalStateException("SCALE j? iniciado");
        beforeRespawn=Objects.requireNonNull(hook);
    }
    private final ScaleMetrics metrics=new ScaleMetrics();
    final ScaleObservation observation=new ScaleObservation();
    private final ScheduledExecutorService owner=Executors.newSingleThreadScheduledExecutor(r->daemon(r,"scale-owner"));
    private final ScheduledExecutorService watchdog=Executors.newSingleThreadScheduledExecutor(r->daemon(r,"scale-io-watchdog"));
    private final ConcurrentMap<Long,Peer> peers=new ConcurrentHashMap<>();
    private final ArrayBlockingQueue<Runnable> admissions=new ArrayBlockingQueue<>(2);
    private final Semaphore transportSlots=new Semaphore(4);
    private long connectionIds; // Somente o acceptor.
    private int participantIds; // Somente o owner.
    private final AtomicLong contexts=new AtomicLong();
    private final AtomicBoolean running=new AtomicBoolean();
    private volatile ScaleSessionLaboratory laboratory;
    private volatile Thread ownerThread;
    private volatile Thread watchdogThread;
    private volatile Throwable failure;
    private volatile int players;
    private volatile ScaleReservations.Usage usage=new ScaleReservations.Usage(0,0,0);
    private ServerSocket listener;
    private Thread acceptor;
    private boolean started;
    private long cycles,expectedTick;
    private int lagStreak;
    private long captureTotal;
    private int captureSeats;
    private ScaleTcpServer(int port,LiveRevision content,byte[] bytes,Runnable beforePeerPublish,int snapshotHz){if(port<0||port>65535)throw new IllegalArgumentException();if(!List.of(10,15,30).contains(snapshotHz))throw new IllegalArgumentException("Cadência SCALE inv?lida");this.snapshotHz=snapshotHz;requestedPort=port;this.content=content;contentBytes=bytes;this.beforePeerPublish=Objects.requireNonNull(beforePeerPublish);}
    /** A chamada explícita é o opt-in; não aceita bind público, capacidade ampliada ou revisão mutável. */
    public static ScaleTcpServer experimentalLoopback(int port,LiveRevision content)throws Exception {
        return experimentalLoopback(port,content,()->{});
    }
    /** Barreira local de teste no acceptor, fora do owner e antes da publicação; não altera o caminho comum. */
    static ScaleTcpServer experimentalLoopback(int port,LiveRevision content,Runnable beforePublish)throws Exception {Objects.requireNonNull(content);return new ScaleTcpServer(port,content,WorldContent.encode(content),beforePublish,10);}
    /** Varia somente a cadência validada pela oferta experimental. */
    static ScaleTcpServer workload(int port,LiveRevision content,int snapshotHz)throws Exception {
        return new ScaleTcpServer(port,content,WorldContent.encode(content),()->{},snapshotHz);
    }
    private static Thread daemon(Runnable work,String name){var thread=new Thread(work,name);thread.setDaemon(true);return thread;}
    /** Cria o mundo no owner real antes de aceitar sockets; inicialização não faz I/O nessa thread. */
    public synchronized void start()throws IOException {
        if(started)throw new IllegalStateException("SCALE já iniciado");started=true;
        try{
            owner.submit(()->{ownerThread=Thread.currentThread();laboratory=new ScaleSessionLaboratory(new SessionCapacity(2),List.of("reaper","human"),System::nanoTime);laboratory.world().scaleContent(content);}).get(2,TimeUnit.SECONDS);
            listener=new ServerSocket();listener.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(),requestedPort));running.set(true);
            expectedTick=System.nanoTime();owner.scheduleAtFixedRate(this::tick,0,TICK_NS,TimeUnit.NANOSECONDS);
            watchdog.scheduleAtFixedRate(this::watch,0,10,TimeUnit.MILLISECONDS);acceptor=daemon(this::acceptLoop,"scale-accept");acceptor.start();
        }catch(InterruptedException interrupted){Thread.currentThread().interrupt();close();throw new IOException("Inicialização SCALE interrompida",interrupted);}
        catch(ExecutionException|TimeoutException|IOException bad){close();throw new IOException("Inicialização SCALE falhou",bad);}
    }
    /** Reserva socket/negociação e um par físico de threads antes de publicar um peer. */
    private void acceptLoop(){
        while(running.get())try{
            Socket socket=listener.accept();socket.setTcpNoDelay(true);socket.setSendBufferSize(4096);
            var lease=laboratory.begin();if(lease==null){socket.close();continue;}if(!transportSlots.tryAcquire()){lease.close();socket.close();continue;}
            long id=++connectionIds;
            boolean published=false;
            try{beforePeerPublish.run();synchronized(this){if(!running.get())continue;var peer=new Peer(id,socket,lease);peers.put(id,peer);published=true;peer.writer=daemon(peer::writeLoop,"scale-writer-"+id);peer.reader=daemon(peer::readLoop,"scale-reader-"+id);peer.writer.start();peer.reader.start();}}
            finally{if(!published){transportSlots.release();lease.close();socket.close();}}
        }catch(IOException|RuntimeException bad){if(running.get()){failure=bad;running.set(false);}}
    }
    /** Único owner a30Hz: consome controles, despacha pedidos e captura DTOs, sem operar sockets. */
    private void tick(){
        if(!running.get())return;long start=System.nanoTime(),allocated=ScaleMetrics.allocated();long lag=Math.max(0,start-expectedTick);metrics.time("schedulerLag",lag);expectedTick+=TICK_NS;
        if(lag<=TICK_NS)lagStreak=0;
        else if(lagStreak<3&&++lagStreak==3)metrics.lagStreaksOverTick++;
        captureTotal=0;captureSeats=0;
        try{
            for(var peer:peers.values())if(peer.closing.get())teardown(peer);
            for(int i=0;i<2;i++){var action=admissions.poll();if(action==null)break;action.run();}
            for(var peer:peers.values())if(!peer.closing.get())for(int i=0;i<4;i++){
                var control=peer.inbox.peek();if(control==null)break;
                if(control.opcode()==38&&peer.flight!=null&&!peer.flightWritten)break;
                if(control.opcode()==50){long kind=num(control.fields(),0);
                    if(kind==3&&peer.phase==Phase.CONTENT&&!peer.contentEndWritten||kind==5&&peer.phase==Phase.ACTIVE&&!peer.contentActivateWritten)break;}
                peer.inbox.poll();try{consume(peer,control);}catch(IOException|IllegalArgumentException invalid){peer.end();break;}
            }
            laboratory.step();cycles++;metrics.produced=laboratory.events().sequence();
            long backlog=0,ledger=0;
            for(var peer:peers.values())if(!peer.closing.get()&&peer.consumer!=null){
                var delivery=laboratory.events().delivery(peer.consumer);
                if(delivery==null||laboratory.events().irrecoverable().contains(peer.consumer)){loss(peer);continue;}
                if(ScaleObservation.ENABLED){
                    observation.add("delivery",peer.contract,peer.destination,cycles,System.nanoTime(),laboratory.events().diagnosticRecoveryStart(peer.consumer),
                            delivery.head()-delivery.acknowledged(),"");
                    observation.add("receiptProgress",peer.contract,peer.destination,cycles,System.nanoTime(),0,delivery.acknowledged(),"");
                }
                if(peer.phase==Phase.DRAIN){
                    if(System.nanoTime()-peer.drainStarted>=5_000_000_000L){peer.end();continue;}
                    if(laboratory.events().seal(peer.consumer)&&rotate(peer))continue;
                }
                if((peer.phase==Phase.RUNNING||peer.phase==Phase.BOOTSTRAP||peer.phase==Phase.DRAIN)&&peer.contentActive){
                    if(peer.phase!=Phase.DRAIN&&cycles%(30/snapshotHz)==0)capture(peer);
                    if(peer.snapshotAcknowledged)try{pages(peer,false);}catch(IOException invalid){peer.end();continue;}
                }
                peer.backlog=Math.max(0,delivery.head()-delivery.acknowledged());
                peer.terminalDebt=delivery.terminals();
                backlog+=peer.backlog;ledger+=peer.terminalDebt;
                if(peer.phase==Phase.RUNNING&&cycles%30==0&&peer.pingNonce==0){peer.pingNonce=cycles;peer.control(new ScaleProtocol.Control(51,null,null,List.of(cycles)));}
            }
            if(captureSeats==3)metrics.time("captureSum",captureTotal);
            metrics.backlog=backlog;metrics.ledger=ledger;metrics.peakBacklog.accumulateAndGet(backlog,Math::max);metrics.peakLedger.accumulateAndGet(ledger,Math::max);metrics.retained=laboratory.events().retainedEvents();metrics.connections=peers.size();usage=laboratory.usage();players=usage.sessions();metrics.peakPlayers.accumulateAndGet(players,Math::max);metrics.observations=laboratory.events().consumerCount();metrics.negotiations=usage.negotiations();
            metrics.sharedLedger=laboratory.events().occupiedTerminalSlots();metrics.peakSharedLedger.accumulateAndGet(metrics.sharedLedger,Math::max);
        }catch(RuntimeException bad){failure=bad;running.set(false);}
        finally{metrics.ownerAllocated.add(ScaleMetrics.allocationDelta(allocated));long elapsed=System.nanoTime()-start;metrics.time("owner",elapsed);
            if(elapsed>TICK_NS||lag>TICK_NS)metrics.slowTick(cycles,elapsed,lag);
        }
    }
    /** Remove ator, mailbox e buffers uma única vez; não converte nenhuma dívida em recibo. */
    private void teardown(Peer p){if(p.removed)return;p.removed=true;if(p.token!=null)laboratory.leave(p.token);
        if(p.consumer!=null){
            for(var lost:laboratory.events().losses())if(lost.consumer().equals(p.consumer)){
                metrics.unfulfilledTerminals.add(lost.terminals().size());
                metrics.unfulfilledAnnouncements.add(lost.announced().size());
                if(!lost.terminals().isEmpty()||!lost.announced().isEmpty())
                    metrics.delivery("terminal-unfulfilled",p.contract.identity(),p.id,
                            Map.of("reason",lost.reason().name(),"terminals",lost.terminals().stream().map(ScaleTcpServer::executionKey).toList(),
                                    "announced",lost.announced().stream().map(ScaleTcpServer::executionKey).toList()));
                break;
            }
        }
        p.lease.close();p.clear();
        p.ownerRemoved=true;p.reap();}
    private ScaleProtocol.Contract contract(long generation){var identity=laboratory.events().identity();long context=contexts.updateAndGet(value->Math.incrementExact(value));return new ScaleProtocol.Contract(new ScaleProtocol.Identity(identity.authority(),context,generation),HexFormat.of().parseHex(content.hash()),2,snapshotHz);}
    /** Admite no mundo somente após ACCEPT exato e dentro do prazo absoluto da tentativa. */
    private void admit(Peer p,SessionCharacterSelection selection){
        if(p.closing.get()||System.nanoTime()-p.negotiationStarted>=2_000_000_000L){p.end();return;}
        if(laboratory.events().promotionBlocked()){p.control(new ScaleProtocol.Control(34,null,null,List.of(3,digest(p.contract))));p.end();return;}
        if(participantIds==1_000_000){p.control(new ScaleProtocol.Control(34,null,null,List.of(2,digest(p.contract))));p.end();return;}
        // A ordem de ACCEPT no owner define a identidade autoritativa.
        p.id=++participantIds;
        p.token=laboratory.admit(p.lease,p.id,selection);if(p.token==null){p.control(new ScaleProtocol.Control(34,null,null,List.of(2,digest(p.contract))));p.end();return;}
        var participant=laboratory.observe().participants().stream().filter(v->v.id()==p.id).findFirst().orElseThrow();p.destination=new ScaleProtocol.Destination(p.id,participant.generation());
        p.seat=participant.seat();
        welcome(p,false);
    }
    /** Vincula observação regional nova com nonce/baseline explícitos e inicia bootstrap finito. */
    private void welcome(Peer p,boolean existingContent){
        p.consumer=laboratory.events().subscribeRegion(p.id,p.destination.generation(),laboratory.events().sequence(),laboratory.world().region(p.id));
        p.bootstrapStarted=System.nanoTime();p.snapshotAcknowledged=false;p.contentActive=existingContent;
        p.control(p.controlMessage(48,digest(p.contract),laboratory.events().sequence(),p.consumer.nonce()));
        if(existingContent){p.phase=Phase.BOOTSTRAP;capture(p);}else{p.phase=Phase.CONTENT;p.contentStage=0;p.signal();}
    }
    /** Aceita apenas fronteiras efetivamente oferecidas e mantém os três recibos independentes. */
    private void consume(Peer p,ScaleProtocol.Control c)throws IOException {
        if(c.identity()!=null&&!c.identity().equals(p.contract.identity())){metrics.stale.increment();return;}
        var f=c.fields();int op=c.opcode();
        if(op==52){if(p.pingNonce!=0&&num(f,0)==p.pingNonce){if(p.pingSent!=0){
            long rtt=System.nanoTime()-p.pingSent;
            metrics.time("rtt",rtt);
            if(p.lastRtt>=0)metrics.time("rttVariation",Math.abs(rtt-p.lastRtt));
            p.lastRtt=rtt;
        }p.pingNonce=0;}return;}
        if(op==51){p.control(new ScaleProtocol.Control(52,null,null,f));return;}
        if(op==33&&p.phase==Phase.CONTEXT_ACCEPT){if(!p.lease.acceptContext())throw new IOException("Negociação vencida");welcome(p,true);return;}
        if(op==50){
            if(num(f,1)!=1)throw new IOException("Transação SCALE inválida");int kind=(int)num(f,0);
            if(p.phase==Phase.CONTENT&&kind==3&&num(f,3)==contentBytes.length){p.phase=Phase.ACTIVE;p.control(p.controlMessage(50,4,1L,p.contract.hash(),0,new byte[0]));return;}
            if(p.phase==Phase.ACTIVE&&kind==5){p.phase=Phase.BOOTSTRAP;p.contentActive=true;capture(p);return;}
            throw new IOException("Fase de conteúdo SCALE inválida");
        }
        if(p.consumer==null)throw new IOException("Consumidor ausente");
        if(op==37){
            var receipt=laboratory.events().receipt(p.consumer,num(f,0));if(receipt==ScaleEventStream.Receipt.INVALID)throw new IOException("Recibo não oferecido");
            if(receipt==ScaleEventStream.Receipt.ACCEPTED){metrics.eventReceipts.increment();metrics.delivery("event-receipt",p.contract.identity(),p.id,num(f,0));if(p.eventStarted!=0)metrics.time("eventReceiptLatency",System.nanoTime()-p.eventStarted);p.eventStarted=0;if(p.lastEvents!=null){for(var e:p.lastEvents.events())if(e.kind()==3)metrics.excludedSequences.add(ScalePageCodec.through(e)-e.sequence()+1);else metrics.eventsApplied.increment();}p.lastEvents=null;}return;
        }
        if(op==40){var key=new RpgSkillEngine.ExecutionIdentity(p.contract.identity().authority(),(int)num(f,0),num(f,1),num(f,2));var result=laboratory.events().terminalReceipt(p.consumer,key,(int)num(f,3));if(result==ScaleEventStream.Receipt.INVALID)throw new IOException("Terminal não oferecido");if(result==ScaleEventStream.Receipt.ACCEPTED){metrics.terminalReceipts.increment();metrics.delivery("terminal-receipt",p.contract.identity(),p.id,executionKey(key));}return;}
        if(op==38){if(num(f,0)==p.ackCut&&num(f,1)==p.ackFrontier)return;var cut=p.flight;if(cut==null||num(f,0)!=cut.header.cut()||num(f,1)!=cut.header.frontier())throw new IOException("Corte não oferecido");p.ackCut=cut.header.cut();p.ackFrontier=cut.header.frontier();p.flight=null;p.snapshotAcknowledged=true;p.signal();return;}
        if(op==43){var status=laboratory.events().delivery(p.consumer);if(p.phase!=Phase.BOOTSTRAP||!p.snapshotAcknowledged||num(f,0)!=p.ackCut||num(f,1)!=p.ackFrontier||num(f,2)!=status.acknowledged()||status.acknowledged()<p.ackFrontier||status.terminals()!=0||!p.consumer.nonce().equals(f.get(4)))throw new IOException("RESUME inválido");p.phase=Phase.RUNNING;return;}
        if(op==41){var status=laboratory.events().delivery(p.consumer);if(num(f,0)!=status.acknowledged())throw new IOException("RECOVER não corresponde ao ACK");pages(p,true);return;}
        throw new IOException("Controle não permitido nesta fase");
    }
    private static long num(List<Object> fields,int i){return ((Number)fields.get(i)).longValue();}
    private static byte[] digest(ScaleProtocol.Contract contract){try{return ScaleProtocol.digest(ScaleProtocol.offer(contract));}catch(IOException invalid){throw new IllegalStateException("Contrato interno SCALE inválido",invalid);}}
    /** Reader oferta pedidos validados; a closure reconfere o contexto no instante do despacho. */
    private void command(Peer p,ScaleProtocol.Control c){
        // A ponte para o domínio legado valida seus limites antes da mailbox, isolando o pedido inválido.
        if(c.opcode()==46){var f=c.fields();try{new SkillProtocol.Request(num(f,0),(int)num(f,1),(int)num(f,2),num(f,3),(Float)f.get(4),(Float)f.get(5));}catch(IllegalArgumentException invalid){p.end();return;}}
        metrics.offered.increment();p.offered++;
        var context=c.identity();var result=laboratory.offerAction(p.token,()->{
            metrics.visited.increment();p.visited++;
            if(p.closing.get()||p.phase!=Phase.RUNNING||!context.equals(p.contract.identity()))return;
            var f=c.fields();var world=laboratory.world();
            boolean accepted=switch(c.opcode()){
                case 44->world.accept(p.id,new Protocol.Intent(num(f,0),Protocol.Action.values()[(int)num(f,1)],(Float)f.get(2),(Float)f.get(3)));
                case 45->{var op=GameplayProtocol.Operation.values()[(int)num(f,1)];boolean applied=world.gameplay(p.id,new GameplayProtocol.Request(num(f,0),op,(String)f.get(2)));if(applied){
                    if(op==GameplayProtocol.Operation.QUERY_ATTRIBUTES){var a=world.attributesSnapshotFor(p.id);p.control(p.controlMessage(55,p.contract.hash(),a.strength(),a.intelligence(),a.agility(),a.level(),a.points()));}
                    if(op==GameplayProtocol.Operation.QUERY_ENERGY){var a=world.scaleEnergy(p.id,num(f,0));p.control(p.controlMessage(56,p.contract.hash(),a.tick(),a.sequence(),a.trained(),a.current(),a.maximum(),a.regeneration()));}
                }yield applied;}
                case 46->world.skill(p.id,new SkillProtocol.Request(num(f,0),(int)num(f,1),(int)num(f,2),num(f,3),(Float)f.get(4),(Float)f.get(5)));
                case 53->{var request=new Protocol.WorldRequest(num(f,0),Protocol.WorldAction.values()[(int)num(f,1)],(String)f.get(2));if(request.action()==Protocol.WorldAction.TRAVEL||request.action()==Protocol.WorldAction.RESPAWN){p.travel=request;p.phase=Phase.DRAIN;p.drainStarted=System.nanoTime();p.pending=null;yield false;}yield world.request(p.id,request);}
                case 54->world.appearance(p.id,new Protocol.AppearanceRequest(num(f,0),(String)f.get(1),(String)f.get(2)));
                default->throw new IllegalStateException("Pedido SCALE inesperado");
            };
            if(accepted){metrics.accepted.increment();p.accepted++;}
        });if(result==ScaleCommandMailbox.Offer.ACCEPTED){metrics.enqueued.increment();p.enqueued++;}else p.end();
    }
    /** Copia G/K/P e metadados no mesmo owner; serialização fica integralmente com o writer. */
    private void capture(Peer p){
        long start=System.nanoTime();var state=laboratory.world().scaleState(p.id);long cut=++p.cut;
        if(cut<1)throw new IllegalStateException("Corte esgotado");
        var h=new ScaleProtocol.Part(p.contract.identity(),cut,state.skills().tick(),laboratory.events().sequence(),p.contract.hash(),laboratory.world().region(p.id),1,0,0,0,1,1,p.destination,new byte[]{0});
        p.pending=new Cut(p.contract,h,state);
        long elapsed=System.nanoTime()-start;
        if(ScaleObservation.ENABLED)observation.add("capture",p.contract,p.destination,cycles,start,elapsed,0,"");
        metrics.time("capture",elapsed);metrics.time(p.seat==0?"captureSeat0":"captureSeat1",elapsed);
        captureTotal+=elapsed;captureSeats|=1<<p.seat;p.signal();
    }
    /** Busca referências compartilhadas e retira payloads alheios antes de oferecer páginas ao writer. */
    private static List<Number> executionKey(RpgSkillEngine.ExecutionIdentity key){
        return List.of(key.participant(),key.generation(),key.execution());
    }

    private void pages(Peer p,boolean recover)throws IOException {
        var stream=laboratory.events();long start=System.nanoTime();var page=stream.page(p.consumer);metrics.time("pageSearch",System.nanoTime()-start);
        if(page.status()!=ScaleEventStream.Status.READY){loss(p);return;}
        if(!page.events().isEmpty()&&(recover||p.lastEvents==null||p.lastEvents.through()!=page.through())){
            start=System.nanoTime();var mapped=ScaleDeliveryMapper.map(stream,p.consumer,page,p.contract,p.destination);metrics.time("pageBuild",System.nanoTime()-start);if(p.eventStarted==0||p.eventThrough!=mapped.through()){p.eventStarted=System.nanoTime();p.eventThrough=mapped.through();}boolean repeated=p.lastEvents!=null&&p.lastEvents.through()==mapped.through();
            var destinations=repeated?metrics.eventReoffers:metrics.eventDestinations;
            for(var event:mapped.events())if(event.kind()!=3)destinations.increment();
            metrics.delivery(repeated?"event-reoffer":"event-offer",p.contract.identity(),p.id,mapped.through());
            p.lastEvents=mapped;p.eventOutput=mapped;p.signal();
        }
        var terminals=stream.terminalPage(p.consumer);if(recover||!terminals.equals(p.lastTerminals)){
            for(var terminal:terminals){
                boolean repeated=p.lastTerminals.contains(terminal);
                (repeated?metrics.terminalReoffers:metrics.terminalDestinations).increment();
                metrics.delivery(repeated?"terminal-reoffer":"terminal-offer",p.contract.identity(),p.id,executionKey(terminal.identity()));
            }
            p.lastTerminals=terminals;if(!terminals.isEmpty()){p.terminalOutput=new ScalePageCodec.Page(p.contract.identity(),p.destination,0,0,stream.delivery(p.consumer).head(),List.of(),terminals.stream().map(ScalePageCodec::from).toList(),true);p.signal();}
        }
    }
    /** Troca apenas a observação quitada; mundo, ator, histórico e demais participantes continuam. */
    private boolean rotate(Peer p){
        if(laboratory.events().promotionBlocked()){p.end();return false;}
        synchronized(p){
            if(p.busy||p.flight!=null)return false;if(!p.lease.beginContext())return false;
            laboratory.events().disconnect(p.consumer);
            // Durante o novo ACCEPT, a sessão continua sem um cursor de observação.
            p.consumer=null;laboratory.discard(p.token);
            if(beforeRespawn!=null&&p.travel.action()==Protocol.WorldAction.RESPAWN)beforeRespawn.accept(laboratory.world(),p.id);
            if(laboratory.world().request(p.id,p.travel)){metrics.accepted.increment();p.accepted++;}
            p.clear();p.controls.clear();p.pingNonce=0;p.contract=contract(p.contract.identity().generation()+1);p.negotiationStarted=System.nanoTime();p.phase=Phase.CONTEXT_ACCEPT;p.controlOffer();return true;
        }
    }
    /** Tenta controles finitos de perda e encerra individualmente sem esperar entrega ou ACK. */
    private void loss(Peer p){
        var losses=laboratory.events().losses();var lost=losses.stream().filter(l->l.consumer().equals(p.consumer)).findFirst().orElse(null);
        metrics.losses.increment();
        if(lost!=null)metrics.lossReason(lost.reason().name());
        if(ScaleObservation.ENABLED)observation.add("loss",p.contract,p.destination,cycles,System.nanoTime(),0,0,lost==null?"UNKNOWN":lost.reason().name());
        int mask=0;for(var cause:laboratory.events().failures().keySet())mask|=1<<cause.ordinal();
        if(lost!=null){p.control(p.controlMessage(42,4,laboratory.events().firstAvailable(),lost.head(),lost.lostFrom(),lost.lostThrough(),mask,lost.consumer().nonce(),lost.acknowledged(),lost.head()-lost.acknowledged(),lost.terminals().size(),lost.announced().size(),0,lost.reason().ordinal()+1));
            p.control(p.controlMessage(49,lost.consumer().nonce(),8,lost.acknowledged(),lost.head(),lost.lostFrom(),lost.lostThrough(),lost.terminals().size(),lost.announced().size(),1));}
        p.end();teardown(p);
    }
    /** Nenhum socket é fechado pelo owner; o watchdog e as threads de transporte fazem o teardown de I/O. */
    private void watch(){
        watchdogThread=Thread.currentThread();
        if(!running.get()&&failure!=null){close();return;}
        long now=System.nanoTime();if(!running.get()&&listener!=null)try{listener.close();}catch(IOException ignored){ }
        for(var p:peers.values()){
            if(!running.get())p.end();
            if(!p.closing.get()){
                if(p.writeStarted!=0&&now-p.writeStarted>=5_000_000_000L){metrics.writeTimeouts.increment();p.end();}
                else if((p.phase==Phase.HELLO||p.phase==Phase.ACCEPT||p.phase==Phase.CONTEXT_ACCEPT)&&now-p.negotiationStarted>=2_000_000_000L){metrics.negotiationTimeouts.increment();p.end();}
                else if((p.phase==Phase.CONTENT||p.phase==Phase.ACTIVE||p.phase==Phase.BOOTSTRAP)&&now-p.bootstrapStarted>=10_000_000_000L){metrics.bootstrapTimeouts.increment();p.end();}
            }
            if(p.closing.get()&&(p.controls.isEmpty()&&!p.busy||now-p.closeStarted>=100_000_000L))p.closeSocket();
        }
    }
    private final class Peer {
        final long connectionId;
        volatile int id;
        volatile int seat=-1;
        final Socket socket;final ScaleReservations.Lease lease;
        final AtomicBoolean closing=new AtomicBoolean(),socketClosed=new AtomicBoolean();final Semaphore ready=new Semaphore(0);
        final AtomicInteger workers=new AtomicInteger(2);
        final ArrayBlockingQueue<Wire> controls=new ArrayBlockingQueue<>(4);
        final ArrayBlockingQueue<ScaleProtocol.Control> inbox=new ArrayBlockingQueue<>(4);
        volatile Phase phase=Phase.HELLO;volatile ScaleProtocol.Contract contract;
        volatile ScaleProtocol.Destination destination;
        volatile ScaleCommandMailbox.Token token;
        ScaleEventStream.Consumer consumer;
        volatile Cut pending,flight;volatile boolean flightWritten;
        volatile ScalePageCodec.Page eventOutput,terminalOutput;
        ScalePageCodec.Page lastEvents;List<RpgSkillEngine.ExecutionTransition> lastTerminals=List.of();
        volatile long negotiationStarted=System.nanoTime(),bootstrapStarted,writeStarted,closeStarted,pingNonce,pingSent;
        volatile boolean contentActive,contentEndWritten,contentActivateWritten;volatile int contentStage=-1;
        boolean snapshotAcknowledged,removed;volatile boolean busy,ownerRemoved;long cut,ackCut,ackFrontier,drainStarted,eventStarted,eventThrough;
        Protocol.WorldRequest travel;Thread reader,writer;
        Peer(long connectionId,Socket socket,ScaleReservations.Lease lease){this.connectionId=connectionId;this.socket=socket;this.lease=lease;}
        synchronized void signal(){if(ready.availablePermits()==0)ready.release();}
        ScaleProtocol.Control controlMessage(int opcode,Object...fields){return new ScaleProtocol.Control(opcode,contract.identity(),destination,Arrays.asList(fields));}
        void control(ScaleProtocol.Control c){var current=contract;enqueue(()->List.of(ScaleProtocol.encode(c,current)));}
        void controlOffer(){var current=contract;enqueue(()->List.of(ScaleProtocol.offer(current)));}
        void enqueue(Wire wire){if(!controls.offer(wire))end();signal();}
        void end(){if(closing.compareAndSet(false,true)){closeStarted=System.nanoTime();phase=Phase.CLOSING;}signal();}
        void clear(){pending=null;flight=null;eventOutput=null;terminalOutput=null;lastEvents=null;lastTerminals=List.of();inbox.clear();contentStage=-1;eventStarted=0;contentEndWritten=false;contentActivateWritten=false;}
        void closeSocket(){if(!socketClosed.compareAndSet(false,true))return;try{socket.close();}catch(IOException ignored){ }lease.close();if(reader!=null)reader.interrupt();if(writer!=null)writer.interrupt();}
        void workerFinished(){if(workers.decrementAndGet()==0)reap();}
        /** Libera o registro s? depois do teardown do owner e dos dois workers. */
        void reap(){if(ownerRemoved&&workers.get()==0&&peers.remove(connectionId,this))transportSlots.release();}
        private boolean stale(byte[] body,ScaleProtocol.Contract expected){
            if(body.length<50||body[0]!=1||body[4]!=0||body[5]!=ScaleProtocol.REVISION||body[1]==47||body[1]==51||body[1]==52)return false;
            var b=ByteBuffer.wrap(body);return b.getLong(6)==expected.identity().authority().getMostSignificantBits()&&b.getLong(14)==expected.identity().authority().getLeastSignificantBits()&&b.getLong(30)<expected.identity().generation();
        }
        // Cada contador tem um único escritor. A supervisão lê amostras aproximadas.
        volatile long backlog,terminalDebt,offered,enqueued,visited,accepted;
        long lastRtt=-1;

        /** Negocia/lê fora do owner, com frame parcial fatal apenas para esta conexão. */
        void readLoop(){
            try{
                var input=new FilterInputStream(new BufferedInputStream(socket.getInputStream(),4096)){
                    private void deadline()throws IOException {long remaining=(phase==Phase.HELLO||phase==Phase.ACCEPT||phase==Phase.CONTEXT_ACCEPT?2_000_000_000L-(System.nanoTime()-negotiationStarted):1_000_000_000L);if(remaining<=0)throw new SocketTimeoutException();socket.setSoTimeout((int)Math.max(1,(remaining+999999)/1000000));}
                    @Override public int read()throws IOException{deadline();return in.read();}
                    @Override public int read(byte[] bytes,int offset,int length)throws IOException{deadline();return in.read(bytes,offset,length);}
                };
                // O primeiro I só é criado no owner, sem capturar o mundo na thread de leitura.
                var initialized=new CompletableFuture<ScaleProtocol.Contract>();if(!admissions.offer(()->initialized.complete(contract(1))))return;
                contract=initialized.get(2,TimeUnit.SECONDS);
                byte[] initial=readFrame(input);
                if(initial[0]==1&&initial[2]==0&&initial[3]==1&&initial[4]==0&&initial[5]==1){control(new ScaleProtocol.Control(34,null,null,List.of(1,new byte[32])));return;}
                var hello=ScaleProtocol.decodeControl(initial,contract,null);if(hello.opcode()!=47)return;
                var f=hello.fields();var selection=new SessionCharacterSelection((String)f.get(1),(String)f.get(2),(String)f.get(3),(String)f.get(4));
                phase=Phase.ACCEPT;controlOffer();var accepted=ScaleProtocol.decodeControl(readFrame(input),contract,null);if(accepted.opcode()!=33)return;
                if(!admissions.offer(()->admit(this,selection)))return;
                while(running.get()&&!closing.get()){
                    int first;try{first=input.read();}catch(SocketTimeoutException idle){continue;}
                    if(first<0)break;
                    byte[] body=readFrame(new SequenceInputStream(new ByteArrayInputStream(new byte[]{(byte)first}),input));
                    var expectedContract=contract;var expectedDestination=destination;
                    if(stale(body,expectedContract)){metrics.stale.increment();continue;}
                    var c=ScaleProtocol.decodeControl(body,expectedContract,expectedDestination);
                    if(c.opcode()>=44&&c.opcode()<=46||c.opcode()==53||c.opcode()==54){if((phase==Phase.RUNNING||phase==Phase.BOOTSTRAP)&&token!=null)command(this,c);else if(phase!=Phase.DRAIN)break;}
                    else if(!inbox.offer(c,100,TimeUnit.MILLISECONDS))break;
                }
            }catch(IOException|InterruptedException|ExecutionException|TimeoutException bad){if(bad instanceof InterruptedException)Thread.currentThread().interrupt();}
            finally{end();workerFinished();}
        }
        private byte[] readFrame(InputStream input)throws IOException {
            byte[] body=ScaleProtocol.readFrame(input);
            metrics.bytesRead.add(body.length+4);
            return body;
        }

        /** Reivindica um lote sob monitor curto; nenhum codec ou write executa segurando esse monitor. */
        private synchronized Wire claim(){
            Wire wire=controls.poll();if(wire!=null){busy=true;return wire;}if(closing.get())return null;
            if(contentStage>=0&&contentStage<=contentBytes.length+1){
                int stage=contentStage;ScaleProtocol.Control frame;
                if(stage==0){frame=controlMessage(50,0,1L,contract.hash(),contentBytes.length,new byte[0]);contentStage=1;}
                else if(stage<=contentBytes.length){int offset=stage-1,end=Math.min(contentBytes.length,offset+2800);frame=controlMessage(50,1,1L,contract.hash(),offset,Arrays.copyOfRange(contentBytes,offset,end));contentStage=end+1;}
                else{frame=controlMessage(50,2,1L,contract.hash(),contentBytes.length,new byte[0]);contentStage=-1;}
                var current=contract;busy=true;return ()->List.of(ScaleProtocol.encode(frame,current));
            }
            if(flight==null&&pending!=null){Cut next=pending;pending=null;flight=next;flightWritten=false;busy=true;
                return ()->{var sections=ScaleCutCodec.encode(next.state,next.header,next.contract);var frames=new ArrayList<byte[]>();for(var part:ScaleCutCodec.split(sections,next.header,next.contract))frames.add(ScaleProtocol.encodePart(part,next.contract));return frames;};}
            var event=eventOutput;if(event!=null){eventOutput=null;var current=contract;busy=true;return ()->List.of(ScalePageCodec.encode(event,current));}
            var terminal=terminalOutput;if(terminal!=null){terminalOutput=null;var current=contract;busy=true;return ()->List.of(ScalePageCodec.encode(terminal,current));}
            return null;
        }
        /** Serializa e escreve fora do owner; watchdog independente fecha uma escrita bloqueada. */
        void writeLoop(){
            try{
                var raw=new FilterOutputStream(socket.getOutputStream()){
                    @Override public void write(byte[] b,int off,int length)throws IOException{out.write(b,off,length);metrics.bytes.add(length);}
                    @Override public void write(int b)throws IOException{out.write(b);metrics.bytes.increment();}
                };var output=new BufferedOutputStream(raw,4096);
                while(!socketClosed.get()){
                    ready.tryAcquire(100,TimeUnit.MILLISECONDS);ready.drainPermits();Wire work;
                    while((work=claim())!=null){
                        int slot=seat;
                        long allocation=ScaleMetrics.allocated(),start=System.nanoTime();List<byte[]> frames=work.encode();
                        long codecTime=System.nanoTime()-start;metrics.time("codec",codecTime);
                        if(ScaleObservation.ENABLED)observation.add("codec",contract,destination,0,start,codecTime,0,"");
                        if(slot>=0)metrics.time(slot==0?"codecSeat0":"codecSeat1",codecTime);
                        writeStarted=System.nanoTime();for(byte[] frame:frames){if((frame[1]&255)==51)pingSent=System.nanoTime();ScaleProtocol.writeFrame(output,frame);
                            if((frame[1]&255)==50){if((frame[50]&255)==2)contentEndWritten=true;else if((frame[50]&255)==4)contentActivateWritten=true;}}
                        output.flush();metrics.time("write",System.nanoTime()-writeStarted);writeStarted=0;metrics.writerAllocated.add(ScaleMetrics.allocationDelta(allocation));
                        synchronized(this){busy=false;if(flight!=null)flightWritten=true;}
                    }
                    if(closing.get()){closeSocket();return;}
                }
            }catch(IOException|InterruptedException bad){if(bad instanceof InterruptedException)Thread.currentThread().interrupt();}
            finally{end();closeSocket();workerFinished();}
        }
    }
    /** Recursos físicos amostrados pela supervisão, fora do owner. */
    Map<String,Object> transportUsage(){return Map.of("peerSockets",peers.size(),
            "reservedSockets",usage.sockets(),"transportPairs",4-transportSlots.availablePermits(),
            "players",players,"terminated",terminated(),"peers",peers.values().stream()
                    .map(p->Map.of("id",p.id,"backlog",p.backlog,"terminalDebt",p.terminalDebt,
                            "offered",p.offered,"enqueued",p.enqueued,"visited",p.visited,"accepted",p.accepted))
                    .toList());}
    /** Confirma teardown de transporte e publicação das contagens do owner antes da amostra. */
    boolean transportIdle(){
        return peers.isEmpty()&&usage.sockets()==0&&players==0&&transportSlots.availablePermits()==4
                &&metrics.observations==0&&metrics.backlog==0&&metrics.ledger==0&&metrics.sharedLedger==0
                &&metrics.connections==0&&metrics.negotiations==0;
    }
    public int port(){if(listener==null)throw new IllegalStateException("Não iniciado");return listener.getLocalPort();}
    public int players(){return players;}
    public boolean running(){return running.get();}
    public int connections(){return peers.size();}
    public Throwable failure(){return failure;}
    public ScaleMetrics metrics(){return metrics;}
    public boolean terminated(){return owner.isTerminated()&&watchdog.isTerminated()&&(acceptor==null||!acceptor.isAlive())&&peers.isEmpty()&&usage.sockets()==0&&transportSlots.availablePermits()==4;}
    /** Espera só no chamador externo; o owner não aguarda socket, writer ou ACK. */
    @Override public void close(){
        List<Peer> closingPeers;
        synchronized(this){
        started=true;
        running.set(false);if(listener!=null)try{listener.close();}catch(IOException ignored){ }
        closingPeers=List.copyOf(peers.values());for(var peer:closingPeers){peer.end();peer.closeSocket();}
        if(!owner.isShutdown())owner.execute(()->{for(var peer:peers.values())teardown(peer);if(laboratory!=null)laboratory.close();admissions.clear();players=0;usage=new ScaleReservations.Usage(0,0,0);metrics.backlog=metrics.ledger=metrics.retained=metrics.connections=metrics.observations=metrics.negotiations=metrics.sharedLedger=0;});owner.shutdown();watchdog.shutdownNow();
        }
        if(Thread.currentThread()!=ownerThread)try{owner.awaitTermination(3,TimeUnit.SECONDS);if(Thread.currentThread()!=watchdogThread)watchdog.awaitTermination(1,TimeUnit.SECONDS);if(acceptor!=null)acceptor.join(1000);for(var peer:closingPeers){if(peer.reader!=null&&peer.reader!=Thread.currentThread())peer.reader.join(1000);if(peer.writer!=null&&peer.writer!=Thread.currentThread())peer.writer.join(1000);}}catch(InterruptedException interrupted){Thread.currentThread().interrupt();}
    }
}
