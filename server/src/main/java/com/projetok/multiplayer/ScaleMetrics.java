package com.projetok.multiplayer;

import java.lang.management.*;
import java.util.*;
import java.util.concurrent.atomic.*;

/** Contadores preliminares finitos do laboratório; nenhuma escrita em arquivo ou rede no owner. */
public final class ScaleMetrics {
    private static final class Timer {
        final LongAdder count=new LongAdder(),total=new LongAdder();final AtomicLong maximum=new AtomicLong();
        void add(long nanos){count.increment();total.add(nanos);maximum.accumulateAndGet(nanos,Math::max);}
        Map<String,Long> snapshot(){return Map.of("count",count.sum(),"totalNs",total.sum(),"maxNs",maximum.get());}
    }
    private final Map<String,Timer> timers=new LinkedHashMap<>();
    final LongAdder bytes=new LongAdder(),eventReceipts=new LongAdder(),eventsApplied=new LongAdder(),excludedSequences=new LongAdder(),terminalReceipts=new LongAdder(),stale=new LongAdder(),ownerAllocated=new LongAdder(),writerAllocated=new LongAdder();
    final LongAdder writeTimeouts=new LongAdder(),negotiationTimeouts=new LongAdder(),bootstrapTimeouts=new LongAdder();
    final AtomicLong peakBacklog=new AtomicLong(),peakLedger=new AtomicLong();
    final AtomicLong peakSharedLedger=new AtomicLong();
    volatile long backlog,ledger,retained,connections,observations,negotiations,sharedLedger;
    public ScaleMetrics(){for(String name:List.of("owner","schedulerLag","capture","pageSearch","pageBuild","codec","write","rtt","eventReceiptLatency"))timers.put(name,new Timer());}
    void time(String name,long nanos){timers.get(name).add(Math.max(0,nanos));}
    long count(String name){return timers.get(name).count.sum();}
    static long allocated(){var bean=ManagementFactory.getThreadMXBean();return bean instanceof com.sun.management.ThreadMXBean extended&&extended.isThreadAllocatedMemorySupported()&&extended.isThreadAllocatedMemoryEnabled()?extended.getThreadAllocatedBytes(Thread.currentThread().getId()):-1;}
    static long allocationDelta(long before){long after=allocated();return before<0||after<0?0:Math.max(0,after-before);}
    /** JMX é consultado por quem pede a medição, sem acrescentar trabalho de diagnóstico a cada tick. */
    public Map<String,Object> snapshot(){
        var result=new LinkedHashMap<String,Object>();for(var entry:timers.entrySet())result.put(entry.getKey(),entry.getValue().snapshot());
        result.put("bytesWrittenToSocket",bytes.sum());result.put("eventReceipts",eventReceipts.sum());result.put("destinedEventsAcknowledged",eventsApplied.sum());result.put("notDestinedSequencesAcknowledged",excludedSequences.sum());result.put("terminalReceipts",terminalReceipts.sum());result.put("staleFrames",stale.sum());
        result.put("ownerAllocatedBytes",ownerAllocated.sum());result.put("writerAllocatedBytes",writerAllocated.sum());result.put("allocationMeasurementAvailable",allocated()>=0);
        result.put("backlogGlobalSequences",backlog);result.put("terminalDebt",ledger);result.put("retainedEvents",retained);result.put("connections",connections);
        result.put("peakBacklogGlobalSequences",peakBacklog.get());result.put("peakTerminalDebt",peakLedger.get());result.put("liveObservations",observations);result.put("negotiations",negotiations);
        result.put("sharedLedgerSlots",sharedLedger);result.put("peakSharedLedgerSlots",peakSharedLedger.get());
        result.put("writeTimeouts",writeTimeouts.sum());result.put("negotiationTimeouts",negotiationTimeouts.sum());result.put("bootstrapTimeouts",bootstrapTimeouts.sum());
        var memory=ManagementFactory.getMemoryMXBean();result.put("heapUsedBytes",memory.getHeapMemoryUsage().getUsed());result.put("heapCommittedBytes",memory.getHeapMemoryUsage().getCommitted());
        long collections=0,millis=0;for(var gc:ManagementFactory.getGarbageCollectorMXBeans()){if(gc.getCollectionCount()>=0)collections+=gc.getCollectionCount();if(gc.getCollectionTime()>=0)millis+=gc.getCollectionTime();}result.put("gcCollectionsProcess",collections);result.put("gcMillisProcess",millis);
        return Collections.unmodifiableMap(result);
    }
}
