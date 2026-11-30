package com.projetok.multiplayer;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import com.projetok.studio.AssetCatalog;

/** Gerador headless que usa um consumidor confinado por conexão SCALE. */
public final class ScalePlayerSimulator {
    private static final AssetCatalog.Result EMPTY=new AssetCatalog.Result(List.of(),List.of(),List.of());
    private enum Profile { N, L, P, R, E, T }
    private enum Behavior { MOVE, BOW, THUNDER, TRAVEL, DEATH }
    private enum Content { BASELINE, TRAVEL, DEATH }
    private record Config(int players,long seed,int warmup,int seconds,int hz,int actions,
            Behavior behavior,Content content,List<Profile> profiles,int delay,int stageDelay,int cycles,Path output) {

        /** Valida previamente os limites da campanha e o formato das opções. */
        static Config parse(String[] args){
            var values=new HashMap<String,String>();
            var supported=Set.of("players","seed","warmup","seconds","hz","actions","behavior","content","region","profiles","delay","stageDelay","cycles","out");
            for(String arg:args){
                var pair=arg.split("=",2);
                if(pair.length!=2||!supported.contains(pair[0])||values.putIfAbsent(pair[0],pair[1])!=null)
                    throw new IllegalArgumentException("Opção SCALE inválida: "+arg);
            }
            int players=bounded(values,"players",2,1,50);
            int hz=bounded(values,"hz",10,10,30);
            int delay=bounded(values,"delay",0,0,250);
            if(!List.of(10,15,30).contains(hz)||!List.of(0,50,100,250).contains(delay))
                throw new IllegalArgumentException("Cadência ou atraso fora do contrato SCALE");
            var profiles=Arrays.stream(values.getOrDefault("profiles","N").split("/",-1)).map(Profile::valueOf).toList();
            if(profiles.size()!=1&&profiles.size()!=players)throw new IllegalArgumentException("Informe um perfil comum ou um por jogador");
            if(!values.getOrDefault("region","forest").equals("forest"))
                throw new IllegalArgumentException("O contrato SCALE inicia em forest. Use TRAVEL para visitar village");
            var behavior=Behavior.valueOf(values.getOrDefault("behavior","BOW"));
            String defaultContent=switch(behavior){case TRAVEL->"TRAVEL";case DEATH->"DEATH";default->"BASELINE";};
            return new Config(players,Long.parseLong(values.getOrDefault("seed","42")),bounded(values,"warmup",0,0,600),
                    bounded(values,"seconds",10,1,3600),hz,bounded(values,"actions",5,1,30),
                    behavior,Content.valueOf(values.getOrDefault("content",defaultContent)),profiles,delay,bounded(values,"stageDelay",0,0,250),
                    bounded(values,"cycles",1,1,100),Path.of(Objects.requireNonNull(values.get("out"),"Informe out=<arquivo novo.jsonl>")));
        }

        private static int bounded(Map<String,String> values,String key,int fallback,int min,int max){
            int value=Integer.parseInt(values.getOrDefault(key,Integer.toString(fallback)));
            if(value<min||value>max)throw new IllegalArgumentException(key+" fora de ["+min+","+max+"]");
            return value;
        }

        Profile profile(int index){return profiles.get(profiles.size()==1?0:index);}
    }

    private ScalePlayerSimulator() { }

    /** Inicia a JVM servidora local e grava um fluxo JSONL com amostras finitas e teardown. */
    public static void main(String[] args)throws Exception {
        var cfg=Config.parse(args);
        try(var report=Files.newBufferedWriter(cfg.output(),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)){
            var executable=Path.of(System.getProperty("java.home"),"bin",
                    System.getProperty("os.name").startsWith("Windows")?"java.exe":"java");
            var process=new ProcessBuilder(executable.toString(),"-Djava.awt.headless=true","-cp",
                    System.getProperty("java.class.path"),ScaleWorkloadMain.class.getName(),Integer.toString(cfg.hz()),cfg.content().name())
                    .redirectError(ProcessBuilder.Redirect.INHERIT).start();
            var control=Executors.newSingleThreadExecutor();
            var players=Executors.newFixedThreadPool(cfg.players());
            try(var input=process.inputReader();var output=process.outputWriter()){
                String ready=control.submit(input::readLine).get(15,TimeUnit.SECONDS);
                if(ready==null||!ready.startsWith("PORT "))throw new IOException("Servidor SCALE sem porta: "+ready);
                int port=Integer.parseInt(ready.substring(5));
                row(report,"config",Map.ofEntries(Map.entry("players",cfg.players()),Map.entry("seed",cfg.seed()),Map.entry("warmup",cfg.warmup()),
                        Map.entry("seconds",cfg.seconds()),Map.entry("hz",cfg.hz()),Map.entry("actions",cfg.actions()),
                        Map.entry("behavior",cfg.behavior()),Map.entry("profiles",cfg.profiles()),Map.entry("delay",cfg.delay()),
                        Map.entry("stageDelay",cfg.stageDelay()),Map.entry("cycles",cfg.cycles()),Map.entry("content",cfg.content()),Map.entry("region","forest"),Map.entry("serverPid",process.pid())));
                sample(report,"startup",control,input,output,"SAMPLE");
                for(int cycle=1;cycle<=cfg.cycles();cycle++){
                    runCycle(cfg,port,cycle,players,report,control,input,output);
                }
                sample(report,"teardown",control,input,output,"STOP");
                if(!process.waitFor(10,TimeUnit.SECONDS)||process.exitValue()!=0)
                    throw new IOException("Encerramento da JVM SCALE falhou");
            }finally{
                players.shutdownNow();
                if(process.isAlive()){
                    process.destroy();
                    if(!process.waitFor(5,TimeUnit.SECONDS))process.destroyForcibly();
                }
                control.shutdownNow();
            }
        }
    }

    /** Sincroniza apenas a fase do ensaio. Cada conexão tem leitura e aplicação próprias. */
    private static void runCycle(Config cfg,int port,int cycle,ExecutorService players,BufferedWriter report,
            ExecutorService control,BufferedReader input,BufferedWriter output)throws Exception {
        var ready=new CountDownLatch(cfg.players());
        var start=new CompletableFuture<Long>();
        var attempts=new ArrayList<Future<Map<String,Object>>>();
        for(int i=0;i<cfg.players();i++){
            int index=i;
            attempts.add(players.submit(()->new Player(cfg,index,cycle).run(port,ready,start)));
        }
        if(!ready.await(15,TimeUnit.SECONDS))throw new IOException("Negociações SCALE pendentes");
        long begin=System.nanoTime();
        start.complete(begin);
        TimeUnit.NANOSECONDS.sleep(Math.max(0,begin+TimeUnit.SECONDS.toNanos(cfg.warmup())-System.nanoTime()));
        sample(report,"measurementStart",control,input,output,"SAMPLE");
        long deadline=begin+TimeUnit.SECONDS.toNanos(cfg.warmup()+cfg.seconds());
        while(deadline-System.nanoTime()>TimeUnit.SECONDS.toNanos(60)){
            Thread.sleep(60_000);
            sample(report,"measurement",control,input,output,"SAMPLE");
        }
        TimeUnit.NANOSECONDS.sleep(Math.max(0,deadline-System.nanoTime()));
        sample(report,"measurementEnd",control,input,output,"SAMPLE");
        var results=new ArrayList<Map<String,Object>>();
        for(var attempt:attempts)results.add(attempt.get(10,TimeUnit.SECONDS));
        row(report,"cycle",Map.of("cycle",cycle,"players",results,"generator",ScaleWorkloadMain.processMetrics()));
        sample(report,"afterClients",control,input,output,"QUIESCENT");
        var admitted=results.stream().filter(peer->Boolean.TRUE.equals(peer.get("admitted"))).toList();
        if(admitted.size()!=Math.min(2,cfg.players()))
            throw new IOException("Número de bootstraps SCALE fora do esperado");
        for(var peer:admitted){
            boolean healthy=peer.get("profile")==Profile.N||peer.get("profile")==Profile.L;
            if(healthy&&(peer.containsKey("error")||((Number)peer.get("snapshots")).longValue()<2))
                throw new IOException("Participante saudável não completou o ensaio; consulte a linha cycle");
        }
    }

    private static void row(BufferedWriter file,String type,Object data)throws IOException {
        file.write(ScaleWorkloadMain.json(Map.of("type",type,"data",data)));
        file.newLine();file.flush();
    }

    private static void sample(BufferedWriter file,String type,ExecutorService control,
            BufferedReader input,BufferedWriter output,String command)throws Exception {
        output.write(command);output.newLine();output.flush();
        String data=control.submit(input::readLine).get(10,TimeUnit.SECONDS);
        if(data==null||!data.startsWith("{"))throw new IOException("Amostra SCALE ausente");
        file.write("{\"type\":"+ScaleWorkloadMain.json(type)+",\"data\":"+data+"}");
        file.newLine();file.flush();
        if(!data.contains("\"failure\":null"))throw new IOException("Falha autoritativa, consulte a amostra "+type);
    }

    private static final class Player implements ScaleConsumer.Application {
        private final Config cfg;
        private final int index;
        private final Profile profile;
        private final SplittableRandom random;
        private long visualSamples,lastVisualSnapshot;
        private long sequence,snapshots,events,combat,terminals,commands,lastEvent,applyNs,applyMaxNs;
        private long moves,energyDrops,cooldownSnapshots,deaths,respawns,regionChanges,terminalImpacts;
        private final Map<String,Long> visuals=new TreeMap<>();
        private record Impact(int participant,long generation,long tick) { }
        private record ActorIdentity(int participant,long generation) { }
        private record Execution(ActorIdentity actor,long execution) { }
        private record Victim(int id,long generation) { }
        private record ImpactCount(long total,boolean fourOnOneTarget) { }
        private record Completion(boolean terminalReceived,ImpactCount impacts) { }
        private final Map<Impact,Map<Victim,Long>> hits=new LinkedHashMap<>();
        private final Map<ActorIdentity,Execution> terminalMarkers=new LinkedHashMap<>();
        private final Map<Execution,Completion> pendingCompletions=new LinkedHashMap<>();
        private long completeTerminals,incompleteTerminals,snapshotCallbackNs,terminalCallbackNs;
        private int self;
        private long requestedTravelGeneration;
        private String region;
        private ScaleCutCodec.Actor previous;

        Player(Config cfg,int index,int cycle){
            this.cfg=cfg;this.index=index;profile=cfg.profile(index);
            random=new SplittableRandom(cfg.seed()+31L*cycle+index);
        }

        /** Executa ações somente depois do bootstrap e registra o progresso observado pelo peer. */
        Map<String,Object> run(int port,CountDownLatch ready,CompletableFuture<Long> start)throws Exception {
            var result=new LinkedHashMap<String,Object>();
            result.put("index",index);result.put("profile",profile);result.put("admitted",false);
            long allocated=ScaleMetrics.allocated();
            String race=cfg.behavior()==Behavior.BOW?"aetheri":index==0?"reaper":"human";
            ScaleTcpClient connection;
            try{
                connection=new ScaleTcpClient(port,new SessionCharacterSelection("Simulador "+(index+1),race,"none","none"),this,EMPTY);
            }catch(IOException failed){
                result.put("bootstrapErrorType",failed.getClass().getSimpleName());
                result.put("error",failed.toString());return result;
            }finally{ready.countDown();}
            try(var client=connection){
                self=client.destination().participant();
                result.put("admitted",true);result.put("participant",self);
                result.put("contentHash",HexFormat.of().formatHex(client.contract().hash()));
                play(client,start.get(20,TimeUnit.SECONDS));
                result.put("finalRegion",client.region());
            }catch(IOException failed){result.put("error",failed.toString());}
            if(Boolean.getBoolean("spiritgate.scale.tracePages"))result.put("deliveryTrace",connection.deliveryTrace());
            result.put("visualSamples",visualSamples);result.put("snapshots",snapshots);result.put("events",events);result.put("combat",combat);
            result.put("terminals",terminals);result.put("commandsWritten",commands);
            result.put("bytesRead",connection.bytesRead());result.put("bytesWritten",connection.bytesWritten());
            result.put("moves",moves);result.put("energyDrops",energyDrops);result.put("cooldownSnapshots",cooldownSnapshots);
            result.put("deaths",deaths);result.put("respawns",respawns);result.put("regionChanges",regionChanges);
            result.put("visuals",visuals);result.put("terminalImpacts",terminalImpacts);
            result.put("eventCallbackNs",applyNs);result.put("eventCallbackMaxNs",applyMaxNs);
            result.put("snapshotCallbackNs",snapshotCallbackNs);result.put("terminalCallbackNs",terminalCallbackNs);
            result.put("completeFourHitTerminals",completeTerminals);result.put("otherNormalTerminals",incompleteTerminals);
            result.put("unmatchedTerminalEvidence",pendingCompletions.size());
            result.put("window","bootstrap+warmup+measurement+drain");
            result.put("allocatedBytes",ScaleMetrics.allocationDelta(allocated));
            return result;
        }

        private void play(ScaleTcpClient client,long begin)throws Exception {
            client.receiptDelayMillis(cfg.delay());
            if(profile==Profile.R)client.discardEventPages();
            long deadline=begin+TimeUnit.SECONDS.toNanos(cfg.warmup()+cfg.seconds());
            long drain=deadline+TimeUnit.MILLISECONDS.toNanos(750);
            region=client.region();
            if(profile==Profile.P){
                if(cfg.behavior()==Behavior.THUNDER){
                    // Inicia press?o na coleta e permanece sem leitura ou recibo.
                    long pressureAt=begin+TimeUnit.SECONDS.toNanos(cfg.warmup());
                    TimeUnit.NANOSECONDS.sleep(Math.max(0,pressureAt-System.nanoTime()));
                    ask(client,45,++sequence,4,"thunder");
                    TimeUnit.NANOSECONDS.sleep(1_000_000_000L/cfg.actions());
                    ask(client,46,++sequence,5,0,0L,0f,0f);
                }
                TimeUnit.NANOSECONDS.sleep(Math.max(0,drain-System.nanoTime()));
                return;
            }
            long next=begin;
            long period=1_000_000_000L/cfg.actions();
            int step=0;
            while(drain-System.nanoTime()>0){
                long now=System.nanoTime();
                if(deadline-now>0&&client.resumed()&&now-next>=0&&profile!=Profile.R){
                    act(client,step++);next=now+period;
                }
                if(profile==Profile.T)TimeUnit.MILLISECONDS.sleep(cfg.stageDelay());
                if(client.poll()&&client.region()!=null){
                    if(region!=null&&!region.equals(client.region()))regionChanges++;
                    region=client.region();
                }
            }
        }

        private void ask(ScaleTcpClient client,int opcode,Object... fields)throws IOException {
            client.request(opcode,fields);commands++;
        }

        private void act(ScaleTcpClient client,int step)throws IOException {
            if(previous!=null&&previous.hp()==0){
                ask(client,53,++sequence,0,"self");return;
            }
            if(cfg.behavior()==Behavior.THUNDER){
                if(index==0&&step==0)ask(client,45,++sequence,4,"thunder");
                if(index==0&&step==1)ask(client,46,++sequence,5,0,0L,0f,0f);
                return;
            }
            if(step==0&&cfg.behavior()==Behavior.BOW){
                ask(client,45,++sequence,4,"bow_long");return;
            }
            if(cfg.behavior()==Behavior.TRAVEL){
                var generation=client.contract().identity().generation();
                if(index!=0||requestedTravelGeneration==generation)return;
                if("forest".equals(region)&&regionChanges==0){
                    ask(client,53,++sequence,4,client.portalFrom(region));requestedTravelGeneration=generation;
                }else if("village".equals(region)&&previous!=null){
                    if(previous.y()>=350){
                        ask(client,44,++sequence,0,0f,0f);
                        ask(client,53,++sequence,4,client.portalFrom(region));requestedTravelGeneration=generation;
                    }else ask(client,44,++sequence,0,0f,1f);
                }
                return;
            }
            if(cfg.behavior()==Behavior.DEATH){
                ask(client,45,++sequence,10,"self");return;
            }
            int phase=step%8;
            if(cfg.behavior()==Behavior.BOW&&(phase==1||phase==2)){
                ask(client,46,++sequence,phase==1?5:3,0,0L,220f,300f);
            }else if(phase==3){
                ask(client,45,++sequence,6,"none");
            }else{
                float angle=(float)(random.nextInt(4)*Math.PI/2);
                ask(client,44,++sequence,0,(float)Math.cos(angle),(float)Math.sin(angle));
            }
        }

        @Override public void snapshot(ScaleCutCodec.State state)throws IOException {
            long start=System.nanoTime();
            // Amostra a apresentação sem bloquear a aplicação do corte ou seu recibo.
            snapshots++;
            if(profile!=Profile.L||visualSamples==0||start-lastVisualSnapshot>=500_000_000L){
                visualSamples++;
                lastVisualSnapshot=start;
            }
            if(state.skills().cooldowns().stream().anyMatch(value->value>0))cooldownSnapshots++;
            for(var actor:state.actors())if(actor.id()==self){
                if(previous!=null){
                    if(previous.x()!=actor.x()||previous.y()!=actor.y())moves++;
                    if(previous.energy()>actor.energy())energyDrops++;
                    if(previous.hp()>0&&actor.hp()==0)deaths++;
                    if(previous.hp()==0&&actor.hp()>0)respawns++;
                }
                previous=actor;
                break;
            }
            snapshotCallbackNs+=System.nanoTime()-start;
        }

        @Override public void event(ScalePageCodec.Event event)throws IOException {
            long start=System.nanoTime();
            if(profile==Profile.E)try{
                TimeUnit.MILLISECONDS.sleep(cfg.stageDelay());
            }catch(InterruptedException interrupted){
                Thread.currentThread().interrupt();
                throw new InterruptedIOException("Aplicação de evento SCALE interrompida");
            }
            if(event.sequence()<=lastEvent)throw new IOException("Sequência reaplicada: "+event.sequence());
            lastEvent=event.sequence();events++;
            if(event.payload() instanceof ScalePageCodec.Combat fact){
                combat++;
                if(fact.type()==1&&cfg.behavior()==Behavior.THUNDER){
                    var impact=new Impact(event.participant(),event.generation(),event.tick());
                    hits.computeIfAbsent(impact,ignored->new HashMap<>())
                            .merge(new Victim(fact.enemy(),fact.generation()),1L,Long::sum);
                    if(hits.size()>512)hits.remove(hits.keySet().iterator().next());
                }
            }else if(event.payload() instanceof ScalePageCodec.Visual visual){
                visuals.merge(visual.skill(),1L,Long::sum);
                if(cfg.behavior()==Behavior.THUNDER&&visual.skill().equals("thunder_5")
                        &&visual.fromX()==visual.x()&&visual.fromY()==visual.y()){
                    // O marcador visual e o combate usam o relógio global. O lifecycle usa ticks locais.
                    var execution=terminalMarkers.remove(new ActorIdentity(event.participant(),event.generation()));
                    if(execution!=null){
                        var impacts=hits.remove(new Impact(event.participant(),event.generation(),event.tick()));
                        long total=impacts==null?0:impacts.values().stream().mapToLong(Long::longValue).sum();
                        boolean four=impacts!=null&&impacts.containsValue(4L);
                        recordCompletion(execution,false,new ImpactCount(total,four));
                    }
                }
            }else if(cfg.behavior()==Behavior.THUNDER&&event.payload() instanceof ScalePageCodec.Lifecycle lifecycle
                    &&lifecycle.phase()==1){
                var actor=new ActorIdentity(event.participant(),event.generation());
                terminalMarkers.put(actor,new Execution(actor,lifecycle.execution()));
                if(terminalMarkers.size()>32)terminalMarkers.remove(terminalMarkers.keySet().iterator().next());
            }
            long elapsed=System.nanoTime()-start;
            applyNs+=elapsed;applyMaxNs=Math.max(applyMaxNs,elapsed);
        }

        /** Cruza o marcador de impacto com o terminal, que pode chegar em outra página. */
        private void recordCompletion(Execution execution,boolean terminalReceived,ImpactCount impacts){
            var previous=pendingCompletions.get(execution);
            if(previous!=null){
                terminalReceived|=previous.terminalReceived();
                if(impacts==null)impacts=previous.impacts();
            }
            if(terminalReceived&&impacts!=null){
                pendingCompletions.remove(execution);
                terminalImpacts+=impacts.total();
                if(impacts.fourOnOneTarget())completeTerminals++;else incompleteTerminals++;
            }else{
                pendingCompletions.put(execution,new Completion(terminalReceived,impacts));
                if(pendingCompletions.size()>32)pendingCompletions.remove(pendingCompletions.keySet().iterator().next());
            }
        }

        @Override public void terminal(ScalePageCodec.Lifecycle terminal){
            long start=System.nanoTime();
            terminals++;
            if(terminal.phase()==1&&cfg.behavior()==Behavior.THUNDER){
                var actor=new ActorIdentity(terminal.participant(),terminal.generation());
                recordCompletion(new Execution(actor,terminal.execution()),true,null);
            }
            terminalCallbackNs+=System.nanoTime()-start;
        }
    }
}
