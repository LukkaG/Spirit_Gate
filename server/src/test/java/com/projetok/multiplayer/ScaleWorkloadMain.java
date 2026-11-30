package com.projetok.multiplayer;

import java.io.*;
import java.lang.management.*;
import java.util.*;
import com.projetok.studio.WorldContent;

/** Processo servidor exclusivo da medição local; stdin de supervisão nunca é lido pelo owner. */
public final class ScaleWorkloadMain {
    private ScaleWorkloadMain() { }
    /** Inicia somente o candidato loopback/C2 e devolve contadores sob solicitação do gerador. */
    public static void main(String[] args)throws Exception {
        long start=System.nanoTime();try(var server=ScaleTcpServer.experimentalLoopback(0,WorldContent.baseline())){
            server.start();System.out.println("PORT "+server.port());System.out.flush();var input=new BufferedReader(new InputStreamReader(System.in));String command;
            while((command=input.readLine())!=null){
                if(command.equals("STOP"))break;if(!command.equals("SAMPLE"))throw new IllegalArgumentException("Comando de supervisão inválido");
                var result=new LinkedHashMap<>(server.metrics().snapshot());result.put("uptimeNs",System.nanoTime()-start);
                var os=ManagementFactory.getOperatingSystemMXBean();result.put("processCpuNs",os instanceof com.sun.management.OperatingSystemMXBean extended?extended.getProcessCpuTime():-1L);
                result.put("failure",server.failure()==null?null:server.failure().toString());System.out.println(json(result));System.out.flush();
            }
        }
    }
    /** JSON somente de medições primitivas/mapas, sem dependência adicionada ao runtime. */
    static String json(Object value){
        if(value==null)return "null";if(value instanceof Number||value instanceof Boolean)return value.toString();
        if(value instanceof Map<?,?> map){var fields=new ArrayList<String>();for(var e:map.entrySet())fields.add(json(e.getKey().toString())+":"+json(e.getValue()));return "{"+String.join(",",fields)+"}";}
        return "\""+value.toString().replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n").replace("\r","\\r")+"\"";
    }
}
