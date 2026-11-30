package com.projetok.multiplayer;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.LongSupplier;

/** Escalonador de laboratório, explicitamente sem integração ao loop TCP legado. */
final class ScaleCommandMailbox implements AutoCloseable {
    record Token(UUID source,int participant,long generation){}
    enum Offer { ACCEPTED, FULL, STALE, CLOSED }
    record Dispatch(int applied,long maximumAgeNanos){}
    private record Entry(long queuedAt,Runnable action){}
    private static final class Mailbox {
        final Token token;final ArrayDeque<Entry> entries=new ArrayDeque<>();
        Mailbox(Token token){this.token=token;}
    }
    private final Thread owner=Thread.currentThread();
    private final UUID source=UUID.randomUUID();
    private final ScaleLaboratoryLimits limits;
    private final LongSupplier clock;
    private final Map<Integer,Mailbox> mailboxes=new LinkedHashMap<>();
    private long generation;
    private int cursor;
    private boolean closed;

    ScaleCommandMailbox(ScaleLaboratoryLimits limits,LongSupplier clock){
        this.limits=Objects.requireNonNull(limits);this.clock=Objects.requireNonNull(clock);
    }
    private void requireOwner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("Fora do owner da mailbox");}

    /** Geração é local ao escalonador e evita comandos de um token removido na reentrada. */
    synchronized Token register(int participant){
        requireOwner();if(closed||participant<1||mailboxes.containsKey(participant)
                ||mailboxes.size()>=limits.sessions())throw new IllegalStateException("Sessão não registrável");
        var token=new Token(source,participant,Math.incrementExact(generation));generation=token.generation();
        mailboxes.put(participant,new Mailbox(token));return token;
    }

    /** Reader pode ofertar; nunca aplica comando nem altera mundo. FULL não remove itens aceitos. */
    synchronized Offer offer(Token token,Runnable action){
        Objects.requireNonNull(action);
        if(closed)return Offer.CLOSED;
        var box=token==null?null:mailboxes.get(token.participant());
        if(box==null||!box.token.equals(token))return Offer.STALE;
        if(box.entries.size()>=limits.mailboxEntries())return Offer.FULL;
        box.entries.addLast(new Entry(clock.getAsLong(),action));return Offer.ACCEPTED;
    }

    /** Remove só o token atual; saída antiga não atinge uma sessão que reutilizou o número. */
    synchronized void remove(Token token){
        requireOwner();var box=mailboxes.get(token.participant());
        if(box!=null&&box.token.equals(token))mailboxes.remove(token.participant());
    }

    /** Visita cada sessão uma vez/ciclo, alterna o primeiro e preserva FIFO de até quatro comandos. */
    Dispatch drainTick(){
        requireOwner();
        ArrayList<Token> order;
        synchronized(this){
            if(closed||mailboxes.isEmpty())return new Dispatch(0,0);
            var tokens=mailboxes.values().stream().map(b->b.token).toList();
            int start=cursor%tokens.size();cursor=(start+1)%tokens.size();order=new ArrayList<>();
            for(int i=0;i<tokens.size();i++)order.add(tokens.get((start+i)%tokens.size()));
        }
        int applied=0;long age=0;
        for(var token:order)for(int i=0;i<limits.commandsPerTick();i++){
            Entry entry;
            synchronized(this){
                var box=mailboxes.get(token.participant());
                if(closed||box==null||!box.token.equals(token))break;
                entry=box.entries.pollFirst();
            }
            if(entry==null)break;
            age=Math.max(age,clock.getAsLong()-entry.queuedAt());entry.action().run();applied++;
        }
        return new Dispatch(applied,age);
    }

    synchronized int pending(){return mailboxes.values().stream().mapToInt(b->b.entries.size()).sum();}
    /** Contexto encerrado não transfere closures à próxima observação da mesma participação. */
    synchronized void discard(Token token){requireOwner();var box=mailboxes.get(token.participant());if(box!=null&&box.token.equals(token))box.entries.clear();}
    /** Teardown pertence ao owner; novas ofertas são recusadas e closures deixam de ser retidas. */
    @Override public synchronized void close(){requireOwner();closed=true;mailboxes.clear();}
}
