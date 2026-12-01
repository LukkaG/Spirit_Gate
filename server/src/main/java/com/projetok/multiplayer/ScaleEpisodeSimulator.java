package com.projetok.multiplayer;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import com.projetok.studio.AssetCatalog;

/** Ensaio SCALE-005.4 com episódios seriais e orçamento global fixo de coleta. */
public final class ScaleEpisodeSimulator {
    private static final long SECOND=1_000_000_000L;
    private ScaleEpisodeSimulator() { }

    /** Usa duas conexões reais e supervisão privada pelos pipes; não cria mensagens wire. */
    public static void main(String[] args)throws Exception {
        if(args.length!=3)throw new IllegalArgumentException("Informe frequência, N/P etc. e JSONL novo");
        int hz=Integer.parseInt(args[0]);String[] profiles=args[1].split("/");
        if(!List.of(10,15,30).contains(hz)||profiles.length!=2||Arrays.stream(profiles).anyMatch(p->!Set.of("N","L","P","R").contains(p)))
            throw new IllegalArgumentException("Célula inválida");
        int episodes=hz==10?3:hz==15?2:1;
        var executable=Path.of(System.getProperty("java.home"),"bin","java").toString();
        var pool=Executors.newFixedThreadPool(2);
        try(var report=Files.newBufferedWriter(Path.of(args[2]),StandardOpenOption.CREATE_NEW)){
            var process=new ProcessBuilder(executable,"-Dspiritgate.scale.observe="+System.getProperty("spiritgate.scale.observe","true"),
                    "-Dspiritgate.scale.alignedHistogram="+System.getProperty("spiritgate.scale.alignedHistogram","true"),"-cp",System.getProperty("java.class.path"),
                    ScaleWorkloadMain.class.getName(),Integer.toString(hz),"BASELINE").redirectError(ProcessBuilder.Redirect.INHERIT).start();
            try(var input=process.inputReader();var output=process.outputWriter()){
                var supervisor=new Supervisor(input,output,report);
                String portLine=input.readLine();if(portLine==null||!portLine.startsWith("PORT "))throw new IOException("Sem porta SCALE");
                int port=Integer.parseInt(portLine.substring(5));
                row(report,"config",Map.of("instrument","scale0054-v1","serverPid",process.pid(),"generatorPid",ProcessHandle.current().pid(),
                        "hz",hz,"profiles",List.of(profiles),"episodesPlanned",episodes,"warmupSeconds",10,"collectionSeconds",60));
                supervisor.sample("resourceBaseline","SAMPLE");
                long collectionEnd=Long.MAX_VALUE;
                for(int episode=1;episode<=episodes;episode++){
                    var ready=new CountDownLatch(2);var activation=new CompletableFuture<Long>();
                    long episodeEnd=collectionEnd;
                    var results=new ArrayList<Future<Map<String,Object>>>();
                    for(int seat=0;seat<2;seat++){
                        var peer=new Peer(port,seat,profiles[seat],ready,activation,episodeEnd);
                        results.add(pool.submit(peer::run));
                    }
                    if(!ready.await(15,TimeUnit.SECONDS))throw new IOException("Bootstrap pendente");
                    long healthyStart=System.nanoTime();
                    row(report,"episodeWarmup",Map.of("episode",episode,"generatorNs",healthyStart));
                    sleepUntil(Math.min(collectionEnd,healthyStart+10*SECOND));
                    if(results.stream().anyMatch(Future::isDone))throw new IOException("Peer falhou durante aquecimento saudável");
                    if(System.nanoTime()>=collectionEnd){activation.completeExceptionally(new IOException("Orçamento de coleta esgotado"));break;}
                    if(episode==1){supervisor.sample("measurementStart","SAMPLE");collectionEnd=System.nanoTime()+60*SECOND;}
                    supervisor.sample("clockBefore","CLOCK");
                    long barrier=System.nanoTime();activation.complete(barrier);
                    row(report,"barrier",Map.of("episode",episode,"generatorNs",barrier));
                    sleepUntil(Math.min(collectionEnd,barrier+6*SECOND));
                    supervisor.sample("episodeEnd","SAMPLE");
                    var peers=new ArrayList<Map<String,Object>>();for(var future:results)peers.add(future.get(3,TimeUnit.SECONDS));
                    row(report,"episode",Map.of("episode",episode,"peers",peers));
                    supervisor.sample("quiescenceStart","QUIESCENT");
                    sleepUntil(System.nanoTime()+5*SECOND);
                    supervisor.sample("quiescenceEnd","SAMPLE");
                    supervisor.sample("clockAfter","CLOCK");
                }
                sleepUntil(collectionEnd);
                supervisor.sample("measurementEnd","SAMPLE");
                supervisor.sample("observations","OBSERVE");
                supervisor.sample("teardown","STOP");
                if(!process.waitFor(10,TimeUnit.SECONDS)||process.exitValue()!=0)throw new IOException("Servidor não encerrou normalmente");
            }finally{if(process.isAlive()){process.destroy();if(!process.waitFor(5,TimeUnit.SECONDS))process.destroyForcibly();}}
        }finally{pool.shutdownNow();}
    }

    /** A correlação é um intervalo: serverNs corresponde a algum instante entre envio e retorno. */
    private record Supervisor(BufferedReader input,BufferedWriter output,BufferedWriter report){
        void sample(String type,String command)throws IOException {
            long before=System.nanoTime();output.write(command);output.newLine();output.flush();
            String value=input.readLine();long after=System.nanoTime();
            if(value==null||!value.startsWith("{"))throw new IOException("Resposta de supervisão ausente");
            report.write("{\"type\":"+ScaleWorkloadMain.json(type)+",\"generatorBeforeNs\":"+before+",\"generatorAfterNs\":"+after+",\"data\":"+value+"}");
            report.newLine();report.flush();
        }
    }

    private static void row(BufferedWriter report,String type,Object data)throws IOException {
        report.write(ScaleWorkloadMain.json(Map.of("type",type,"data",data)));report.newLine();report.flush();
    }
    private static void sleepUntil(long deadline)throws InterruptedException {
        long remaining=deadline-System.nanoTime();if(remaining>0)TimeUnit.NANOSECONDS.sleep(remaining);
    }

    /** Cada peer conserva leitura, aplicação e recibos saudáveis até observar a barreira. */
    private static final class Peer implements ScaleConsumer.Application {
        final int port,seat;final String profile;final CountDownLatch ready;final CompletableFuture<Long> activation;final long budgetEnd;
        long snapshots,events,sequence,visualSamples,lastVisual;
        final List<Map<String,Long>> progress=new ArrayList<>();
        boolean active;
        Peer(int port,int seat,String profile,CountDownLatch ready,CompletableFuture<Long> activation,long budgetEnd){
            this.port=port;this.seat=seat;this.profile=profile;this.ready=ready;this.activation=activation;this.budgetEnd=budgetEnd;
        }
        Map<String,Object> run()throws Exception {
            var result=new LinkedHashMap<String,Object>();result.put("seat",seat);result.put("targetProfile",profile);
            boolean thunder=profile.equals("P");
            try(var client=new ScaleTcpClient(port,new SessionCharacterSelection("Episódio "+seat,thunder?"reaper":"aetheri","none","none"),
                    this,new AssetCatalog.Result(List.of(),List.of(),List.of()))){
                var identity=client.contract().identity();
                result.put("identity",Map.of("authority",identity.authority().toString(),"context",identity.context(),"generation",identity.generation(),
                        "participant",client.destination().participant(),"destinationGeneration",client.destination().generation()));
                result.put("bootstrapNs",System.nanoTime());ready.countDown();
                while(!activation.isDone())client.poll();
                long barrier=activation.get();long active=System.nanoTime();
                this.active=true;
                result.put("activatedNs",active);result.put("barrierNs",barrier);result.put("warmupSnapshots",snapshots);result.put("warmupEvents",events);
                long end=Math.min(budgetEnd,barrier+6*SECOND),next=active;int step=0;
                if(profile.equals("R"))client.readWithoutApplying();
                while(System.nanoTime()<end){
                    long now=System.nanoTime();
                    if(now>=next){
                        if(thunder){if(step==0)client.request(45,++sequence,4,"thunder");if(step==1)client.request(46,++sequence,5,0,0L,0f,0f);}
                        else if(!profile.equals("R")){
                            if(step==0)client.request(45,++sequence,4,"bow_long");
                            else if(step%8==1||step%8==2)client.request(46,++sequence,step%8==1?5:3,0,0L,220f,300f);
                            else client.request(44,++sequence,0,0f,0f);
                        }
                        step++;next=now+200_000_000L;
                    }
                    if(profile.equals("P"))TimeUnit.MILLISECONDS.sleep(10);else client.poll();
                }
                result.put("commands",sequence);result.put("snapshots",snapshots);result.put("events",events);
                result.put("visualSamples",visualSamples);
            }catch(IOException failed){result.put("error",failed.toString());}
            finally{result.put("closedNs",System.nanoTime());result.put("progress",progress);}
            return result;
        }
        @Override public void snapshot(ScaleCutCodec.State state){snapshots++;long now=System.nanoTime();
            if(progress.size()<4096)progress.add(Map.of("atNs",now,"snapshots",snapshots,"events",events,"commands",sequence));
            if(!active||!profile.equals("L")||now-lastVisual>=500_000_000L){visualSamples++;lastVisual=now;}}
        @Override public void event(ScalePageCodec.Event event){events++;}
        @Override public void terminal(ScalePageCodec.Lifecycle terminal){ }
    }
}
