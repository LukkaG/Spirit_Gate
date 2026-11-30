package com.projetok.multiplayer;
import java.net.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
/** TCP local, duas sessoes, nenhuma operacao de socket na thread proprietaria do mundo. */
public final class LocalSimulationServer implements AutoCloseable {
    private final boolean radmin;private final InetAddress bind;private final int requestedPort;private ServerSocket listener;private Thread acceptThread;
    private final AtomicBoolean running=new AtomicBoolean();private final AtomicInteger ids=new AtomicInteger();private final ConnectionReservations reservations;
    private final ConcurrentMap<Integer,Peer> peers=new ConcurrentHashMap<>();private final Set<Integer> departures=ConcurrentHashMap.newKeySet();
    private final ConcurrentMap<Integer,Peer> connections=new ConcurrentHashMap<>();private boolean started;
    private final ArrayBlockingQueue<Runnable> commands=new ArrayBlockingQueue<>(64);private final SessionSimulation world;
    private final ScheduledExecutorService owner=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"coop-world");t.setDaemon(true);return t;});
    private final NetworkDiagnostics diagnostics=new NetworkDiagnostics();
    private long lastTickStart;
    private long presentationCycles;
    private final int snapshotTicks=snapshotTicks();
    private static int snapshotTicks(){int hz=Integer.getInteger("spiritgate.network.snapshotHz",30);if(hz!=10&&hz!=15&&hz!=30)throw new IllegalArgumentException("snapshotHz: 10, 15 or 30");return 30/hz;}
    public NetworkDiagnostics diagnostics(){return diagnostics;}
    private volatile Protocol.State state;private volatile Throwable failure;
    public LocalSimulationServer(InetAddress bind,int port){this(bind,port,false,new CoopWorld());}
    public LocalSimulationServer(InetAddress bind,int port,SessionSimulation simulation){this(bind,port,false,simulation);}
    private LocalSimulationServer(InetAddress bind,int port,boolean lan,SessionSimulation simulation){this(bind,port,lan,simulation,false);}
    private LocalSimulationServer(InetAddress bind,int port,boolean lan,SessionSimulation simulation,boolean radmin){this.radmin=radmin;if(radmin)RadminAccess.requireLocal(bind);if((!radmin&&!bind.isLoopbackAddress()&&(!lan||!bind.isSiteLocalAddress()||bind.isAnyLocalAddress()||bind.isMulticastAddress()))||port<0||port>65535)throw new IllegalArgumentException("Use loopback ou endereco LAN privado explicitamente autorizado");this.bind=bind;requestedPort=port;world=Objects.requireNonNull(simulation);if(!world.operationalTransportAllowed())throw new IllegalArgumentException("Laboratorio SCALE sem transporte operacional");reservations=new ConnectionReservations(Objects.requireNonNull(world.capacity()));state=world.snapshot();}
    public static LocalSimulationServer radmin(InetAddress address,int port,SessionSimulation simulation){return new LocalSimulationServer(address,port,false,simulation,true);}
    public static LocalSimulationServer lan(InetAddress address,int port){return new LocalSimulationServer(address,port,true,new CoopWorld());}
    public synchronized void start()throws IOException{
        if(started||!running.compareAndSet(false,true))throw new IllegalStateException("Servidor ja iniciado/encerrado");started=true;
        try{listener=new ServerSocket();listener.bind(new InetSocketAddress(bind,requestedPort));}catch(IOException error){running.set(false);if(listener!=null)try{listener.close();}catch(IOException ignored){}owner.shutdownNow();throw error;}
        // Registro local antes do primeiro tick; não cria fila de captura nem capacidade TCP.
        if(world instanceof RpgSessionWorld session)owner.execute(()->session.bindCaptureOwner(
                Thread.currentThread(),id->{var peer=peers.get(id);return running.get()&&peer!=null
                        &&!peer.closed.get()&&connections.get(id)==peer&&!departures.contains(id);}));
        owner.scheduleAtFixedRate(()->{long tickStart=System.nanoTime();if(diagnostics.enabled){if(lastTickStart!=0)diagnostics.tickIntervals.add(tickStart-lastTickStart);lastTickStart=tickStart;diagnostics.commandQueue=commands.size();}try{
            drainDepartures();
            // Conclusão de write precede ACK; nenhuma operação acessa socket no owner.
            for(Peer peer:peers.values())if(peer.presentation){peer.channel.consume(world,peer.id);if(peer.channel.hasClaimable())peer.signal();}
            for(int i=0;i<64;i++){var command=commands.poll();if(command==null)break;command.run();}
            if(!running.get())return;
            if(diagnostics.enabled){diagnostics.outboundQueue=peers.values().stream().mapToInt(p->p.outgoing.size()).sum();diagnostics.controlQueue=peers.values().stream().mapToInt(p->p.controls.size()).sum();}
            world.step();state=world.snapshot();
            for(Peer peer:peers.values()) {
                if(world.disconnectRequested(peer.id)){peer.closePeer();continue;}
                if(peer.content)for(int i=0;i<4&&peer.controls.remainingCapacity()>1;i++) {
                    var message=world.nextContent(peer.id);if(message==null)break;
                    if(peer.presentation) {
                        if(message.kind()==Protocol.ContentKind.BEGIN){peer.presentationReady=false;peer.channel.suspend(world,peer.id);}
                        else if(message.kind()==Protocol.ContentKind.RESUME)peer.presentationReady=true;
                    }
                    peer.controls.offer(message);peer.signal();
                }
            }
            if(diagnostics.enabled&&state.tick()%300==0)System.out.println(diagnostics.json());
            boolean presentationDue=++presentationCycles%snapshotTicks==0;
            for(Peer peer:peers.values()) {
                if(peer.presentation) {
                    // Cadência independe do tick congelado, sem avançar o mundo para emitir heartbeat.
                    if(presentationDue&&peer.presentationReady){peer.channel.captureAndOffer(world,peer.id);if(peer.channel.hasClaimable())peer.signal();}
                } else if(state.tick()%snapshotTicks==0) {
                    if(peer.outgoing.poll()!=null&&diagnostics.enabled)diagnostics.replacedSnapshots++;
                    peer.skillSnapshot=peer.skills?world.skillsSnapshotFor(peer.id):null;
                    peer.outgoing.offer(peer.gameplay?world.gameplaySnapshotFor(peer.id):peer.content?new Protocol.RevisionState(world.contentHash(),world.combatSnapshotFor(peer.id)):peer.combat?world.combatSnapshotFor(peer.id):peer.cosmetics?new Protocol.SessionState(world.snapshotFor(peer.id),world.appearancesFor(peer.id)):world.snapshotFor(peer.id));peer.signal();
                }
            }
        }catch(RuntimeException error){failure=error;close();com.projetok.diagnostics.ErrorReports.report("Falha no ciclo do servidor",error);}finally{if(diagnostics.enabled)diagnostics.ticks.add(System.nanoTime()-tickStart);}},0,33_333_333,TimeUnit.NANOSECONDS);
        acceptThread=new Thread(()->{while(running.get())try{Socket socket=listener.accept();if(radmin&&!RadminAccess.address(socket.getInetAddress())){socket.close();continue;}var lease=reservations.acquire();if(lease==null){socket.close();continue;}int id=ids.incrementAndGet();if(id>1_000_000){lease.close();socket.close();continue;}Peer peer=new Peer(id,socket,lease);connections.put(id,peer);peer.start();}catch(IOException error){if(running.get())failure=error;}},"coop-accept");acceptThread.setDaemon(true);acceptThread.start();
    }
    public int port(){if(listener==null)throw new IllegalStateException("Nao iniciado");return listener.getLocalPort();}
    public Protocol.State snapshot(){return state;}public Throwable failure(){return failure;}public boolean running(){return running.get();}
    public int pendingCommands(){return commands.size();}public int connections(){return connections.size();}
    public int players(){return peers.size();}

    /** Aplica um unico prazo de leitura a toda a negociacao, mesmo com fragmentos frequentes. */
    private static final class NegotiationInput extends FilterInputStream {
        private final Socket socket;
        private final long deadline;

        /** Compartilha o prazo da reserva do peer entre Hello e escolha de personagem. */
        NegotiationInput(InputStream input,Socket socket,long deadline){
            super(input);this.socket=socket;this.deadline=deadline;
        }

        /** Recalcula SO_TIMEOUT antes de cada leitura bloqueante, sem renovar o prazo total. */
        private void prepareRead()throws IOException{
            long remaining=deadline-System.nanoTime();
            if(remaining<=0)throw new SocketTimeoutException("Prazo de negociacao esgotado");
            socket.setSoTimeout((int)Math.max(1,TimeUnit.NANOSECONDS.toMillis(remaining)
                    +(remaining%1_000_000==0?0:1)));
        }

        /** Limita inclusive leituras do prefixo de tamanho de um frame. */
        @Override public int read()throws IOException{prepareRead();return in.read();}

        /** Limita o tempo restante de cada parcela do corpo do frame. */
        @Override public int read(byte[] bytes,int offset,int length)throws IOException{
            prepareRead();return in.read(bytes,offset,length);
        }
    }

    private final class Peer {
        final Semaphore ready=new Semaphore(0);
        synchronized void signal(){if(ready.availablePermits()==0)ready.release();}
        final ArrayBlockingQueue<Protocol.Message> controls=new ArrayBlockingQueue<>(4);
        final ConnectionReservations.Lease lease;
        final int id;final Socket socket;final ArrayBlockingQueue<Protocol.Message> outgoing=new ArrayBlockingQueue<>(1);final AtomicBoolean closed=new AtomicBoolean();
        final long negotiationDeadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
        Thread reader,writer;boolean cosmetics,combat,content,gameplay,skills,presentation,presentationReady;
        PresentationChannel channel;
        volatile SkillProtocol.State skillSnapshot;
        Peer(int id,Socket socket,ConnectionReservations.Lease lease){this.id=id;this.socket=socket;this.lease=lease;}
        void start(){if(!running.get()||closed.get()){closePeer();return;}reader=new Thread(this::read,"coop-reader-"+id);reader.setDaemon(true);reader.start();}
        /** Negocia capacidade integral antes da admissão e mantém ACK fora da fila64 de comandos. */
        void read(){try{
            socket.setSoTimeout(2000);socket.setTcpNoDelay(true);
            var input=new BufferedInputStream(socket.getInputStream(),8192);var output=new BufferedOutputStream(socket.getOutputStream(),8192);
            var negotiation=new NegotiationInput(input,socket,negotiationDeadline);
            var hello=Protocol.read(negotiation);
            if(hello instanceof Protocol.Hello requested&&requested.version()==PresentationProtocol.APPLICATION&&!world.supportsPresentationProtocol()){
                Protocol.write(output,new PresentationProtocol.Refusal(1));return;
            }
            if(!(hello instanceof Protocol.Hello h)||(h.version()!=Protocol.VERSION&&(h.version()!=Protocol.COSMETIC_APPLICATION||!world.supportsCosmetics())&&(h.version()!=Protocol.COMBAT_APPLICATION||!world.supportsCombat())&&(h.version()!=Protocol.CONTENT_APPLICATION||!world.supportsContent())&&(h.version()!=Protocol.CHARACTER_APPLICATION||!world.supportsCharacterCreation())&&(h.version()!=Protocol.GAMEPLAY_APPLICATION||!world.supportsGameplay())&&(h.version()!=Protocol.SKILL_APPLICATION||!world.supportsSkills())&&(h.version()!=PresentationProtocol.APPLICATION||!world.supportsPresentationProtocol()))){Protocol.write(output,new Protocol.Error("Protocolo incompativel"));return;}
            SessionCharacterSelection selected=null;
            if(Protocol.supportsCharacterApplication(h.version())){
                var request=Protocol.read(negotiation);
                if(!(request instanceof Protocol.CharacterCreate create)){Protocol.write(output,new Protocol.Error("Escolha de personagem obrigatoria"));return;}
                try{selected=new SessionCharacterSelection(h.name(),create.race(),create.hair(),create.clothing());}
                catch(IllegalArgumentException invalid){Protocol.write(output,new Protocol.Error("Escolha de personagem invalida"));return;}
            }
            presentation=h.version()==PresentationProtocol.APPLICATION;channel=presentation?new PresentationChannel():null;
            skills=Protocol.supportsSkillsApplication(h.version());gameplay=Protocol.supportsGameplayApplication(h.version());content=Protocol.supportsContentApplication(h.version());combat=h.version()==Protocol.COMBAT_APPLICATION||content;cosmetics=h.version()==Protocol.COSMETIC_APPLICATION||combat&&world.supportsCosmetics();
            var selection=selected;var admitted=new CompletableFuture<Boolean>();
            var proof=new CompletableFuture<PresentationProtocol.Proof>();
            if(!commands.offer(()->{if(closed.get()||!running.get()){admitted.complete(false);return;}try{
                boolean accepted=selection==null?world.join(id,h.name(),h.version()):world.join(id,selection,h.version());
                if(accepted&&!lease.admit()){world.leave(id);accepted=false;}
                if(accepted&&presentation){var contract=world.presentationProofFor(id,30/snapshotTicks);
                    if(contract==null){world.leave(id);accepted=false;}else proof.complete(contract);}
                admitted.complete(accepted);
            }catch(IllegalArgumentException invalid){admitted.complete(false);}}))return;
            long remaining=negotiationDeadline-System.nanoTime();
            if(remaining<=0)throw new SocketTimeoutException("Prazo de negociacao esgotado");
            if(!admitted.get(remaining,TimeUnit.NANOSECONDS)){Protocol.write(output,presentation?new PresentationProtocol.Refusal(2):new Protocol.Error(world.admissionFailure()));return;}
            Protocol.write(output,new Protocol.Welcome(id));
            if(presentation){var contract=proof.getNow(null);if(contract==null)throw new IOException("Proof indisponível");Protocol.write(output,contract);}
            socket.setSoTimeout(5000);
            if(!publish(output))return;
            long window=System.nanoTime(),deadline=window+TimeUnit.MINUTES.toNanos(30);int count=0;
            while(running.get()&&!closed.get()){
                var message=Protocol.read(input);long now=System.nanoTime();if(now>deadline)break;if(now-window>1_000_000_000L){window=now;count=0;}if(++count>120)break;
                if(message instanceof Protocol.Bye)break;
                if(presentation&&message instanceof PresentationProtocol.Ack ack){channel.offerAck(ack,now);continue;}
                if(content&&message instanceof Protocol.Content c){if(!commands.offer(()->world.contentAck(id,c)))break;continue;}
                if(combat&&message instanceof Protocol.Ping ping){if(!controls.offer(new Protocol.Pong(ping.nonce())))break;signal();continue;}
                if(content){if(!(message instanceof Protocol.RevisionCommand revision))break;message=revision.command();String hash=revision.hash();var command=message;if(!commands.offer(()->{if(!hash.equals(world.contentHash()))return;if(command instanceof Protocol.Intent intent)world.accept(id,intent);else if(command instanceof Protocol.WorldRequest request)world.request(id,request);else if(command instanceof Protocol.AppearanceRequest request)world.appearance(id,request);else if(gameplay&&command instanceof GameplayProtocol.Request request){boolean accepted=world.gameplay(id,request);if(accepted&&(request.operation()==GameplayProtocol.Operation.QUERY_ATTRIBUTES||request.operation()==GameplayProtocol.Operation.QUERY_ENERGY)){Protocol.Message reply=request.operation()==GameplayProtocol.Operation.QUERY_ENERGY?world.energySnapshotFor(id,request.sequence()):world.attributesSnapshotFor(id);if(!controls.offer(reply))closePeer();else signal();}}else if(skills&&command instanceof SkillProtocol.Request request)world.skill(id,request);}))break;continue;}
                if(message instanceof Protocol.Intent intent){if(world.supportsCombat()&&!combat&&intent.action()!=Protocol.Action.MOVE)break;if(!commands.offer(()->world.accept(id,intent)))break;}else if(combat&&message instanceof Protocol.WorldRequest request){if(!commands.offer(()->world.request(id,request)))break;}else if(cosmetics&&message instanceof Protocol.AppearanceRequest request){if(!commands.offer(()->world.appearance(id,request)))break;}else break;
            }
        }catch(IOException|InterruptedException|ExecutionException|TimeoutException ignored){if(diagnostics.enabled&&!closed.get()&&running.get())diagnostics.transportFailures.incrementAndGet();}finally{closePeer();}}
        /** Controles ficam entre lotes; todos os fragmentos usam o mesmo DTO reivindicado. */
        private void writeLoop(BufferedOutputStream output) {
            try {
                while(!closed.get()) {
                    ready.acquire();ready.drainPermits();long start=System.nanoTime();
                    var control=controls.poll();
                    if(control!=null)diagnostics.write(output,control);
                    else if(presentation) {
                        var delivery=channel.claim();
                        if(delivery!=null) {
                            boolean success=false;
                            try {
                                for(var part:PresentationCutCodec.encode(delivery.snapshot(),delivery.reset(),delivery.eligible()))diagnostics.write(output,part);
                                output.flush();success=true;
                            } finally {channel.complete(delivery,success);}
                        }
                    } else {
                        var next=outgoing.poll();
                        if(next!=null){diagnostics.write(output,next);if(skills&&next instanceof GameplayProtocol.State){var skillFrame=skillSnapshot;if(skillFrame!=null)diagnostics.write(output,skillFrame);}}
                    }
                    if(diagnostics.enabled)diagnostics.writes.add(System.nanoTime()-start);
                    if(!controls.isEmpty()||(presentation?channel.hasClaimable():!outgoing.isEmpty()))signal();
                }
            } catch(IOException|InterruptedException transportFailure) {
                if(diagnostics.enabled&&!closed.get()&&running.get())diagnostics.transportFailures.incrementAndGet();
            } finally {closePeer();}
        }
        /** Publica o peer e inicia o writer sem permitir publicação posterior ao fechamento. */
        private synchronized boolean publish(BufferedOutputStream output){
            if(closed.get()||!running.get())return false;
            peers.put(id,this);
            writer=new Thread(()->writeLoop(output),"coop-writer-"+id);writer.setDaemon(true);writer.start();
            return true;
        }
        synchronized void closePeer(){if(!closed.compareAndSet(false,true))return;peers.remove(id,this);connections.remove(id,this);departures.add(id);try{socket.close();}catch(IOException ignored){}if(writer!=null)writer.interrupt();if(reader!=null&&reader!=Thread.currentThread())reader.interrupt();lease.close();}
    }
    /** Limpa atores no owner, inclusive quando o fechamento venceu a publicação do peer. */
    private void drainDepartures(){for(int id:departures)if(departures.remove(id))world.leave(id);}
    /** Encerra sockets imediatamente e agenda a limpeza final no mesmo owner do join. */
    public synchronized void close(){
        started=true;world.closed();
        if(!running.getAndSet(false)){if(!owner.isShutdown())owner.shutdown();return;}
        try{listener.close();}catch(IOException ignored){}
        for(Peer peer:connections.values())peer.closePeer();
        commands.clear();owner.execute(this::drainDepartures);owner.shutdown();
        if(acceptThread!=null)acceptThread.interrupt();
    }
    /**
     * Aguarda o prazo de smoke ou encerramento real; falhas do servidor chegam ao supervisor.
     * A consulta não acessa o mundo e mantém o owner como único executor da simulação.
     */
    static void awaitTermination(LocalSimulationServer server,int runSeconds)throws Exception {
        long deadline=runSeconds==0?Long.MAX_VALUE:System.nanoTime()+TimeUnit.SECONDS.toNanos(runSeconds);
        while(server.running()&&server.failure()==null&&System.nanoTime()<deadline)Thread.sleep(100);
        if(server.failure()!=null)throw new IllegalStateException("Servidor dedicado interrompido por falha",server.failure());
    }

    /** Inicia o transporte existente sem GUI; o conteúdo baseline exige opção explícita de ensaio. */
    public static void main(String[] args)throws Exception{
        com.projetok.diagnostics.ErrorReports.install("servidor-simulacao");
        int port=54557,runSeconds=0,syntheticLevel=1;var capacity=com.projetok.domain.network.SessionCapacity.DEFAULT;InetAddress address=InetAddress.getByName("127.0.0.1");boolean lan=false,rpg=false,cosmetics=false,combat=false,radmin=false,noRewards=false,baselineContent=false;
        for(int i=0;i<args.length;i++)switch(args[i]){case "--capacity"->{if(++i>=args.length)throw new IllegalArgumentException("Capacidade ausente");capacity=new com.projetok.domain.network.SessionCapacity(Integer.parseInt(args[i]));}case "--synthetic-level"->{if(++i>=args.length)throw new IllegalArgumentException("Nivel ausente");syntheticLevel=Integer.parseInt(args[i]);}case "--port"->{if(++i>=args.length)throw new IllegalArgumentException("Porta ausente");port=Integer.parseInt(args[i]);}case "--bind"->{if(++i>=args.length)throw new IllegalArgumentException("Endereco ausente");address=InetAddress.getByName(args[i]);}case "--allow-lan"->lan=true;case "--radmin-bind"->{if(++i>=args.length)throw new IllegalArgumentException("IPv4 Radmin ausente");address=InetAddress.getByName(args[i]);radmin=true;}case "--no-synthetic-rewards"->noRewards=true;case "--rpg"->rpg=true;case "--combat"->{rpg=true;combat=true;}case "--cosmetics"->cosmetics=true;case "--baseline-content"->{baselineContent=true;rpg=true;combat=true;}case "--run-seconds"->{if(++i>=args.length)throw new IllegalArgumentException("Duracao ausente");runSeconds=Integer.parseInt(args[i]);if(runSeconds<1||runSeconds>60)throw new IllegalArgumentException("Duracao de smoke: 1..60 segundos");}default->throw new IllegalArgumentException("Uso: [--port N] [--bind IP-PRIVADO --allow-lan] [--run-seconds 1..60] [--capacity 2..50]");}
        if(radmin&&lan)throw new IllegalArgumentException("Escolha Radmin ou LAN privada");
        if(cosmetics&&!rpg)throw new IllegalArgumentException("Cosmeticos exigem backend RPG");
        // O bootstrap atual fixa recompensas sintéticas: não anunciar DISABLED sem essa garantia.
        if(baselineContent&&noRewards)throw new IllegalArgumentException("Baseline ainda nao suporta --no-synthetic-rewards");
        var catalog=cosmetics?com.projetok.prototype.rpg.CosmeticCatalog.session((System.getProperty("jpackage.app-path")==null?java.nio.file.Path.of("."):java.nio.file.Path.of(System.getProperty("jpackage.app-path")).toAbsolutePath().getParent()),false):null;
        SessionSimulation simulation;
        if(rpg){
            var session=new RpgSessionWorld(java.util.List.of("reaper","human"),catalog,combat,syntheticLevel,
                    noRewards?com.projetok.rpg.SharedRpgEncounter.RewardPolicy.DISABLED:com.projetok.rpg.SharedRpgEncounter.RewardPolicy.SYNTHETIC_PARTICIPANTS,false,capacity);
            if(baselineContent)session.enableRevisions(com.projetok.studio.WorldContent.baseline());
            simulation=session;
        }else simulation=new CoopWorld(capacity);
        try(var server=new LocalSimulationServer(address,port,lan,simulation,radmin)){
            var shutdown=new Thread(server::close,"dedicated-shutdown");
            Runtime.getRuntime().addShutdownHook(shutdown);
            try{
                server.start();
                System.out.println("Spirit Gate experimental em "+address.getHostAddress()+":"+server.port()+"; sem autenticacao de contas; baseline="+baselineContent+"; application8=false; capacidadePlanejada="+capacity.plannedPlayers()+"; admissaoMaxima="+capacity.admittedPlayers());
                awaitTermination(server,runSeconds);
            }finally{
                try{Runtime.getRuntime().removeShutdownHook(shutdown);}
                catch(IllegalStateException shuttingDown){
                    // SIGTERM já iniciou o shutdown da JVM; o hook permanece responsável pelo close.
                }
            }
        }
    }
}
