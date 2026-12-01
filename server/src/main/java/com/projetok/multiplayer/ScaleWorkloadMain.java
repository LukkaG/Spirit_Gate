package com.projetok.multiplayer;

import java.io.*;
import java.lang.management.ManagementFactory;
import java.util.*;
import com.projetok.studio.*;

/** Servidor isolado da campanha SCALE, com supervisão pelos streams do processo. */
public final class ScaleWorkloadMain {
    private ScaleWorkloadMain() { }

    /** Mantém o bootstrap histórico e permite selecionar a cadência do candidato experimental. */
    public static void main(String[] args)throws Exception {
        int hz=args.length==0?10:Integer.parseInt(args[0]);
        long start=System.nanoTime();
        try(var server=ScaleTcpServer.workload(0,content(args.length>1?args[1]:"BASELINE"),hz)){
            server.start();
            emit("PORT "+server.port());
            var input=new BufferedReader(new InputStreamReader(System.in));
            String command;
            while((command=input.readLine())!=null){
                if(command.equals("CLOCK")){emit(json(Map.of("serverNs",System.nanoTime())));continue;}
                if(command.equals("OBSERVE")){emit(json(server.observation.snapshot()));continue;}
                if(command.equals("STOP")){
                    server.close();
                    if(args.length>0)emit(json(sample(server,start)));
                    if(!server.terminated())throw new IOException("Teardown SCALE incompleto");
                    return;
                }
                if(command.equals("QUIESCENT")&&server.failure()==null){
                    long deadline=System.nanoTime()+2_000_000_000L;
                    while(!server.transportIdle()&&server.failure()==null&&deadline-System.nanoTime()>0)Thread.sleep(10);
                    if(!server.transportIdle()&&server.failure()==null)throw new IOException("Clientes ainda ativos após teardown");
                    emit(json(sample(server,start)));
                    continue;
                }
                if(!command.equals("SAMPLE")&&!command.equals("QUIESCENT"))throw new IllegalArgumentException("Comando de supervisão inválido");
                emit(json(sample(server,start)));
            }
        }
    }

    /** Seleciona apenas conteúdo do laboratório, criado em memória e validado pelo codec real. */
    private static LiveRevision content(String mode)throws Exception {
        var baseline=WorldContent.baseline();
        if(mode.equals("BASELINE"))return baseline;
        var maps=new TreeMap<>(baseline.bundle().maps());
        var forest=maps.get("forest");
        var enemy=forest.elements().stream().filter(e->e.kind()==WorldDocument.Kind.ENEMY).findFirst().orElseThrow();
        var elements=new ArrayList<>(forest.elements().stream().filter(e->e.kind()!=WorldDocument.Kind.ENEMY).toList());
        switch(mode){
            case "TRAVEL"->{ }
            case "DEATH"->{
                int id=0;
                for(int[] point:new int[][]{{205,300},{192,262},{160,238},{120,238},{88,262}}){
                    elements.add(enemy.at("fatal"+id++,point[0],point[1]));
                }
            }
            default->throw new IllegalArgumentException("Conteúdo SCALE desconhecido: "+mode);
        }
        maps.put("forest",forest.withElements(elements));
        return LiveRevision.prepare(0,"forest",maps,new AssetCatalog.Result(List.of(),List.of(),List.of()));
    }

    private static void emit(String line){System.out.println(line);System.out.flush();}

    private static Map<String,Object> sample(ScaleTcpServer server,long start){
        var result=new LinkedHashMap<>(server.metrics().snapshot());
        result.putAll(processMetrics());
        result.putAll(server.transportUsage());
        result.put("uptimeNs",System.nanoTime()-start);
        var failure=server.failure();
        result.put("failure",failure==null?null:failure.toString());
        if(failure!=null){
            var trace=new StringWriter();
            failure.printStackTrace(new PrintWriter(trace));
            result.put("failureTrace",trace.toString());
        }
        return result;
    }

    /** Captura métricas da própria JVM, fora das threads de simulação. */
    static Map<String,Object> processMetrics(){
        var os=ManagementFactory.getOperatingSystemMXBean();
        var memory=ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        var result=new LinkedHashMap<String,Object>();
        result.put("processCpuNs",os instanceof com.sun.management.OperatingSystemMXBean extended?extended.getProcessCpuTime():null);
        result.put("heapUsedBytes",memory.getUsed());
        result.put("heapCommittedBytes",memory.getCommitted());
        result.put("threads",ManagementFactory.getThreadMXBean().getThreadCount());
        result.put("threadIdentities",Thread.getAllStackTraces().keySet().stream()
                .filter(t->t.getName().startsWith("scale-")).map(t->t.getId()+":"+t.getName()).sorted().toList());
        result.put("jvmUptimeMillis",ManagementFactory.getRuntimeMXBean().getUptime());
        result.put("gcCollections",ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(gc->Math.max(0,gc.getCollectionCount())).sum());
        result.put("gcMillis",ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(gc->Math.max(0,gc.getCollectionTime())).sum());
        var compiler=ManagementFactory.getCompilationMXBean();
        result.put("compilationMillis",compiler!=null&&compiler.isCompilationTimeMonitoringSupported()?compiler.getTotalCompilationTime():null);
        if(System.getProperty("os.name").equals("Linux"))linuxMetrics(result);
        return result;
    }

    /** Amostra /proc fora do owner. Tempo em fila mostra conten??o acumulada. */
    private static void linuxMetrics(Map<String,Object> result){
        var proc=java.nio.file.Path.of("/proc/self");
        try(var status=java.nio.file.Files.lines(proc.resolve("status"));
                var descriptors=java.nio.file.Files.list(proc.resolve("fd"));
                var tasks=java.nio.file.Files.list(proc.resolve("task"))){
            status.filter(line->line.startsWith("VmRSS:")).findFirst().ifPresent(line->
                    result.put("processRssBytes",1024L*Long.parseLong(line.trim().split("\\s+")[1])));
            result.put("processDescriptorsSampled",descriptors.count());
            try(var sockets=java.nio.file.Files.list(proc.resolve("fd"))){
                var identities=new ArrayList<String>();
                for(var fd:sockets.toList())try{var link=java.nio.file.Files.readSymbolicLink(fd).toString();if(link.startsWith("socket:"))identities.add(link);}
                catch(java.nio.file.NoSuchFileException ended){/* Descritor encerrado durante a amostragem. */}
                Collections.sort(identities);result.put("socketIdentities",identities);
            }
            for(var task:tasks.toList()){
                try{
                    if(!java.nio.file.Files.readString(task.resolve("comm")).trim().equals("scale-owner"))continue;
                    var schedule=java.nio.file.Files.readString(task.resolve("schedstat")).trim().split("\\s+");
                    result.put("ownerRunningNs",Long.parseLong(schedule[0]));
                    result.put("ownerRunQueueNs",Long.parseLong(schedule[1]));
                    break;
                }catch(java.nio.file.NoSuchFileException ended){/* Thread conclu?da durante a amostra. */}
            }
        }catch(IOException|NumberFormatException unavailable){
            result.put("procMetricsError",unavailable.toString());
        }
    }

    /** Serializa apenas os tipos usados nas medições, sem dependência externa. */
    static String json(Object value){
        if(value==null)return "null";
        if(value instanceof Number||value instanceof Boolean)return value.toString();
        if(value instanceof Map<?,?> map){var fields=new ArrayList<String>();for(var e:map.entrySet())fields.add(json(e.getKey().toString())+":"+json(e.getValue()));return "{"+String.join(",",fields)+"}";}
        if(value instanceof Iterable<?> items){var fields=new ArrayList<String>();for(var item:items)fields.add(json(item));return "["+String.join(",",fields)+"]";}
        var escaped=new StringBuilder("\"");
        for(char c:value.toString().toCharArray()){
            if(c=='"'||c=='\\')escaped.append('\\').append(c);
            else if(c<32)escaped.append(String.format("\\u%04x",(int)c));
            else escaped.append(c);
        }
        return escaped.append('"').toString();
    }
}
