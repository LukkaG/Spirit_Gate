package com.projetok.multiplayer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.*;
import java.lang.management.*;
import javax.management.NotificationEmitter;
import com.sun.management.GarbageCollectionNotificationInfo;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/** Sonda exclusiva de cópia de ensaio: armazena cada ciclo, sem janela móvel de 256 valores. */
public final class PresentationLoadProbe {
    private static final long PERIOD=33_333_333L;
    private static final long[] durations=new long[120_000],lags=new long[120_000];
    private static volatile long from=Long.MAX_VALUE,until=Long.MIN_VALUE;
    private static int count,streak,maxStreak;
    private static boolean overflow,invalidDeadline;
    private PresentationLoadProbe() { }
    private static final int LIMIT=120_000;
    private static final Map<String,Series> phases=new java.util.concurrent.ConcurrentHashMap<>();
    private static final ThreadLocal<Integer> protocolDepth=ThreadLocal.withInitial(()->0);
    private static volatile boolean observing;
    private static final long[][] processSamples=new long[9][12_000],gcSamples=new long[4][12_000];
    private static int processCount,gcCount,gcLabelCount;
    private static final String[][] gcLabels=new String[32][3];
    private static volatile boolean metricsOverflow;
    private static Thread samplerThread;
    private static final List<Runnable> listenerCleanup=new ArrayList<>();
    private static long captureSum;
    private static final ThreadLocal<long[]> batchCodec=ThreadLocal.withInitial(()->new long[1]);
    public static void batchBegan(){batchCodec.get()[0]=0;}
    public static void codec(long duration){batchCodec.get()[0]+=duration;}
    public static void batchEnded(){phase("codecBatch-"+Thread.currentThread().getName(),batchCodec.get()[0]);}

    private static final long[] cancelAt=new long[3];
    private static final int[] acceptedCasts=new int[3];
    public static int acceptedCasts(){return acceptedCasts[1]+acceptedCasts[2];}
    public static void resetWorkload(){Arrays.fill(cancelAt,0);Arrays.fill(acceptedCasts,0);}
    private static final Map<Thread,Long> pendingWrites=new java.util.concurrent.ConcurrentHashMap<>();
    /** Conta casts efetivamente aceitos; a cada terceiro exercita remoção no tick15. */
    public static void acceptedCast(int id,long tick){phase("acceptedCast-peer"+id,1);if(++acceptedCasts[id]%3==0)cancelAt[id]=tick+15;}
    /** Fixture administrativa de cancelamento, executada exclusivamente pelo owner após step. */
    public static void workload(SessionSimulation world,long tick){
        for(int id=1;id<=2;id++)if(cancelAt[id]>0&&tick>=cancelAt[id]){
            try{var field=RpgSessionWorld.class.getDeclaredField("skills");field.setAccessible(true);
                ((com.projetok.rpg.RpgSkillEngine)field.get(world)).remove(id);
                var refresh=RpgSessionWorld.class.getDeclaredMethod("refreshPresentation");refresh.setAccessible(true);refresh.invoke(world);
                phase("fixtureCancellation-peer"+id,1);cancelAt[id]=0;
            }catch(ReflectiveOperationException error){throw new IllegalStateException("Fixture de cancelamento indisponível",error);}
        }
    }
    public static void writeBegan(){pendingWrites.put(Thread.currentThread(),System.nanoTime());}
    public static void writeEnded(){pendingWrites.remove(Thread.currentThread());}

    /** Série limitada por produtor; nenhum histograma móvel substitui as amostras da rodada. */
    private static final class Series {
        final long[] values=new long[LIMIT];int size;boolean overflow;
        synchronized void add(long value){if(size==LIMIT)overflow=true;else values[size++]=value;}
    }
    /** Registra uma fase apenas durante a janela medida. */
    public static void phase(String name,long value){var series=phases.computeIfAbsent(name,k->new Series());long now=System.nanoTime();if(now>=from&&now<until)series.add(value);}
    /** Configuração real do socket na negociação; estes valores não são amostras temporais. */
    public static void configuration(String name,long value){phases.computeIfAbsent(name,k->new Series()).add(value);}
    /** Marca entrada para separar somente o codec externo dos codecs aninhados. */
    public static boolean protocolEnter(){int depth=protocolDepth.get();protocolDepth.set(depth+1);return depth==0;}
    public static void protocolExit(){protocolDepth.set(protocolDepth.get()-1);}
    /** Captura por peer e soma das capturas do mesmo ciclo owner. */
    public static void capture(int id,long duration){phase("capture-peer"+id,duration);captureSum+=duration;}
    /** Observa filas no owner, sem atravessar a fronteira de propriedade do ledger. */
    public static void queues(int commands,int controls,int outgoing,int ledger,int inbox,int flight,int completion){
        phase("commands",commands);phase("controls",controls);phase("outgoing",outgoing);
        phase("ledger",ledger);phase("ackInbox",inbox);phase("inFlight",flight);phase("completion",completion);
    }
    /** Coleta RSS Linux, heap/CPU e GC fora do owner; ausência de RSS é explicitamente -1. */
    public static void observe(LocalSimulationServer server){
        var heapPools=ManagementFactory.getMemoryPoolMXBeans().stream().filter(p->p.getType()==MemoryType.HEAP).map(MemoryPoolMXBean::getName).collect(java.util.stream.Collectors.toSet());
        for(var collector:ManagementFactory.getGarbageCollectorMXBeans())if(collector instanceof NotificationEmitter emitter){
            javax.management.NotificationListener listener=(notification,handback)->{
                if(!notification.getType().equals(GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION))return;
                var info=GarbageCollectionNotificationInfo.from((javax.management.openmbean.CompositeData)notification.getUserData());
                long now=System.nanoTime();
        if(now<from||now>=until)return;
                long heapAfter=info.getGcInfo().getMemoryUsageAfterGc().entrySet().stream().filter(e->heapPools.contains(e.getKey())).mapToLong(e->e.getValue().getUsed()).sum();
                synchronized(gcSamples){if(gcCount==12_000)metricsOverflow=true;else{gcSamples[0][gcCount]=now;gcSamples[1][gcCount]=info.getGcInfo().getDuration();gcSamples[2][gcCount]=heapAfter;
                    int label=0;for(;label<gcLabelCount;label++)if(gcLabels[label][0].equals(info.getGcName())&&gcLabels[label][1].equals(info.getGcAction())&&gcLabels[label][2].equals(info.getGcCause()))break;
                    if(label==gcLabelCount){if(label==gcLabels.length){metricsOverflow=true;return;}gcLabels[label][0]=info.getGcName();gcLabels[label][1]=info.getGcAction();gcLabels[label][2]=info.getGcCause();gcLabelCount++;}
                    gcSamples[3][gcCount++]=label;}}
            };emitter.addNotificationListener(listener,null,null);
            listenerCleanup.add(()->{try{emitter.removeNotificationListener(listener);}catch(javax.management.ListenerNotFoundException error){throw new IllegalStateException(error);}});
        }
        observing=true;
        Thread sampler=new Thread(()->{long nextFullGc=from;while(observing&&System.nanoTime()<until){
            long now=System.nanoTime();if(now>=from){
                int fullGcSeconds=Integer.getInteger("spiritgate.probe.fullGcSeconds",0);
                if(fullGcSeconds>0&&now>=nextFullGc){System.gc();nextFullGc=now+fullGcSeconds*1_000_000_000L;}
                long rss=-1;try{
                for(String line:Files.readAllLines(Path.of("/proc/self/status")))if(line.startsWith("VmRSS:"))rss=Long.parseLong(line.replaceAll("[^0-9]",""))*1024;
            }catch(IOException ignored){}long cpu=-1;var os=ManagementFactory.getOperatingSystemMXBean();if(os instanceof com.sun.management.OperatingSystemMXBean bean)cpu=bean.getProcessCpuTime();
                long oldestWrite=pendingWrites.values().stream().mapToLong(t->Math.max(0,now-t)).max().orElse(0);
                long tx=0,rx=0;boolean tcpAvailable=false;
                try{for(String table:List.of("/proc/net/tcp","/proc/net/tcp6"))for(String row:Files.readAllLines(Path.of(table))){
                    String[] columns=row.strip().split("\\s+");if(columns.length<5||!columns[1].contains(":"))continue;
                    int localPort=Integer.parseInt(columns[1].substring(columns[1].lastIndexOf(':')+1),16);
                    if(localPort!=server.port())continue;String[] queues=columns[4].split(":");
                    tx+=Long.parseLong(queues[0],16);rx+=Long.parseLong(queues[1],16);tcpAvailable=true;
                }}catch(IOException ignored){}
                if(processCount==12_000)metricsOverflow=true;else{long[] values={now,rss,ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(),cpu,server.connections(),server.pendingCommands(),oldestWrite,tcpAvailable?tx:-1,tcpAvailable?rx:-1};for(int i=0;i<values.length;i++)processSamples[i][processCount]=values[i];processCount++;}}
            try{Thread.sleep(100);}catch(InterruptedException stop){return;}
        }},"b15-process-sampler");sampler.setDaemon(true);samplerThread=sampler;sampler.start();
    }
    /** Persiste observações brutas; percentis e estabilidade são avaliados separadamente pelo runner. */
    public static void writeMetrics(Path output)throws IOException{
        observing=false;
        if(samplerThread!=null){samplerThread.interrupt();try{samplerThread.join(2000);}catch(InterruptedException error){Thread.currentThread().interrupt();throw new IOException(error);}if(samplerThread.isAlive())throw new IOException("Amostrador não encerrou");}
        listenerCleanup.forEach(Runnable::run);listenerCleanup.clear();
        if(metricsOverflow)throw new IOException("Buffer de métricas excedido");
        try(var writer=Files.newBufferedWriter(output.resolveSibling(output.getFileName()+".phases.csv"),StandardOpenOption.CREATE_NEW)){
            writer.write("phase,value,overflow\n");for(var entry:new TreeMap<>(phases).entrySet())synchronized(entry.getValue()){
                var series=entry.getValue();for(int i=0;i<series.size;i++)writer.write(entry.getKey()+","+series.values[i]+","+series.overflow+"\n");}
        }
        writeMatrix(output.resolveSibling(output.getFileName()+".process.csv"),"nanoTime,rssBytes,heapUsedBytes,cpuNs,connections,commands,oldestWritePendingNs,kernelTxBytes,kernelRxBytes",processSamples,processCount);
        synchronized(gcSamples){try(var writer=Files.newBufferedWriter(output.resolveSibling(output.getFileName()+".gc.csv"),StandardOpenOption.CREATE_NEW)){
            writer.write("nanoTime,pauseMillis,heapAfterGcBytes,collector,action,cause\n");
            for(int row=0;row<gcCount;row++){int label=(int)gcSamples[3][row];writer.write(gcSamples[0][row]+","+gcSamples[1][row]+","+gcSamples[2][row]+","+gcLabels[label][0]+","+gcLabels[label][1]+","+gcLabels[label][2]+"\n");}
        }}
    }
    private static void writeMatrix(Path path,String header,long[][] values,int size)throws IOException{
        try(var writer=Files.newBufferedWriter(path,StandardOpenOption.CREATE_NEW)){writer.write(header+"\n");for(int row=0;row<size;row++){for(int column=0;column<values.length;column++){if(column>0)writer.write(",");writer.write(Long.toString(values[column][row]));}writer.write("\n");}}
    }


    /** Antes do primeiro comando do owner; custo de observação é igual nas duas versões. */
    public static void started(long now,ScheduledFuture<?> scheduled){
        captureSum=0;
        if(now<from||now>=until)return;
        if(count==durations.length){overflow=true;return;}
        if(scheduled==null){invalidDeadline=true;return;}
        // O future conserva o deadline desta invocação até o retorno do Runnable.
        long lag=Math.max(0,-scheduled.getDelay(TimeUnit.NANOSECONDS));lags[count]=lag;
        streak=lag>PERIOD?streak+1:0;maxStreak=Math.max(maxStreak,streak);
    }
    /** Chamado no finally, incluindo comandos, step, capturas e publicação nos mailboxes. */
    public static void finished(long start,long end){
        if(start<from||start>=until)return;
        if(count==durations.length){overflow=true;return;}
        durations[count++]=end-start;
        phase("captureSum",captureSum);
    }
    /** Delimita a fase medida; warmup e bootstrap não entram nos quantis. */
    public static void measure(long start,long end){
        phases.computeIfAbsent("captureSum",k->new Series());
        for(int id=1;id<=2;id++)for(String name:List.of("acceptedCast-peer","fixtureCancellation-peer"))phases.computeIfAbsent(name+id,k->new Series());
        from=start;until=end;
    }

    /** Exporta as amostras em ordem de coleta depois que o executor terminou. */
    public static void writeSamples(Path path) throws IOException {
        try (var writer = Files.newBufferedWriter(path, StandardOpenOption.CREATE_NEW)) {
            writer.write("tickNs,lagNs\n");
            for (int index = 0; index < count; index++) {
                writer.write(durations[index] + "," + lags[index] + "\n");
            }
        }
    }
    private static long quantile(long[] values,int size,double q){
        if(size==0)throw new IllegalStateException("Nenhuma amostra");
        var copy=Arrays.copyOf(values,size);Arrays.sort(copy);
        return copy[Math.min(size-1,(int)Math.ceil(size*q)-1)];
    }
    /** Somente após encerramento e awaitTermination do executor proprietário. */
    public static String json(){
        return "{\"samples\":"+count+",\"overflow\":"+overflow
                +",\"invalidDeadline\":"+invalidDeadline
                +",\"tickP50Ns\":"+quantile(durations,count,.5)+",\"tickP95Ns\":"+quantile(durations,count,.95)
                +",\"tickP99Ns\":"+quantile(durations,count,.99)+",\"tickMaxNs\":"+quantile(durations,count,1)
                +",\"lagP50Ns\":"+quantile(lags,count,.5)+",\"lagP95Ns\":"+quantile(lags,count,.95)
                +",\"lagP99Ns\":"+quantile(lags,count,.99)+",\"lagMaxNs\":"+quantile(lags,count,1)
                +",\"maxConsecutiveLateCycles\":"+maxStreak+"}";
    }
}
