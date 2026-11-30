package com.projetok.multiplayer;

import java.io.*;
import java.nio.file.*;
import java.lang.management.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/** Três ensaios preliminares: servidor e gerador em JVMs distintas, somente TCP loopback/C2. */
@Timeout(60)
class ScaleTcpWorkloadTest {
    private static long number(String json,String field){var match=Pattern.compile("\""+field+"\":([0-9]+)").matcher(json);assertTrue(match.find(),json);return Long.parseLong(match.group(1));}
    private static long cpu(){var os=ManagementFactory.getOperatingSystemMXBean();return os instanceof com.sun.management.OperatingSystemMXBean extended?extended.getProcessCpuTime():-1;}
    /** RSS real do processo informado; indisponibilidade é explícita, nunca substituída por heap. */
    private static long rss(long pid)throws Exception {
        if(System.getProperty("os.name").startsWith("Windows")){
            var powershell=Path.of(System.getenv("SystemRoot"),"System32","WindowsPowerShell","v1.0","powershell.exe");
            var process=new ProcessBuilder(powershell.toString(),"-NoProfile","-NonInteractive","-Command","(Get-Process -Id "+pid+").WorkingSet64").redirectError(ProcessBuilder.Redirect.DISCARD).start();
            try{assertTrue(process.waitFor(3,TimeUnit.SECONDS));assertEquals(0,process.exitValue());return Long.parseLong(new String(process.getInputStream().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).trim());}
            finally{if(process.isAlive())process.destroyForcibly();}
        }
        for(String line:Files.readAllLines(Path.of("/proc",Long.toString(pid),"status")))if(line.startsWith("VmRSS:"))return Long.parseLong(line.replaceAll("[^0-9]",""))*1024;
        throw new IOException("RSS indisponível");
    }
    @Test void separateProcessesMeasureRealReceiptsAndBoundedFlightUnderSimulatedReturnRtt()throws Exception {
        for(int delay:List.of(0,100,250)){
            String java=Path.of(System.getProperty("java.home"),"bin",System.getProperty("os.name").startsWith("Windows")?"java.exe":"java").toString();
            String classpath=System.getProperty("surefire.test.class.path",System.getProperty("java.class.path"));
            var log=Path.of(System.getProperty("spiritgate.logs.dir"),"scale-workload-child-"+delay+".log");
            var process=new ProcessBuilder(java,"-Djava.awt.headless=true","-Duser.home="+System.getProperty("user.home"),"-Dspiritgate.logs.dir="+System.getProperty("spiritgate.logs.dir"),"-cp",classpath,ScaleWorkloadMain.class.getName()).redirectError(log.toFile()).start();
            var io=Executors.newSingleThreadExecutor(r->{var t=new Thread(r,"scale-generator-measurement");t.setDaemon(true);return t;});
            try(var input=new BufferedReader(new InputStreamReader(process.getInputStream()));var output=new PrintWriter(process.getOutputStream(),true)){
                String ready=io.submit(input::readLine).get(5,TimeUnit.SECONDS);assertNotNull(ready,Files.readString(log));assertTrue(ready.startsWith("PORT "),ready);int port=Integer.parseInt(ready.substring(5));
                long started=System.nanoTime(),allocated=ScaleMetrics.allocated(),cpuBefore=cpu();var one=new ScaleTcpTest.Applied();var two=new ScaleTcpTest.Applied();
                try(var first=new ScaleTcpClient(port,new SessionCharacterSelection("Gerador um","aetheri","none","none"),one,ScaleTcpTest.EMPTY);
                        var second=new ScaleTcpClient(port,new SessionCharacterSelection("Gerador dois","aetheri","none","none"),two,ScaleTcpTest.EMPTY)){
                    first.receiptDelayMillis(delay);second.receiptDelayMillis(delay);
                    first.request(45,1L,4,"bow_long");second.request(45,1L,4,"bow_long");
                    first.request(46,2L,5,0,0L,0f,0f);second.request(46,2L,5,0,0L,0f,0f);
                    first.request(46,3L,3,0,0L,220f,300f);second.request(46,3L,3,0,0L,220f,300f);
                    var memory=io.submit(()->Map.of("serverRssBytes",rss(process.pid()),"generatorRssBytes",rss(ProcessHandle.current().pid())));
                    long until=System.nanoTime()+4_000_000_000L;while(System.nanoTime()<until){first.poll();second.poll();}
                    assertTrue(one.events.size()>=14);assertTrue(two.events.size()>=14);
                    output.println("SAMPLE");String sample=io.submit(input::readLine).get(3,TimeUnit.SECONDS);
                    long drainUntil=System.nanoTime()+2_000_000_000L;
                    while(number(sample,"backlogGlobalSequences")!=0&&System.nanoTime()<drainUntil){first.poll();second.poll();output.println("SAMPLE");sample=io.submit(input::readLine).get(3,TimeUnit.SECONDS);}
                    assertEquals(0,number(sample,"backlogGlobalSequences"));assertEquals(one.events.size()+two.events.size(),number(sample,"destinedEventsAcknowledged"));assertTrue(sample.contains("\"failure\":null"),sample);
                    assertTrue(number(sample,"eventReceipts")>0);assertEquals(2,number(sample,"liveObservations"));assertEquals(2,number(sample,"connections"));
                    var row=new LinkedHashMap<String,Object>();row.put("returnDelayMs",delay);row.put("generatorElapsedNs",System.nanoTime()-started);row.put("generatorAllocatedBytes",ScaleMetrics.allocationDelta(allocated));row.put("generatorCpuNs",Math.max(0,cpu()-cpuBefore));row.put("generatorBytesRead",first.bytesRead()+second.bytesRead());row.put("generatorBytesWritten",first.bytesWritten()+second.bytesWritten());row.put("generatorAppliedEvents",one.events.size()+two.events.size());row.putAll(memory.get(7,TimeUnit.SECONDS));
                    System.out.println("SCALE004B_METRICS {\"generator\":"+ScaleWorkloadMain.json(row)+",\"server\":"+sample+"}");
                }
                output.println("STOP");assertTrue(process.waitFor(5,TimeUnit.SECONDS));assertEquals(0,process.exitValue(),Files.readString(log));
            }finally{if(process.isAlive()){process.destroy();if(!process.waitFor(2,TimeUnit.SECONDS))process.destroyForcibly();}io.shutdownNow();assertTrue(io.awaitTermination(2,TimeUnit.SECONDS));}
        }
    }
}
