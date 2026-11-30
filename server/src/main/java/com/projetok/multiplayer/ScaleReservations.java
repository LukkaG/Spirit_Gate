package com.projetok.multiplayer;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.function.LongSupplier;

/** Orçamento experimental isolado, sem listener e sem acesso ao transporte legado. */
final class ScaleReservations implements AutoCloseable {
    private final ScaleLaboratoryLimits limits;
    private final Semaphore sockets,negotiations,sessions;
    private final Set<Lease> leases=new HashSet<>();
    private final LongSupplier clock;
    private boolean closed;

    /** Relógio monotônico injetável permite provar prazo absoluto sem sleeps. */
    ScaleReservations(ScaleLaboratoryLimits limits,LongSupplier clock){
        this.limits=Objects.requireNonNull(limits);this.clock=Objects.requireNonNull(clock);
        sockets=new Semaphore(limits.sockets());negotiations=new Semaphore(limits.negotiations());
        sessions=new Semaphore(limits.sessions());
    }

    /** Reserva socket e negociação juntos; toda recusa devolve aquisição parcial. */
    synchronized Lease acquire(){
        if(closed||!sockets.tryAcquire())return null;
        if(!negotiations.tryAcquire()){sockets.release();return null;}
        var lease=new Lease(clock.getAsLong());leases.add(lease);return lease;
    }

    record Usage(int sockets,int negotiations,int sessions){}
    /** Cópia coerente das três dimensões, sem expor os semáforos. */
    synchronized Usage usage(){return new Usage(limits.sockets()-sockets.availablePermits(),
            limits.negotiations()-negotiations.availablePermits(),limits.sessions()-sessions.availablePermits());}
    /** Tokens de outro laboratório não podem transferir capacidade entre instâncias. */
    synchronized boolean owns(Lease lease){return leases.contains(lease);}

    /** Expira somente negociações; conteúdo/ACK não passam a determinar lifecycle por consequência. */
    synchronized void expireNegotiations(){
        long now=clock.getAsLong();
        for(var lease:List.copyOf(leases))if(lease.phase==Phase.NEGOTIATING
                &&now-lease.started>=limits.negotiationNanos())lease.release();
        for(var lease:List.copyOf(leases))if(lease.contextNegotiating&&now-lease.contextStarted>=limits.negotiationNanos())lease.release();
    }

    /** Impede novas aquisições e devolve todas as reservas, inclusive as admitidas. */
    @Override public synchronized void close(){
        if(closed)return;closed=true;for(var lease:List.copyOf(leases))lease.release();
    }

    /** Token local por conexão; não equivale a conta, personagem ou identidade wire. */
    final class Lease implements AutoCloseable {
        private final long started;
        private Phase phase=Phase.NEGOTIATING;
        private boolean contextNegotiating;
        private long contextStarted;
        private Lease(long started){this.started=started;}
        boolean negotiating(){synchronized(ScaleReservations.this){return phase==Phase.NEGOTIATING;}}
        boolean admitted(){synchronized(ScaleReservations.this){return phase==Phase.ADMITTED;}}
        /** Reusa a sessão, mas reserva o mesmo orçamento finito de negociação para a próxima observação. */
        boolean beginContext(){synchronized(ScaleReservations.this){if(closed||phase!=Phase.ADMITTED||contextNegotiating||!negotiations.tryAcquire())return false;contextNegotiating=true;contextStarted=clock.getAsLong();return true;}}
        boolean acceptContext(){synchronized(ScaleReservations.this){if(!contextNegotiating||phase!=Phase.ADMITTED)return false;if(clock.getAsLong()-contextStarted>=limits.negotiationNanos()){release();return false;}contextNegotiating=false;negotiations.release();return true;}}

        /** Troca a reserva de negociação pela de sessão sob o mesmo monitor do encerramento. */
        boolean admit(){synchronized(ScaleReservations.this){
            if(phase!=Phase.NEGOTIATING||closed)return false;
            if(clock.getAsLong()-started>=limits.negotiationNanos()){release();return false;}
            if(!sessions.tryAcquire())return false;
            negotiations.release();phase=Phase.ADMITTED;return true;
        }}

        /** A fase determina qual orçamento deve ser devolvido, exatamente uma vez. */
        private void release(){
            if(phase==Phase.CLOSED)return;
            if(contextNegotiating){contextNegotiating=false;negotiations.release();}
            if(phase==Phase.NEGOTIATING)negotiations.release();else sessions.release();
            sockets.release();phase=Phase.CLOSED;leases.remove(this);
        }
        @Override public void close(){synchronized(ScaleReservations.this){release();}}
    }
    private enum Phase { NEGOTIATING, ADMITTED, CLOSED }
}
