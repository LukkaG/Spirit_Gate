package com.projetok.multiplayer;

import java.lang.management.ManagementFactory;
import jdk.jfr.*;

/** Observação temporal exclusivamente diagnóstica, injetada em cópias B1.3/candidato. */
public final class PresentationTemporalProbe {
    private static final java.lang.management.ThreadMXBean THREADS=ManagementFactory.getThreadMXBean();
    private static final ThreadLocal<long[]> CPU=ThreadLocal.withInitial(()->new long[3]);
    private static final ThreadLocal<Capture> ACTIVE=new ThreadLocal<>();
    private static long cycle,count;
    private PresentationTemporalProbe() { }

    /** Avança a identidade do ciclo no mesmo owner que captura os participantes. */
    public static void cycle(){cycle++;}

    /** Amostra CPU antes da captura; indisponibilidade conserva -1. */
    public static void begin(){var event=new Capture();ACTIVE.set(event);
        event.jfrBeginBeforeNs=System.nanoTime();event.begin();event.jfrBeginAfterNs=System.nanoTime();var cpu=CPU.get();
        cpu[1]=System.nanoTime();
        cpu[0]=THREADS.isCurrentThreadCpuTimeSupported()&&THREADS.isThreadCpuTimeEnabled()?THREADS.getCurrentThreadCpuTime():-1;
        cpu[2]=System.nanoTime();}

    /** Emite no máximo 120000 eventos; overflow explícito impede interpretar ausência como zero. */
    public static void finish(int participant,long start,long end){
        long cpuEndBefore=System.nanoTime();long cpuEnd=CPU.get()[0]<0?-1:THREADS.getCurrentThreadCpuTime();long cpuEndAfter=System.nanoTime();
        var event=ACTIVE.get();event.end();ACTIVE.remove();
        if(++count>120000){if(count==120001){var overflow=new Overflow();overflow.commit();}return;}
        event.participant=participant;event.ownerCycle=cycle;
        event.startNs=start;event.endNs=end;event.cpuStartNs=CPU.get()[0];event.cpuEndNs=cpuEnd;
        event.cpuStartBeforeNs=CPU.get()[1];event.cpuStartAfterNs=CPU.get()[2];
        event.cpuEndBeforeNs=cpuEndBefore;event.cpuEndAfterNs=cpuEndAfter;event.commit();
    }

    @Name("spiritgate.Capture") @Label("Captura diagnóstica Spirit Gate") @StackTrace(false)
    static final class Capture extends Event {
        String instrumentVersion="capture-cpu-bracket-v2";
        int participant;long ownerCycle,startNs,endNs,cpuStartNs,cpuEndNs;
        long cpuStartBeforeNs,cpuStartAfterNs,cpuEndBeforeNs,cpuEndAfterNs;
        long jfrBeginBeforeNs,jfrBeginAfterNs;
    }
    @Name("spiritgate.CaptureOverflow") @StackTrace(false)
    static final class Overflow extends Event { }
}
