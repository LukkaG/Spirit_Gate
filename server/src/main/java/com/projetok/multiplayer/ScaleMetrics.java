package com.projetok.multiplayer;

import java.lang.management.*;
import java.util.*;
import java.util.concurrent.atomic.*;

/** Contadores preliminares finitos do laboratório; nenhuma escrita em arquivo ou rede no owner. */
public final class ScaleMetrics {
    private static final boolean ALIGNED=Boolean.getBoolean("spiritgate.scale.alignedHistogram");
    private static final class Timer {
        final LongAdder count=new LongAdder(),total=new LongAdder();final AtomicLong maximum=new AtomicLong();
        // Faixas logarítmicas com quatro subdivis?es por pot?ncia de dois, em ns.
        final AtomicLongArray buckets=new AtomicLongArray(ALIGNED?253:256);
        void add(long nanos){
            int exponent=63-Long.numberOfLeadingZeros(Math.max(1,nanos));
            int subdivision=(int)(nanos>>>Math.max(0,exponent-2))&3;
            buckets.incrementAndGet(ALIGNED?ScaleBoundaryHistogram.bucket(nanos):4*exponent+subdivision);
            count.increment();total.add(nanos);maximum.accumulateAndGet(nanos,Math::max);
        }
        Map<String,Object> snapshot(){var histogram=new ArrayList<Long>(buckets.length());
            for(int i=0;i<buckets.length();i++)histogram.add(buckets.get(i));
            if(ALIGNED)return Map.of("count",count.sum(),"totalNs",total.sum(),"maxNs",maximum.get(),"histogram",histogram,
                    "format",ScaleBoundaryHistogram.FORMAT,"edges",ScaleBoundaryHistogram.EDGES);
            return Map.of("count",count.sum(),"totalNs",total.sum(),"maxNs",maximum.get(),"histogram",histogram);}
    }
    private final Map<String,Timer> timers=new LinkedHashMap<>();
    final LongAdder bytes=new LongAdder(),eventReceipts=new LongAdder(),eventsApplied=new LongAdder(),excludedSequences=new LongAdder(),terminalReceipts=new LongAdder(),stale=new LongAdder(),ownerAllocated=new LongAdder(),writerAllocated=new LongAdder();
    final LongAdder writeTimeouts=new LongAdder(),negotiationTimeouts=new LongAdder(),bootstrapTimeouts=new LongAdder();
    final AtomicLong peakBacklog=new AtomicLong(),peakLedger=new AtomicLong();
    final AtomicLong peakPlayers=new AtomicLong();
    final AtomicLong peakSharedLedger=new AtomicLong();
    final LongAdder offered=new LongAdder(),enqueued=new LongAdder(),visited=new LongAdder(),accepted=new LongAdder(),losses=new LongAdder();
    final LongAdder bytesRead=new LongAdder();
    private final Map<String,LongAdder> reasons=Map.of("HISTORY",new LongAdder(),"DEADLINE",new LongAdder(),
            "TERMINAL_BUDGET",new LongAdder(),"DISCONNECT",new LongAdder());
    private record SlowTick(long cycle,long sinceStartNs,long ownerNs,long lagNs) { }
    private final long started=System.nanoTime();
    private final long startedEpochMillis=System.currentTimeMillis();
    private final AtomicReferenceArray<SlowTick> recentSlowTicks=new AtomicReferenceArray<>(16);
    private long slowCount;
    private volatile long slowTicks;
    volatile long produced,lagStreaksOverTick;
    private final AtomicReferenceArray<Map<String,Object>> deliveryTrace=new AtomicReferenceArray<>(256);
    private volatile long deliverySequence;
    private final boolean tracePages=Boolean.getBoolean("spiritgate.scale.tracePages");
    final LongAdder eventDestinations=new LongAdder(),eventReoffers=new LongAdder();
    final LongAdder terminalDestinations=new LongAdder(),terminalReoffers=new LongAdder();
    final LongAdder unfulfilledTerminals=new LongAdder(),unfulfilledAnnouncements=new LongAdder();

    /** Identifica oferta e recibo no mesmo contexto, sem I/O e com reten??o fixa. */
    void delivery(String kind,ScaleProtocol.Identity context,int destination,Object key){
        if(!tracePages&&!kind.equals("terminal-unfulfilled"))return;
        long sequence=deliverySequence+1;
        deliveryTrace.set((int)((sequence-1)%deliveryTrace.length()),Map.of("sequence",sequence,
                "kind",kind,"authority",context.authority().toString(),"context",context.context(),
                "generation",context.generation(),"destination",destination,"key",key));
        deliverySequence=sequence;
    }


    /** Conserva somente os 16 picos mais recentes, com relógio monotônico do servidor. */
    void slowTick(long cycle,long owner,long lag){
        recentSlowTicks.set((int)(slowCount%recentSlowTicks.length()),
                new SlowTick(cycle,System.nanoTime()-started,owner,lag));
        slowTicks=++slowCount;
    }

    void lossReason(String reason){reasons.get(reason).increment();}
    volatile long backlog,ledger,retained,connections,observations,negotiations,sharedLedger;
    public ScaleMetrics(){for(String name:List.of("owner","schedulerLag","capture","captureSeat0","captureSeat1","captureSum",
            "pageSearch","pageBuild","codec","codecSeat0","codecSeat1","write","rtt","rttVariation","eventReceiptLatency"))timers.put(name,new Timer());}
    void time(String name,long nanos){timers.get(name).add(Math.max(0,nanos));}
    long count(String name){return timers.get(name).count.sum();}
    static long allocated(){var bean=ManagementFactory.getThreadMXBean();return bean instanceof com.sun.management.ThreadMXBean extended&&extended.isThreadAllocatedMemorySupported()&&extended.isThreadAllocatedMemoryEnabled()?extended.getThreadAllocatedBytes(Thread.currentThread().getId()):-1;}
    static long allocationDelta(long before){long after=allocated();return before<0||after<0?0:Math.max(0,after-before);}
    /** JMX é consultado por quem pede a medição, sem acrescentar trabalho de diagnóstico a cada tick. */
    public Map<String,Object> snapshot(){
        var result=new LinkedHashMap<String,Object>();for(var entry:timers.entrySet())result.put(entry.getKey(),entry.getValue().snapshot());
        result.put("bytesReadFromSocketFrames",bytesRead.sum());
        result.put("slowTicks",slowTicks);
        result.put("lagStreaksOverTick",lagStreaksOverTick);
        result.put("metricsStartedEpochMillis",startedEpochMillis);
        result.put("eventDestinationsOffered",eventDestinations.sum());
        result.put("eventDestinationsReoffered",eventReoffers.sum());
        result.put("terminalDestinationsOffered",terminalDestinations.sum());
        result.put("terminalDestinationsReoffered",terminalReoffers.sum());
        result.put("terminalObligationsUnfulfilled",unfulfilledTerminals.sum());
        result.put("announcedExecutionsUnfulfilled",unfulfilledAnnouncements.sum());
        result.put("deliveryTraceSequence",deliverySequence);
        var delivery=new ArrayList<Map<String,Object>>();
        for(int i=0;i<deliveryTrace.length();i++){
            var entry=deliveryTrace.get(i);
            if(entry!=null)delivery.add(entry);
        }
        delivery.sort(Comparator.comparingLong(entry->(Long)entry.get("sequence")));
        result.put("deliveryTrace",delivery);
        var recent=new ArrayList<Map<String,Long>>();
        for(int i=0;i<recentSlowTicks.length();i++){
            var tick=recentSlowTicks.get(i);
            if(tick!=null)recent.add(Map.of("cycle",tick.cycle(),"sinceStartNs",tick.sinceStartNs(),
                    "ownerNs",tick.ownerNs(),"lagNs",tick.lagNs()));
        }
        result.put("recentSlowTicks",recent);
        var lossesByReason=new TreeMap<String,Long>();
        reasons.forEach((reason,total)->lossesByReason.put(reason,total.sum()));
        result.put("lossesByReason",lossesByReason);
        result.put("bytesWrittenToSocket",bytes.sum());result.put("eventReceipts",eventReceipts.sum());result.put("destinedEventsAcknowledged",eventsApplied.sum());result.put("notDestinedSequencesAcknowledged",excludedSequences.sum());result.put("terminalReceipts",terminalReceipts.sum());result.put("staleFrames",stale.sum());
        result.put("ownerAllocatedBytes",ownerAllocated.sum());result.put("writerAllocatedBytes",writerAllocated.sum());result.put("allocationMeasurementAvailable",allocated()>=0);
        result.put("backlogGlobalSequences",backlog);result.put("terminalDebt",ledger);result.put("retainedEvents",retained);result.put("connections",connections);
        result.put("peakBacklogGlobalSequences",peakBacklog.get());result.put("peakTerminalDebt",peakLedger.get());result.put("liveObservations",observations);result.put("negotiations",negotiations);
        result.put("sharedLedgerSlots",sharedLedger);result.put("peakSharedLedgerSlots",peakSharedLedger.get());
        result.put("commandsOffered",offered.sum());result.put("commandsEnqueued",enqueued.sum());
        result.put("commandsVisited",visited.sum());result.put("commandsAccepted",accepted.sum());
        result.put("eventsProduced",produced);result.put("peakPlayers",peakPlayers.get());result.put("observationsLost",losses.sum());
        result.put("writeTimeouts",writeTimeouts.sum());result.put("negotiationTimeouts",negotiationTimeouts.sum());result.put("bootstrapTimeouts",bootstrapTimeouts.sum());
        var memory=ManagementFactory.getMemoryMXBean();result.put("heapUsedBytes",memory.getHeapMemoryUsage().getUsed());result.put("heapCommittedBytes",memory.getHeapMemoryUsage().getCommitted());
        long collections=0,millis=0;for(var gc:ManagementFactory.getGarbageCollectorMXBeans()){if(gc.getCollectionCount()>=0)collections+=gc.getCollectionCount();if(gc.getCollectionTime()>=0)millis+=gc.getCollectionTime();}result.put("gcCollectionsProcess",collections);result.put("gcMillisProcess",millis);
        return Collections.unmodifiableMap(result);
    }
}
