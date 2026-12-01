package com.projetok.rpg;

import java.util.*;

/** Stream finito exclusivo do laboratório SCALE; todas as operações pertencem ao owner, sem I/O. */
public final class ScaleEventStream implements AutoCloseable {
    public static final int SCHEMA=1, PAGE_EVENTS=24, PAGE_BYTES=4096, PAGE_HEADER_BYTES=80;
    public static final int EVENT_MAX_BYTES=160;
    /** Identidade não reutilizável entre autoridades, contextos e gerações de stream. */
    public record Identity(UUID authority,long context,long generation) {
        public Identity { Objects.requireNonNull(authority); if(context<1||generation<1)throw new IllegalArgumentException(); }
    }
    public enum Status { READY, GAP, STALE, CLOSED, IRRECOVERABLE }
    public enum Receipt { ACCEPTED, DUPLICATE, INVALID, STALE, GAP }
    public enum Kind { VISUAL, COMBAT, LIFECYCLE }
    public enum Failure { CAPTURE, IDENTITY, TERMINAL_SLOTS, TERMINAL_LEDGER, MANDATORY_GAP, DISCONNECT_DEBT }
    private final EnumMap<Failure,Long> failures=new EnumMap<>(Failure.class);
    private final Map<Consumer,LinkedHashSet<RpgSkillEngine.ExecutionIdentity>> terminalAcknowledged=new HashMap<>();
    private void fail(Failure reason){promotionBlocked=true;failures.merge(reason,1L,(a,b)->a==Long.MAX_VALUE?a:a+b);}
    /** Diagnóstico finito por causa, sem logs/I/O no owner; bloqueios nunca são apagados por ACK. */
    public Map<Failure,Long> failures(){requireOwner();return Map.copyOf(failures);}
    /** Registro imutável; payload conserva integralmente o fato original, sem agrupamento. */
    public record Entry(long sequence,long tick,int participant,long generation,Kind kind,Object payload,int bytes) {
        public boolean mandatory(){return kind!=Kind.VISUAL;}
    }
    /** Token inclui instância e geração do consumidor; nunca é identidade de autenticação. */
    public record Consumer(Identity stream,int participant,long generation,UUID nonce) { }
    /** GAP informa o intervalo perdido; não fornece snapshot como substituto do histórico. */
    public record Page(Status status,Identity stream,long after,long through,long lostFrom,long lostThrough,
                       int bytes,List<Entry> events) {
        public Page { events=List.copyOf(events); }
    }
    public static final long RECOVERY_NANOS=5_000_000_000L;
    public enum LossReason { HISTORY, DEADLINE, TERMINAL_BUDGET, DISCONNECT }
    /** Registro finito de obrigações encerradas como NÃO CUMPRIDAS; ack nunca é alterado. */
    public record Loss(Consumer consumer,LossReason reason,long acknowledged,long head,long lostFrom,long lostThrough,
                       long mandatoryLost,Set<RpgSkillEngine.ExecutionIdentity> terminals,
                       Set<RpgSkillEngine.ExecutionIdentity> announced) {
        public Loss { terminals=Set.copyOf(terminals);announced=Set.copyOf(announced); }
    }
    private final java.util.function.LongSupplier clock;
    private final ArrayDeque<Loss> losses=new ArrayDeque<>();
    private final Set<RpgSkillEngine.ExecutionIdentity> active=new HashSet<>();
    private final Map<RpgSkillEngine.ExecutionIdentity,String> activeRegions=new HashMap<>();
    private final Map<RpgSkillEngine.ExecutionIdentity,Long> activeFrontiers=new HashMap<>();
    private final Map<Long,String> eventRegions=new HashMap<>();
    private java.util.function.IntFunction<String> regionOf;
    private long lossCount;
    public int terminalBudget(){return Math.max(32,16+capacity);}
    public List<Loss> losses(){requireOwner();return List.copyOf(losses);}
    public long lossCount(){requireOwner();return lossCount;}
    /** Tokens ainda presentes para o owner encerrar somente as sessões afetadas. */
    public List<Consumer> irrecoverable(){
        requireOwner();expireRecoveries();return consumers.values().stream().filter(c->c.loss!=null).map(c->c.token).toList();
    }
    private static final class Cursor {
        final Consumer token; long ack,lostFrom,lostThrough,mandatoryLost,started,ceiling=Long.MAX_VALUE; String region; boolean recovering; Page flight; Loss loss;
        Cursor(Consumer token,long after){this.token=token;ack=after;}
    }
    private final Thread owner=Thread.currentThread();
    private final Identity identity;
    private final int capacity,retentionEvents,retentionBytes;
    private final ArrayDeque<Entry> retained=new ArrayDeque<>();
    private final Map<Integer,Long> generations=new HashMap<>();
    private final Map<Integer,Cursor> consumers=new HashMap<>();
    private final Map<RpgSkillEngine.ExecutionIdentity,RpgSkillEngine.ExecutionTransition> terminals=new LinkedHashMap<>();
    private final Map<Consumer,Set<RpgSkillEngine.ExecutionIdentity>> terminalDebt=new HashMap<>();
    private final Map<Consumer,Set<RpgSkillEngine.ExecutionIdentity>> terminalOffered=new HashMap<>();
    private final Map<Consumer,List<RpgSkillEngine.ExecutionTransition>> terminalFlights=new HashMap<>();
    private long sequence,evictedMandatoryThrough;
    private int bytes;
    private boolean closed,promotionBlocked;

    /** Orçamento experimental por contexto, independente de consumidores; não promete prazo de recuperação. */
    public ScaleEventStream(Identity identity,int capacity){
        this(identity,capacity,Math.max(512,256*capacity),Math.max(512,256*capacity)*EVENT_MAX_BYTES,System::nanoTime);
    }
    /** Permite limites menores em fixtures de saturação, sempre finitos e validados. */
    public ScaleEventStream(Identity identity,int capacity,int retentionEvents,int retentionBytes){
        this(identity,capacity,retentionEvents,retentionBytes,System::nanoTime);
    }
    /** Relógio monotônico injetado; o prazo de um episódio não renova por replay ou recibo parcial. */
    public ScaleEventStream(Identity identity,int capacity,int retentionEvents,int retentionBytes,java.util.function.LongSupplier clock){
        this.clock=Objects.requireNonNull(clock);
        if(capacity<2||capacity>50||retentionEvents<1||retentionEvents>12800
                ||retentionBytes<EVENT_MAX_BYTES||retentionBytes>2048000)throw new IllegalArgumentException();
        this.identity=Objects.requireNonNull(identity);this.capacity=capacity;
        this.retentionEvents=retentionEvents;this.retentionBytes=retentionBytes;
    }
    private void requireOwner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("Fora do owner SCALE");}
    public Identity identity(){return identity;}
    public long sequence(){requireOwner();return sequence;}
    public int retainedEvents(){requireOwner();return retained.size();}
    public int retainedBytes(){requireOwner();return bytes;}
    public int consumerCount(){requireOwner();return consumers.size();}
    /** Ocupação compartilhada real: reservas ativas e términos retidos, sem multiplicar dívidas por cliente. */
    public int occupiedTerminalSlots(){requireOwner();return active.size()+terminals.size();}
    public boolean promotionBlocked(){requireOwner();return promotionBlocked;}
    /** Roteamento regional somente no laboratório TCP; histórico e motor continuam compartilhados. */
    public void routeRegions(java.util.function.IntFunction<String> source){requireOwner();if(sequence!=0||!consumers.isEmpty()||regionOf!=null)throw new IllegalStateException();regionOf=Objects.requireNonNull(source);}
    private boolean eligible(Cursor c,String region){return c.region==null||Objects.equals(c.region,region);}
    private long head(Cursor c){return Math.min(sequence,c.ceiling);}
    private Set<RpgSkillEngine.ExecutionIdentity> announced(Cursor c){var result=new HashSet<RpgSkillEngine.ExecutionIdentity>();for(var e:active)if(eligible(c,activeRegions.get(e))&&(c.ceiling==Long.MAX_VALUE||activeFrontiers.getOrDefault(e,Long.MAX_VALUE)<=c.ceiling))result.add(e);return result;}
    /** Metadados não saem no wire de outro observador; exclusão será explicitada por NOT_DESTINED. */
    public boolean destined(Consumer token,Entry entry){requireOwner();var c=cursor(token);if(c==null||!eventRegions.containsKey(entry.sequence()))throw new IllegalArgumentException();return eligible(c,eventRegions.get(entry.sequence()));}
    public long activeFrontier(RpgSkillEngine.ExecutionIdentity execution){requireOwner();return activeFrontiers.getOrDefault(execution,0L);}
    public record Delivery(long acknowledged,long head,long first,int terminals,int announced,long remainingMillis,boolean sealed) { }
    /** Leitura diagnóstica do início absoluto da dívida, sem renovar ou expirar recuperação. */
    public long diagnosticRecoveryStart(Consumer token){requireOwner();var c=cursor(token);return c!=null&&c.recovering?c.started:0;}
    public Delivery delivery(Consumer token){requireOwner();expireRecoveries();var c=cursor(token);if(c==null)return null;
        long remaining=c.recovering?Math.max(0,RECOVERY_NANOS-(clock.getAsLong()-c.started)):RECOVERY_NANOS;
        return new Delivery(c.ack,head(c),first(),pendingTerminals(token),announced(c).size(),Math.min(5000,(remaining+999999)/1000000),c.ceiling!=Long.MAX_VALUE);}
    /** Sela apenas uma observação quitada, sem mudar o stream nem os demais cursores. */
    public boolean seal(Consumer token){requireOwner();expireRecoveries();var c=cursor(token);if(c==null||c.loss!=null)return false;if(c.ceiling!=Long.MAX_VALUE)return true;if(c.ack!=sequence||pendingTerminals(token)!=0||!announced(c).isEmpty())return false;c.ceiling=sequence;return true;}
    /** Vínculo da participação usado antes de qualquer cast; saída só ocorre depois do cancelamento. */
    public void bind(int participant,long generation){
        requireOwner();if(closed||participant<1||generation<1||generations.containsKey(participant)
                ||generations.size()>=capacity)throw new IllegalStateException("Vínculo SCALE inválido");
        generations.put(participant,generation);
    }
    /** Remove consumidor da geração somente após os cancelamentos capturados pelo chamador. */
    public void unbind(int participant){
        requireOwner();var cursor=consumers.get(participant);if(cursor!=null)disconnect(cursor.token);
        generations.remove(participant);
    }
    /** Captura anterior é janela visual legada; tamanho corresponde ao layout candidato. */
    public void visual(RpgSkillEngine.Event event){
        append(event.tick(),event.player(),Kind.VISUAL,event,54+utf(event.skill()));
    }
    /** Dano, morte e decisão de recompensa são conservadoramente obrigatórios. */
    public void combat(SharedRpgEncounter.Event event){append(event.tick(),event.player(),Kind.COMBAT,event,54);}
    /** Recibo deste fato nunca libera obrigação de ACK terminal no canal de lifecycle. */
    public void lifecycle(RpgSkillEngine.ExecutionTransition event){
        requireOwner();
        if(!identity.authority().equals(event.identity().authority())
                ||!Objects.equals(generations.get(event.identity().participant()),event.identity().generation())){
            fail(Failure.IDENTITY);return;
        }
        expireRecoveries();
        if(event.phase()==RpgSkillEngine.ExecutionPhase.ATIVA){
            // Reserva compartilhada antes de anunciar; consumidores com dívida liberam o espaço que retêm.
            if(!active.contains(event.identity())&&active.size()+terminals.size()>=terminalBudget()){
                for(var cursor:consumers.values())if(!terminalDebt.getOrDefault(cursor.token,Set.of()).isEmpty())
                    lose(cursor,LossReason.TERMINAL_BUDGET);
            }
            if(active.size()+terminals.size()>=terminalBudget())fail(Failure.TERMINAL_SLOTS);
            else {active.add(event.identity());activeRegions.put(event.identity(),event.region());}
        }else{
            active.remove(event.identity());
            activeRegions.remove(event.identity());activeFrontiers.remove(event.identity());
            for(var cursor:consumers.values())if(cursor.loss==null){
                if(cursor.ceiling!=Long.MAX_VALUE||!eligible(cursor,event.region()))continue;
                var debt=terminalDebt.computeIfAbsent(cursor.token,k->new HashSet<>());
                if(debt.size()>=terminalBudget())lose(cursor,LossReason.TERMINAL_BUDGET);
                else { debt.add(event.identity());startRecovery(cursor); }
            }
            if(terminalDebt.values().stream().anyMatch(d->d.contains(event.identity()))){
                if(terminals.size()+active.size()>=terminalBudget()){
                    // Sem reserva: captura sistêmica inválida, nunca atribuída a atraso individual.
                    fail(Failure.TERMINAL_SLOTS);
                }else terminals.put(event.identity(),event);
            }
        }
        append(event.sampleTick(),event.identity().participant(),Kind.LIFECYCLE,event,
                74+utf(event.region())+utf(event.domain()));
    }
    private static int utf(String value){return value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;}
    private void append(long tick,int participant,Kind kind,Object payload,int size){
        requireOwner();
        // Falha de observabilidade não impede dano/limpeza; diagnóstico bloqueia promoção permanentemente.
        Long generation=generations.get(participant);
        if(closed||generation==null||size>EVENT_MAX_BYTES||sequence==Long.MAX_VALUE){fail(Failure.CAPTURE);return;}
        var entry=new Entry(++sequence,tick,participant,generation,kind,payload,size);
        String region=payload instanceof RpgSkillEngine.ExecutionTransition e?e.region():regionOf==null?null:regionOf.apply(participant);
        eventRegions.put(entry.sequence(),region);
        if(payload instanceof RpgSkillEngine.ExecutionTransition e&&e.phase()==RpgSkillEngine.ExecutionPhase.ATIVA)activeFrontiers.put(e.identity(),entry.sequence());
        retained.addLast(entry);bytes+=size;
        for(var cursor:consumers.values())if(cursor.loss==null&&sequence<=cursor.ceiling)startRecovery(cursor);
        while(retained.size()>retentionEvents||bytes>retentionBytes){
            var old=retained.removeFirst();bytes-=old.bytes();String oldRegion=eventRegions.remove(old.sequence());
            if(old.mandatory())evictedMandatoryThrough=old.sequence();
            for(var cursor:consumers.values())if(cursor.loss==null&&cursor.ack<old.sequence()&&old.sequence()<=cursor.ceiling){
                if(cursor.lostFrom==0)cursor.lostFrom=cursor.ack+1;
                cursor.lostThrough=old.sequence();cursor.flight=null;
                if(old.mandatory()&&eligible(cursor,oldRegion))cursor.mandatoryLost++;
                lose(cursor,LossReason.HISTORY);
            }
        }
    }
    /** after é fronteira explícita de bootstrap, nunca avanço implícito após uma lacuna. */
    public Consumer subscribe(int participant,long generation,long after){
        return subscribeRegion(participant,generation,after,null);
    }
    /** A região fica imutável até a drenagem/selagem e criação de outro token de observação. */
    public Consumer subscribeRegion(int participant,long generation,long after,String region){
        requireOwner();
        if(region!=null&&(regionOf==null||after!=sequence||!Set.of("forest","village").contains(region)))throw new IllegalArgumentException();
        if(closed||!Objects.equals(generations.get(participant),generation)||after<0||after>sequence
                ||consumers.containsKey(participant)||consumers.size()>=capacity)throw new IllegalArgumentException();
        var token=new Consumer(identity,participant,generation,UUID.randomUUID());
        var cursor=new Cursor(token,after);cursor.region=region;consumers.put(participant,cursor);
        if(after<first()-1){cursor.lostFrom=after+1;cursor.lostThrough=first()-1;
            if(after<evictedMandatoryThrough)cursor.mandatoryLost=1;
            lose(cursor,LossReason.HISTORY);}
        else if(after<sequence)startRecovery(cursor);
        return token;
    }
    private long first(){return retained.isEmpty()?(sequence==Long.MAX_VALUE?Long.MAX_VALUE:sequence+1):retained.getFirst().sequence();}
    public long firstAvailable(){requireOwner();return first();}
    private Cursor cursor(Consumer token){
        if(token==null||!identity.equals(token.stream()))return null;
        var cursor=consumers.get(token.participant());return cursor!=null&&cursor.token.equals(token)?cursor:null;
    }
    /** Um lote em voo por consumidor; reenvio idêntico até recibo cumulativo da fronteira exata. */
    public Page page(Consumer token){
        requireOwner();expireRecoveries();var cursor=cursor(token);
        if(closed||cursor==null)return new Page(closed?Status.CLOSED:Status.STALE,identity,0,0,0,0,PAGE_HEADER_BYTES,List.of());
        if(cursor.loss!=null)return new Page(Status.IRRECOVERABLE,identity,cursor.ack,cursor.ack,
                cursor.lostFrom,cursor.lostThrough,PAGE_HEADER_BYTES,List.of());
        if(cursor.flight!=null)return cursor.flight;
        var list=new ArrayList<Entry>();int total=PAGE_HEADER_BYTES;long through=cursor.ack;
        for(var event:retained)if(event.sequence()>cursor.ack&&event.sequence()<=cursor.ceiling){
            if(list.size()==PAGE_EVENTS||total+event.bytes()>PAGE_BYTES)break;
            list.add(event);total+=event.bytes();through=event.sequence();
        }
        var result=new Page(Status.READY,identity,cursor.ack,through,0,0,total,list);
        if(!list.isEmpty())cursor.flight=result;return result;
    }
    /** Só confirma página realmente oferecida; saltos, contexto antigo e ACK terminal são independentes. */
    public Receipt receipt(Consumer token,long through){
        requireOwner();expireRecoveries();var cursor=cursor(token);
        if(closed||cursor==null)return Receipt.STALE;
        if(cursor.loss!=null)return Receipt.GAP;
        if(through>=0&&through<=cursor.ack)return Receipt.DUPLICATE;
        if(cursor.flight==null||through!=cursor.flight.through())return Receipt.INVALID;
        cursor.ack=through;cursor.flight=null;settle(cursor);return Receipt.ACCEPTED;
    }
    /** Lote independente de terminais: recibo de evento não modifica este ledger. */
    public List<RpgSkillEngine.ExecutionTransition> terminalPage(Consumer token){
        requireOwner();expireRecoveries();var cursor=cursor(token);
        if(closed||cursor==null||cursor.loss!=null)return List.of();
        var debt=terminalDebt.getOrDefault(token,Set.of());
        var flight=terminalFlights.get(token);if(flight!=null)return flight;
        var result=terminals.values().stream().filter(t->debt.contains(t.identity())).limit(PAGE_EVENTS).toList();
        var offered=terminalOffered.computeIfAbsent(token,k->new HashSet<>());
        result.forEach(t->offered.add(t.identity()));if(!result.isEmpty())terminalFlights.put(token,result);return result;
    }
    /** Confirma apenas terminal oferecido e versão exata; não avança cursor de eventos. */
    public Receipt terminalReceipt(Consumer token,RpgSkillEngine.ExecutionIdentity execution,int version){
        requireOwner();expireRecoveries();var cursor=cursor(token);
        if(closed||cursor==null)return Receipt.STALE;
        if(cursor.loss!=null)return Receipt.GAP;
        if(version==2&&terminalAcknowledged.getOrDefault(token,new LinkedHashSet<>()).contains(execution))return Receipt.DUPLICATE;
        var debt=terminalDebt.get(token);var offered=terminalOffered.get(token);var terminal=terminals.get(execution);
        if(version!=2||terminal==null||debt==null||offered==null||!offered.contains(execution))return Receipt.INVALID;
        if(!debt.remove(execution))return Receipt.DUPLICATE;
        offered.remove(execution);
        if(offered.isEmpty())terminalFlights.remove(token);
        var acknowledged=terminalAcknowledged.computeIfAbsent(token,k->new LinkedHashSet<>());
        acknowledged.add(execution);if(acknowledged.size()>terminalBudget())acknowledged.remove(acknowledged.iterator().next());
        if(terminalDebt.values().stream().noneMatch(d->d.contains(execution)))terminals.remove(execution);
        settle(cursor);return Receipt.ACCEPTED;
    }
    public int pendingTerminals(Consumer token){requireOwner();return terminalDebt.getOrDefault(token,Set.of()).size();}
    /** Replay usa o mesmo cursor; perda encerra obrigações como não cumpridas, sem avançar ACK. */
    public Page recover(Consumer token){return page(token);}
    /** Desconexão não certifica entrega de fatos pendentes; um novo consumidor recebe novo token. */
    public void disconnect(Consumer token){
        requireOwner();var cursor=cursor(token);if(cursor==null)return;
        if(cursor.loss==null&&(cursor.ack<head(cursor)||!terminalDebt.getOrDefault(token,Set.of()).isEmpty()||!announced(cursor).isEmpty()))
            lose(cursor,LossReason.DISCONNECT);
        consumers.remove(token.participant());
        // Dívida encerrada fica não cumprida no registro finito; liberar referências não equivale a ACK.
        terminalDebt.remove(token);terminalOffered.remove(token);terminalAcknowledged.remove(token);terminalFlights.remove(token);
        terminals.keySet().removeIf(execution->terminalDebt.values().stream().noneMatch(d->d.contains(execution)));
    }
    private void startRecovery(Cursor cursor){
        if(!cursor.recovering){cursor.started=clock.getAsLong();cursor.recovering=true;}
    }
    private void settle(Cursor cursor){
        if(cursor.ack==head(cursor)&&terminalDebt.getOrDefault(cursor.token,Set.of()).isEmpty())cursor.recovering=false;
    }
    /** Inspeção pelo owner, inclusive sem tráfego do consumidor; prazo absoluto e relógio monotônico. */
    public void expireRecoveries(){
        requireOwner();long now=clock.getAsLong();
        for(var cursor:consumers.values())if(cursor.loss==null&&cursor.recovering&&now-cursor.started>=RECOVERY_NANOS)
            lose(cursor,LossReason.DEADLINE);
    }
    private void lose(Cursor cursor,LossReason reason){
        if(cursor.loss!=null)return;
        cursor.loss=new Loss(cursor.token,reason,cursor.ack,head(cursor),cursor.lostFrom,cursor.lostThrough,
                cursor.mandatoryLost,terminalDebt.getOrDefault(cursor.token,Set.of()),announced(cursor));
        if(losses.size()==capacity)losses.removeFirst();losses.addLast(cursor.loss);
        if(lossCount<Long.MAX_VALUE)lossCount++;
        cursor.flight=null;terminalDebt.remove(cursor.token);terminalOffered.remove(cursor.token);terminalAcknowledged.remove(cursor.token);terminalFlights.remove(cursor.token);
        terminals.keySet().removeIf(execution->terminalDebt.values().stream().noneMatch(d->d.contains(execution)));
    }
    /** Shutdown libera referências depois de registrar obrigações pendentes como não cumpridas. */
    @Override public void close(){
        requireOwner();if(closed)return;
        for(var cursor:List.copyOf(consumers.values()))disconnect(cursor.token);
        closed=true;retained.clear();bytes=0;generations.clear();terminals.clear();terminalDebt.clear();terminalOffered.clear();terminalAcknowledged.clear();terminalFlights.clear();active.clear();eventRegions.clear();activeRegions.clear();activeFrontiers.clear();
    }
}
