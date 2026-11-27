package com.projetok.multiplayer;

import com.projetok.rpg.SharedRpgEncounter;
import com.projetok.studio.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** Calibração TCP da B1.5, executada em JVM própria, sem JUnit, GUI ou persistência. */
public final class PresentationCalibration {
    private PresentationCalibration() { }
    /** Durações explicitamente selecionadas pelo runner; não alteram o owner nem os gates. */
    private static int warmupSeconds(){return Integer.getInteger("spiritgate.probe.warmupSeconds",10);}
    private static int measuredSeconds(){return Integer.getInteger("spiritgate.probe.measuredSeconds",60);}
    private static void require(boolean value,String message){if(!value)throw new IllegalStateException(message);}

    /** Comportamento do consumidor após RESUME. O roteiro de comandos é independente da leitura. */
    enum Mode { N, R, P, L }

    private static final Set<String> PROFILES = Set.of("NN", "NR", "NP", "PP", "NL", "LL");
    private static final long SLOW_INTERVAL_MILLIS = 500;

    /** Cliente neutro compartilhado por referência/candidato: consome frames reais sem renderer. */
    static final class Peer implements AutoCloseable {
        private static final int LEDGER_WIRE_REASON = 2;
        final Socket socket;
        final boolean modern;
        final Mode mode;
        final AtomicReference<Throwable> failure=new AtomicReference<>();
        final PresentationCutCodec.Assembly assembly=new PresentationCutCodec.Assembly();
        final Thread reader;
        final String hash;
        volatile boolean closed;
        volatile long latestTick=-1,cuts,normalReceipts,activeCuts,appliedCuts,acksSent,eligibleCuts,ledgerCuts;
        private long sequence=1;

        /** Entrada de teste: socket já negociado, preservando o mesmo reader e ACK da campanha. */
        Peer(Socket socket) {
            this.socket=socket;modern=true;mode=Mode.N;hash="a".repeat(64);
            reader=new Thread(this::read,"b15-reader-ack-regression");reader.setDaemon(true);reader.start();
        }

        Peer(LocalSimulationServer server,int application,String name,Mode mode)throws Exception {
            modern=application==8;
            this.mode=mode;
            socket=new Socket();socket.setTcpNoDelay(true);socket.setReceiveBufferSize(16_384);
            socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(),server.port()),2000);
            PresentationLoadProbe.configuration("clientReceiveBufferBytes-"+name,socket.getReceiveBufferSize());
            socket.setSoTimeout(4000);
            send(new Protocol.Hello(application,name));send(new Protocol.CharacterCreate("reaper","none","none"));
            require(Protocol.read(socket.getInputStream()) instanceof Protocol.Welcome,"Welcome ausente");
            if(modern)require(Protocol.read(socket.getInputStream()) instanceof PresentationProtocol.Proof,"Proof ausente");
            String revision=null;boolean resumed=false;
            for(int i=0;i<5000&&!resumed;i++) {
                var message=Protocol.read(socket.getInputStream());
                if(message instanceof Protocol.Content c){
                    revision=c.hash();
                    if(c.kind()==Protocol.ContentKind.END)send(new Protocol.Content(Protocol.ContentKind.READY,c.transaction(),c.hash(),0,new byte[0]));
                    if(c.kind()==Protocol.ContentKind.ACTIVATE)send(new Protocol.Content(Protocol.ContentKind.ACTIVE,c.transaction(),c.hash(),0,new byte[0]));
                    resumed=c.kind()==Protocol.ContentKind.RESUME;
                } else require(!modern,"Corte anterior a RESUME");
            }
            require(resumed,"Bootstrap incompleto");hash=Objects.requireNonNull(revision);
            command(new GameplayProtocol.Request(sequence,GameplayProtocol.Operation.CHOOSE_DOMAIN,"thunder"));
            if (mode == Mode.P) {
                reader = null;
            } else {
                reader = new Thread(this::read, "b15-reader-" + name);
                reader.setDaemon(true);
                reader.start();
            }
        }
        private synchronized void send(Protocol.Message message)throws IOException {Protocol.write(socket.getOutputStream(),message);}
        private void command(Protocol.Message message)throws IOException {send(new Protocol.RevisionCommand(hash,message));}
        /** Comandos iguais em todos os processos; tentativas respeitam cooldown/energia do engine. */
        void movement(int direction)throws IOException {command(new Protocol.Intent(++sequence,Protocol.Action.MOVE,0,direction));}
        void cast()throws IOException {command(new SkillProtocol.Request(++sequence,5,0,0,0,0));}
        private void read(){
            try {
                while(!closed) {
                    var message=Protocol.read(socket.getInputStream());
                    if(modern) {
                        require(message instanceof PresentationProtocol.Part,"Frame inesperado após bootstrap");
                        var cut=assembly.offer((PresentationProtocol.Part)message,System.nanoTime());if(cut==null)continue;
                        latestTick=cut.header().tick();cuts++;
                        var header = cut.header();
                        if (header.reason() == LEDGER_WIRE_REASON
                                && (header.flags() & PresentationProtocol.ACK_INELIGIBLE) != 0) ledgerCuts++;
                        if (mode == Mode.R) continue;
                        appliedCuts++;
                        if(!cut.active().isEmpty())activeCuts++;
                        normalReceipts+=cut.receipts().stream().filter(PresentationCutCodec.Receipt::normal).count();
                        synchronized(this){if((cut.header().flags()&PresentationProtocol.ACK_INELIGIBLE)==0){
                            if(closed)return;
                            eligibleCuts++;
                            send(new PresentationProtocol.Ack(header.authority(),header.context(),header.cut(),header.frontier()));
                            acksSent++;
                        }}
                    } else if(message instanceof GameplayProtocol.State state){
                        latestTick=state.combat().session().world().tick();
                        cuts++;
                        if (mode != Mode.R) appliedCuts++;
                    } else {
                        require(message instanceof SkillProtocol.State,"Frame legado inesperado");
                        continue;
                    }
                    // Limita cortes completos. Fragmentos de um mesmo corte são lidos juntos.
                    if (mode == Mode.L) Thread.sleep(SLOW_INTERVAL_MILLIS);
                }
            } catch(Exception error){if(!closed)failure.compareAndSet(null,error);}
        }
        public void close() throws Exception {
            synchronized(this){closed = true;socket.close();}
            if (reader != null) {
                reader.interrupt();
                reader.join(2000);
                require(!reader.isAlive(), "Reader não encerrou");
            }
            if(modern&&mode==Mode.N)require(acksSent==eligibleCuts,"Perfil N deixou corte elegível sem ACK");
        }
    }

    /** Valida o comportamento observado de cada consumidor sem usar frescor para o perfil parado. */
    private static void verifyPeer(Peer peer, Mode mode, long finalTick) {
        if (mode == Mode.R || mode == Mode.P) {
            require(peer.appliedCuts == 0 && peer.acksSent == 0, "Consumidor pausado aplicou ou confirmou cortes");
        }
        if (mode == Mode.P) {
            require(peer.reader == null && peer.cuts == 0 && peer.latestTick == -1, "Perfil P leu após o bootstrap");
            return;
        }
        if (mode == Mode.L) {
            require(peer.appliedCuts >= (warmupSeconds()+measuredSeconds())*1000/SLOW_INTERVAL_MILLIS-10 && peer.appliedCuts <= (warmupSeconds()+measuredSeconds())*1000/SLOW_INTERVAL_MILLIS+2, "Perfil L fora da faixa de leitura esperada");
            if (peer.modern) require(peer.acksSent > 0, "Perfil L não confirmou cortes elegíveis");
            return;
        }
        require(peer.cuts > 0 && peer.latestTick >= finalTick - 30, "Leitor ficou para trás");
        if (peer.modern && mode == Mode.R) {
            require(peer.ledgerCuts > 0, "Perfil R não observou saturação do ledger");
        }
        if (peer.modern && mode == Mode.N) {
            require(peer.activeCuts > 0 && peer.normalReceipts > 0, "Lifecycle não foi observado");
            synchronized(peer){require(peer.acksSent == peer.eligibleCuts, "Perfil N não confirmou todo corte elegível");}
        }
    }

    /** Controle sem jogo/socket: distingue atraso do agendador de custo do combate/transporte. */
    private static void schedulerOnly(Path output)throws Exception {
        var executor=Executors.newSingleThreadScheduledExecutor();
        var future=new AtomicReference<ScheduledFuture<?>>();
        long start=System.nanoTime(),warmupEnd=start+warmupSeconds()*1_000_000_000L,end=warmupEnd+measuredSeconds()*1_000_000_000L;
        PresentationLoadProbe.measure(warmupEnd,end);
        future.set(executor.scheduleAtFixedRate(()->{
            long began=System.nanoTime();PresentationLoadProbe.started(began,future.get());
            PresentationLoadProbe.finished(began,System.nanoTime());
        },0,33_333_333L,TimeUnit.NANOSECONDS));
        try {while(System.nanoTime()<end)Thread.sleep(100);}
        finally {executor.shutdownNow();require(executor.awaitTermination(5,TimeUnit.SECONDS),"Agendador não encerrou");}
        String json="{\"kind\":\"scheduler-only-no-game-no-sockets\",\"warmupSeconds\":"+warmupSeconds()+",\"measuredSeconds\":"+measuredSeconds()+",\"probe\":"+PresentationLoadProbe.json()+"}";
        writeResult(output, json);
    }

    /** Persiste as amostras fora do executor antes de publicar o resumo da medição. */
    private static void writeResult(Path output, String json) throws IOException {
        PresentationLoadProbe.writeSamples(output.resolveSibling(output.getFileName() + ".samples.csv"));
        PresentationLoadProbe.writeMetrics(output);
        Files.writeString(output, json, StandardOpenOption.CREATE_NEW);
        System.out.println(json);
    }

    /** Cena de ensaio sem IA; a cópia instrumentada acrescenta seis atores sintéticos apenas ao DTO. */
    private static RpgSessionWorld createWorld(boolean optIn)throws Exception{
        var world=new RpgSessionWorld(List.of("reaper","reaper"),null,true,20,SharedRpgEncounter.RewardPolicy.DISABLED,optIn);
        var maps=new TreeMap<>(WorldContent.baseline().bundle().maps());
        maps.replaceAll((name,map)->{
            var elements=new ArrayList<>(map.elements().stream().filter(e->e.kind()!=WorldDocument.Kind.ENEMY&&e.kind()!=WorldDocument.Kind.NPC).toList());
            return map.withElements(elements);
        });
        world.enableRevisions(LiveRevision.prepare(0,"forest",maps,new AssetCatalog.Result(List.of(),List.of(),List.of())));
        return world;
    }
    /** Um ciclo fecha os peers antes do servidor, permitindo ao owner abandonar contextos. */
    private static List<java.lang.ref.WeakReference<Object>> teardownCycle(int application,boolean optIn)throws Exception{
        PresentationLoadProbe.resetWorkload();var world=createWorld(optIn);var server=new LocalSimulationServer(InetAddress.getLoopbackAddress(),0,world);
        var references=new ArrayList<java.lang.ref.WeakReference<Object>>();
        references.add(new java.lang.ref.WeakReference<>(world));references.add(new java.lang.ref.WeakReference<>(server));
        var ownerField=LocalSimulationServer.class.getDeclaredField("owner");ownerField.setAccessible(true);
        var executor=(ExecutorService)ownerField.get(server);server.start();
        try{
            try(var first=new Peer(server,application,"CicloA",Mode.N);var second=new Peer(server,application,"CicloB",Mode.N)){
                int castsBefore=PresentationLoadProbe.acceptedCasts();first.cast();second.cast();long tick=server.snapshot().tick();long deadline=System.nanoTime()+2_000_000_000L;
                while(server.snapshot().tick()<tick+2||PresentationLoadProbe.acceptedCasts()<castsBefore+2){require(System.nanoTime()<deadline,"Cast sem progresso no teardown");Thread.sleep(5);}
                var connectionsField=LocalSimulationServer.class.getDeclaredField("connections");connectionsField.setAccessible(true);
                for(Object transportPeer:((Map<?,?>)connectionsField.get(server)).values()){
                    references.add(new java.lang.ref.WeakReference<>(transportPeer));
                    var channelField=transportPeer.getClass().getDeclaredField("channel");channelField.setAccessible(true);
                    Object channel=channelField.get(transportPeer);if(channel!=null)references.add(new java.lang.ref.WeakReference<>(channel));
                }
            }
            long deadline=System.nanoTime()+5_000_000_000L;
            while(server.connections()!=0||server.players()!=0){require(System.nanoTime()<deadline,"Sockets não abandonados");Thread.sleep(5);}
            var sessionsField=RpgSessionWorld.class.getDeclaredField("sessions");sessionsField.setAccessible(true);
            while(!executor.submit(()->((Map<?,?>)sessionsField.get(world)).isEmpty()).get(2,TimeUnit.SECONDS)){
                require(System.nanoTime()<deadline,"Sessões retidas após sockets fechados");Thread.sleep(5);
            }
            var presentationField=RpgSessionWorld.class.getDeclaredField("presentation");presentationField.setAccessible(true);
            var presentation=presentationField.get(world);
            if(presentation!=null)for(String name:List.of("participants","observers","latest")){
                var field=presentation.getClass().getDeclaredField(name);field.setAccessible(true);
                require(((Map<?,?>)field.get(presentation)).isEmpty(),"Contexto de apresentação retido: "+name);
            }
        }finally{server.close();require(executor.awaitTermination(5,TimeUnit.SECONDS),"Owner retido no teardown");}
        return references;
    }
    /** Cem processos lógicos sequenciais; GC comparável e referências fracas são provas separadas. */
    private static void teardown(int application,boolean optIn,Path output)throws Exception{
        var baseline=Thread.getAllStackTraces().keySet().stream().filter(Thread::isAlive).map(Thread::getId).collect(java.util.stream.Collectors.toSet());
        var heaps=new ArrayList<Long>();var references=new ArrayList<java.lang.ref.WeakReference<Object>>();
        for(int cycle=0;cycle<100;cycle++){
            references.addAll(teardownCycle(application,optIn));
            long deadline=System.nanoTime()+5_000_000_000L;
            while(Thread.getAllStackTraces().keySet().stream().anyMatch(t->t.isAlive()&&!baseline.contains(t.getId())&&t.getName().startsWith("coop-"))){
                require(System.nanoTime()<deadline,"Thread de transporte persistente após5s");Thread.sleep(10);
            }
            long before=java.lang.management.ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(java.lang.management.GarbageCollectorMXBean::getCollectionCount).sum();
            System.gc();long after=java.lang.management.ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(java.lang.management.GarbageCollectorMXBean::getCollectionCount).sum();
            require(after>before,"GC não comparável no teardown");
            heaps.add(java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed());
            require(references.stream().noneMatch(ref->ref.get()!=null),"Servidor/mundo retido apósGC");
        }
        var first=new ArrayList<>(heaps.subList(0,10));var last=new ArrayList<>(heaps.subList(90,100));Collections.sort(first);Collections.sort(last);
        long growth=last.get(5)-first.get(5);
        String json="{\"kind\":\"teardown\",\"cycles\":100,\"application\":"+application+",\"retainedWeakReferences\":0,\"heapGrowthBytes\":"+growth+",\"heapGatePassed\":"+(growth<=1_048_576)+",\"postGcHeapBytes\":"+heaps+"}";
        Files.writeString(output,json,StandardOpenOption.CREATE_NEW);require(growth<=1_048_576,"Heap retido excedeu1MiB");
    }

    /** Roteiro de 10s de aquecimento e 60s medidos, com aplicação remota normal ou pausada. */
    public static void main(String[] args)throws Exception {
        require(args.length==3 || args.length==4,"Uso: application optIn output.json [NN|NR|NP|PP|NL|LL]");
        String profile = args.length == 4 ? args[3] : "NN";
        require(PROFILES.contains(profile), "Perfil desconhecido");
        Mode firstMode = Mode.valueOf(profile.substring(0, 1));
        Mode secondMode = Mode.valueOf(profile.substring(1));
        int application=Integer.parseInt(args[0]);boolean optIn=Boolean.parseBoolean(args[1]);
        if(Boolean.getBoolean("spiritgate.probe.teardown")){teardown(application,optIn,Path.of(args[2]));return;}
        if(application==0){schedulerOnly(Path.of(args[2]));return;}
        var world=createWorld(optIn);
        var server=new LocalSimulationServer(InetAddress.getLoopbackAddress(),0,world);
        var ownerField=LocalSimulationServer.class.getDeclaredField("owner");ownerField.setAccessible(true);
        var executor=(ExecutorService)ownerField.get(server);
        long cutsA,cutsB,activeA,activeB,receiptsA,receiptsB,finalTick,measuredStart;
        String contentHash, consumerMetrics;
        server.start();
        try(var first=new Peer(server,application,"CargaA",firstMode);
            var second=new Peer(server,application,"CargaB",secondMode)) {
            contentHash=first.hash;require(contentHash.equals(second.hash),"Revisões diferentes entre peers");
            require(executor.submit(()->world.combatSnapshotFor(1).session().world().actors().size()).get(2,TimeUnit.SECONDS)==8,
                    "A cena de captura não contém os oito atores previstos");
            long start=System.nanoTime(),warmupEnd=start+warmupSeconds()*1_000_000_000L,end=warmupEnd+measuredSeconds()*1_000_000_000L;
            measuredStart=warmupEnd;PresentationLoadProbe.measure(warmupEnd,end);
            PresentationLoadProbe.observe(server);
            long nextMove=start,nextCast=start+1_000_000_000L;int moves=0;
            while(System.nanoTime()<end) {
                long now=System.nanoTime();
                require(server.failure()==null,"Falha no owner");require(server.players()==2,"Peer saiu durante carga");
                require(first.failure.get()==null&&second.failure.get()==null,"Reader falhou: "+first.failure.get()+" / "+second.failure.get());
                if(now>=nextMove){first.movement(++moves%2==0?1:-1);second.movement(moves%2==0?-1:1);nextMove+=1_000_000_000L;}
                if(now>=nextCast){first.cast();second.cast();nextCast+=10_000_000_000L;}
                Thread.sleep(10); // Ritmo do gerador; não estabelece ordem concorrente nem avança simulação.
            }
            finalTick=server.snapshot().tick();require(finalTick>(warmupSeconds()+measuredSeconds())*25,"Simulação não progrediu");
            require(server.players()==2 && server.failure()==null, "Sessões ou owner falharam no fim da carga");
            first.close();second.close();
            verifyPeer(first, firstMode, finalTick);
            verifyPeer(second, secondMode, finalTick);
            cutsA=first.cuts;cutsB=second.cuts;activeA=first.activeCuts;activeB=second.activeCuts;
            receiptsA=first.normalReceipts;receiptsB=second.normalReceipts;
            consumerMetrics = "\"profile\":\"" + profile + "\",\"appliedCuts\":[" + first.appliedCuts + "," + second.appliedCuts
                    + "],\"eligibleCuts\":[" + first.eligibleCuts + "," + second.eligibleCuts
                    + "],\"acksSent\":[" + first.acksSent + "," + second.acksSent + "],\"ledgerCuts\":["
                    + first.ledgerCuts + "," + second.ledgerCuts + "],";
        } finally {server.close();require(executor.awaitTermination(5,TimeUnit.SECONDS),"Owner não encerrou");}
        String json="{\"application\":"+application+",\"optIn\":"+optIn+",\"contentHash\":\""+contentHash+"\",\"warmupSeconds\":"+warmupSeconds()+",\"measuredSeconds\":"+measuredSeconds()+","
                +"\"measurementStartNano\":"+measuredStart+",\"finalTick\":"+finalTick+",\"cuts\":["+cutsA+","+cutsB+"],"
                +"\"activeCutObservations\":["+activeA+","+activeB+"],\"normalReceiptObservations\":["+receiptsA+","+receiptsB+"],"
                +consumerMetrics+"\"probe\":"+PresentationLoadProbe.json()+"}";
        writeResult(Path.of(args[2]), json);
    }
}
