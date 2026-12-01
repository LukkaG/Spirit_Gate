package com.projetok.multiplayer;

import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import com.projetok.studio.*;

/** Cliente SCALE headless real; a thread chamadora lê, aplica e só então envia cada recibo independente. */
public final class ScaleTcpClient implements AutoCloseable {
    private final Socket socket;
    private final InputStream input;
    private final OutputStream output;
    private final ScaleConsumer.Application application;
    private final AssetCatalog.Result catalog;
    private ContextOfferHook beforeContextAccept=()->{};
    private ScaleProtocol.Contract contract;
    private ScaleProtocol.Destination destination;
    private ScaleConsumer consumer;
    private LiveRevision revision;
    private byte[] transfer;
    private int received;
    private long transaction,bootstrapDeadline;
    private boolean resumed,eventReceipts=true,terminalReceipts=true;
    private boolean discardEventPages;
    private boolean discardPresentation;
    private long bytesRead,bytesWritten;
    private int idleMillis=2000;
    private long receiptDelay,receiptDue,pongDue;
    private ScaleProtocol.Control delayedReceipt,delayedPong;
    private final ArrayDeque<Map<String,Object>> deliveryTrace=Boolean.getBoolean("spiritgate.scale.tracePages")
            ?new ArrayDeque<>():null;
    private long deliverySequence;

    /** Espelha as chaves do servidor para correlacionar os dois processos de diagn?stico. */
    List<Map<String,Object>> deliveryTrace(){return deliveryTrace==null?List.of():List.copyOf(deliveryTrace);}

    private void traceDelivery(String kind,Object key){
        if(deliveryTrace==null)return;
        if(deliveryTrace.size()==256)deliveryTrace.removeFirst();
        var identity=contract.identity();
        deliveryTrace.addLast(Map.of("sequence",++deliverySequence,"kind",kind,
                "authority",identity.authority().toString(),"context",identity.context(),
                "generation",identity.generation(),"destination",destination.participant(),"key",key));
    }

    private void sendReply(ScaleProtocol.Control reply)throws IOException {
        sendRaw(ScaleProtocol.encode(reply,contract));
        if(deliveryTrace==null)return;
        if(reply.opcode()==37)traceDelivery("event-receipt-sent",reply.fields().get(0));
        if(reply.opcode()==40)traceDelivery("terminal-receipt-sent",reply.fields().subList(0,3));
    }

    /** Conecta exclusivamente a loopback; nenhum catálogo é instalado ou carregado como imagem. */
    public ScaleTcpClient(int port,SessionCharacterSelection selection,ScaleConsumer.Application application,AssetCatalog.Result catalog)throws Exception {
        this.application=Objects.requireNonNull(application);this.catalog=Objects.requireNonNull(catalog);socket=new Socket();
        try{
            socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(),port),2000);socket.setTcpNoDelay(true);socket.setSoTimeout(2000);
            input=new FilterInputStream(socket.getInputStream()){
                private void deadline()throws IOException {long left=!resumed&&bootstrapDeadline!=0?bootstrapDeadline-System.nanoTime():2_000_000_000L;check(left>0);socket.setSoTimeout((int)Math.max(1,Math.min(idleMillis,(left+999999)/1000000)));}
                @Override public int read()throws IOException{deadline();return in.read();}
                @Override public int read(byte[] bytes,int offset,int length)throws IOException{deadline();return in.read(bytes,offset,length);}
            };output=socket.getOutputStream();
            sendRaw(ScaleProtocol.encode(new ScaleProtocol.Control(47,null,null,List.of(9,selection.name(),selection.race(),selection.cosmetics().hair(),selection.cosmetics().clothing())),null));
            offer(readRaw());while(!resumed)pump();
        }catch(Exception bad){socket.close();throw bad;}
    }
    /** Gancho de teste que pode reter o ACCEPT sem bloquear servidor ou outro cliente. */
    @FunctionalInterface
    interface ContextOfferHook { void run() throws Exception; }

    void beforeContextAccept(ContextOfferHook hook){beforeContextAccept=Objects.requireNonNull(hook);}

    private static void check(boolean valid)throws IOException {if(!valid)throw new IOException("Cliente SCALE inválido");}
    private void sendRaw(byte[] body)throws IOException {ScaleProtocol.writeFrame(output,body);bytesWritten+=body.length+4;}
    private byte[] readRaw()throws IOException {
        if(!resumed&&bootstrapDeadline!=0){long left=bootstrapDeadline-System.nanoTime();check(left>0);socket.setSoTimeout((int)Math.max(1,Math.min(2000,(left+999999)/1000000)));}
        byte[] body=ScaleProtocol.readFrame(input);bytesRead+=body.length+4;return body;
    }
    /** Rejeita revisão/digest permissivos e descarta integralmente a observação anterior antes do bootstrap. */
    private void offer(byte[] body)throws Exception {
        var next=ScaleProtocol.decodeOffer(body);
        check(next.capacity()==2);
        if(contract!=null)check(next.identity().authority().equals(contract.identity().authority())&&next.identity().context()>contract.identity().context()
                &&next.identity().generation()==contract.identity().generation()+1&&Arrays.equals(next.hash(),contract.hash()));
        if(contract!=null)beforeContextAccept.run();
        if(consumer!=null)consumer.close();consumer=null;delayedReceipt=null;delayedPong=null;contract=next;resumed=false;transfer=null;received=0;bootstrapDeadline=System.nanoTime()+2_000_000_000L;
        sendRaw(ScaleProtocol.encode(new ScaleProtocol.Control(33,contract.identity(),null,List.of(ScaleProtocol.digest(body))),contract));
    }
    private ScaleProtocol.Control message(int opcode,Object...fields){return new ScaleProtocol.Control(opcode,contract.identity(),destination,Arrays.asList(fields));}
    /** Lê um frame; integração gráfica futura deve preservar a conclusão síncrona dos callbacks. */
    public void pump()throws Exception {
        flushReceipts(false);
        handle(readRaw());
    }
    /** Poll ocioso limitado; após o primeiro byte, timeout nunca reinicia um frame parcial. */
    public boolean poll()throws Exception {
        flushReceipts(false);
        if(consumer!=null)consumer.checkDeadline();int first;idleMillis=20;
        try{first=input.read();}catch(SocketTimeoutException idle){return false;}finally{idleMillis=2000;}
        if(first<0)throw new EOFException();byte[] body=ScaleProtocol.readFrame(new SequenceInputStream(new ByteArrayInputStream(new byte[]{(byte)first}),input));bytesRead+=body.length+4;handle(body);return true;
    }
    /** Materializa conteúdo limitado, depois encaminha somente frames do contexto atual ao consumidor. */
    private void handle(byte[] body)throws Exception {
        int opcode=body[1]&255;
        if(opcode==32){offer(body);return;}
        if(opcode==48){
            var welcome=ScaleProtocol.decodeControl(body,contract,destination);destination=welcome.destination();var fields=welcome.fields();
            consumer=new ScaleConsumer(contract,destination,(UUID)fields.get(2),((Number)fields.get(1)).longValue(),application,System::nanoTime);bootstrapDeadline=System.nanoTime()+10_000_000_000L;return;
        }
        if(opcode==34){
            var refusal=ScaleProtocol.decodeControl(body,contract,destination);
            throw new AdmissionRefused(((Number)refusal.fields().get(0)).intValue());
        }
        check(consumer!=null);
        if(discardPresentation&&opcode==35){ScaleProtocol.decodePart(body,contract,destination);return;}
        if(opcode==50){
            var control=ScaleProtocol.decodeControl(body,contract,destination);var fields=control.fields();int kind=((Number)fields.get(0)).intValue(),index=((Number)fields.get(3)).intValue();long tx=((Number)fields.get(1)).longValue();byte[] bytes=(byte[])fields.get(4);
            if(kind==0){check(transfer==null&&index>0&&index<=4*1024*1024);transaction=tx;transfer=new byte[index];received=0;}
            else if(kind==1){check(transfer!=null&&tx==transaction&&(long)index+bytes.length<=transfer.length);
                if(index==received){System.arraycopy(bytes,0,transfer,index,bytes.length);received+=bytes.length;}
                else check(index+bytes.length<=received&&MessageDigest.isEqual(bytes,Arrays.copyOfRange(transfer,index,index+bytes.length)));}
            else if(kind==2){check(transfer!=null&&tx==transaction&&index==transfer.length&&received==transfer.length);revision=WorldContent.decode(transfer,catalog);check(revision.hash().equals(HexFormat.of().formatHex(contract.hash())));transfer=null;sendRaw(ScaleProtocol.encode(message(50,3,transaction,contract.hash(),received,new byte[0]),contract));}
            else if(kind==4){check(revision!=null&&tx==transaction&&revision.hash().equals(HexFormat.of().formatHex(contract.hash())));sendRaw(ScaleProtocol.encode(message(50,5,transaction,contract.hash(),0,new byte[0]),contract));}
            else throw new IOException("Fase de conteúdo recebida inválida");return;
        }
        if((discardEventPages||deliveryTrace!=null)&&(opcode==36||opcode==39)){
            var page=ScalePageCodec.decode(body,contract,destination);
            if(!page.terminal())traceDelivery("event-page-read",page.through());
            for(var terminal:page.terminals())traceDelivery("terminal-page-read",
                    List.of(terminal.participant(),terminal.generation(),terminal.execution()));
            if(discardEventPages)return;
        }
        for(var reply:consumer.accept(body)){
            if((reply.opcode()==37||reply.opcode()==41)&&!eventReceipts||reply.opcode()==40&&!terminalReceipts)continue;
            if(receiptDelay>0&&reply.opcode()==37){check(delayedReceipt==null||delayedReceipt.fields().equals(reply.fields()));if(delayedReceipt==null){delayedReceipt=reply;receiptDue=System.nanoTime()+receiptDelay;}continue;}
            if(receiptDelay>0&&reply.opcode()==52){check(delayedPong==null);delayedPong=reply;pongDue=System.nanoTime()+receiptDelay;continue;}
            if(reply.opcode()==41||reply.opcode()==43)flushReceipts(true);
            sendReply(reply);if(reply.opcode()==43){resumed=true;socket.setSoTimeout(2000);}
        }
        if(consumer.closed())throw new EOFException("Observação SCALE encerrada");
    }
    /** Pedidos não carregam dano nem estado autoritativo. Sequência pertence ao ator, não ao contexto. */
    public void request(int opcode,Object...fields)throws IOException {check(resumed&&opcode>=44&&opcode<=46||resumed&&(opcode==53||opcode==54));sendRaw(ScaleProtocol.encode(message(opcode,fields),contract));}
    /** Gancho de laboratório: suprime recibos reais sem fabricar progresso no servidor. */
    public void receipts(boolean events,boolean terminals){eventReceipts=events;terminalReceipts=terminals;}
    /** Emula atraso do retorno de recibos/PONG sem bloquear leitura ou aplicação, com apenas dois slots. */
    public void receiptDelayMillis(int millis)throws IOException {check(millis>=0&&millis<=250);flushReceipts(true);receiptDelay=millis*1_000_000L;}
    /** Duplicata não renova atraso; RECOVER/RESUME nunca ultrapassam seu recibo de aplicação pendente. */
    private void flushReceipts(boolean force)throws IOException {
        long now=System.nanoTime();if(delayedReceipt!=null&&(force||now-receiptDue>=0)){sendReply(delayedReceipt);delayedReceipt=null;}
        if(delayedPong!=null&&(force||now-pongDue>=0)){sendRaw(ScaleProtocol.encode(delayedPong,contract));delayedPong=null;}
    }
    /** Recusa explícita do servidor, distinta de um encerramento durante o bootstrap. */
    static final class AdmissionRefused extends IOException {
        AdmissionRefused(int reason){super("Participação SCALE recusada: "+reason);}
    }

    /** Lê e valida as páginas do perfil R sem entregá-las ao consumidor. */
    void discardEventPages(){
        if(!resumed)throw new IllegalStateException("Bootstrap SCALE pendente");
        discardEventPages=true;
    }
    /** Perfil R da 005.4: leitura validada, sem aplicar ou confirmar apresentação e páginas. */
    void readWithoutApplying(){discardEventPages();discardPresentation=true;}
    public ScaleProtocol.Contract contract(){return contract;}
    public ScaleProtocol.Destination destination(){return destination;}
    public boolean resumed(){return resumed;}
    public ScaleCutCodec.State state(){return consumer==null?null:consumer.state();}
    public String region(){return consumer==null?null:consumer.region();}
    /** Resolve o identificador exportado pelo conteúdo recebido na conexão. */
    String portalFrom(String region){
        return revision.bundle().scenes().portals().entrySet().stream()
                .filter(entry->entry.getValue().startsWith(region+"|"))
                .map(Map.Entry::getKey).findFirst().orElseThrow();
    }
    public long bytesRead(){return bytesRead;}
    public long bytesWritten(){return bytesWritten;}
    public boolean closed(){return socket.isClosed();}
    /** Ensaio adversarial pode reenviar bytes antigos; parser do servidor continua responsável pela recusa. */
    void sendFrame(byte[] body)throws IOException {sendRaw(body);}
    void sendFragment(byte[] bytes)throws IOException {output.write(bytes);output.flush();}
    @Override public void close()throws IOException {if(consumer!=null)consumer.close();consumer=null;revision=null;transfer=null;delayedReceipt=null;delayedPong=null;socket.close();}
}
