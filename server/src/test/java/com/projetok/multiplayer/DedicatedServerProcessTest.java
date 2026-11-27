package com.projetok.multiplayer;

import java.net.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static org.junit.jupiter.api.Assertions.*;

/** Ensaios do inicializador real em processo separado, sem GUI, assets ou saves pessoais. */
@Timeout(35)
class DedicatedServerProcessTest {
    /** Conecta pelo contrato real; apenas o preparo visual é substituído por conclusão vazia. */
    private static LocalClient connect(int port,String name,boolean skills)throws Exception {
        var selection=new SessionCharacterSelection(name,"reaper","none","none");
        var client=skills?LocalClient.skillGame(InetAddress.getLoopbackAddress(),port,selection,false,false,null,Task201CharacterSessionTest.EMPTY)
                :LocalClient.gameplay(InetAddress.getLoopbackAddress(),port,selection,false,false,null,Task201CharacterSessionTest.EMPTY);
        client.revisions().renderer(p->CompletableFuture.completedFuture(null));return client;
    }

    /** Observa snapshots recebidos com limite externo; a espera não avança a simulação. */
    private static void await(Task201CharacterSessionTest.Check check,LocalClient...clients)throws Exception {
        Task201CharacterSessionTest.waitFor(check,clients);
        for(var c:clients)assertTrue(c.connected(),c.problem());
    }

    /** Prova bootstrap 6/7, movimentação, skill autoritativa, nova sessão e término temporizado. */
    @Test void standaloneHeadlessAcceptsTwoLegacyClientsAndExitsCleanly()throws Exception {
        Path root=Path.of(System.getProperty("user.home")).resolve("dedicated-"+UUID.randomUUID());
        Files.createDirectories(root);Path log=root.resolve("server.log");
        String javaExecutable=Path.of(System.getProperty("java.home"),"bin","java").toString();
        String classpath=System.getProperty("surefire.test.class.path",System.getProperty("java.class.path"));
        Process process=new ProcessBuilder(javaExecutable,"-Xms64m","-Xmx256m","-Djava.awt.headless=true",
                "-Duser.home="+root,"-Dspiritgate.logs.dir="+root.resolve("logs"),"-cp",classpath,
                LocalSimulationServer.class.getName(),"--baseline-content","--synthetic-level","20","--port","0",
                "--run-seconds","15").directory(root.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try{
            long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);String text="";
            while(System.nanoTime()<end){text=Files.readString(log);if(text.contains("Spirit Gate experimental em "))break;
                assertTrue(process.isAlive(),text);Thread.sleep(20);}
            assertTrue(text.contains("application8=false"),text);
            var match=java.util.regex.Pattern.compile("127\\.0\\.0\\.1:(\\d+)").matcher(text);
            assertTrue(match.find(),text);int port=Integer.parseInt(match.group(1));
            try(var socket=new Socket(InetAddress.getLoopbackAddress(),port)){
                socket.setSoTimeout(2000);Protocol.write(socket.getOutputStream(),new Protocol.Hello(8,"OptInAusente"));
                assertInstanceOf(PresentationProtocol.Refusal.class,Protocol.read(socket.getInputStream()));
            }
            try(var first=connect(port,"C1 skill7",true);var second=connect(port,"C1 gameplay6",false)){
                await(()->first.playerSheet()!=null&&second.playerSheet()!=null&&first.skills()!=null
                        &&!first.revisions().blocked()&&!second.revisions().blocked(),first,second);
                assertNotEquals(first.id(),second.id());
                float y=second.snapshot().actors().stream().filter(a->a.id()==second.id()).findFirst().orElseThrow().y();
                assertTrue(second.send(Protocol.Action.MOVE,0,1));
                await(()->second.snapshot().actors().stream().anyMatch(a->a.id()==second.id()&&a.y()!=y),first,second);
                assertTrue(second.send(Protocol.Action.MOVE,0,0));
                assertTrue(first.gameplay(GameplayProtocol.Operation.CHOOSE_DOMAIN,"thunder"));
                await(()->"thunder".equals(first.playerSheet().progress().domain()),first,second);
                assertTrue(first.castSkill(5,0,0,0,0));
                await(()->first.skills().events().stream().anyMatch(e->e.skill().equals("thunder_5")&&e.fromX()==e.x()&&e.fromY()==e.y())
                        &&second.combatEvents().stream().filter(e->e.player()==first.id()&&e.kind().equals("HIT")).count()==4,first,second);
                int old=first.id();first.close();
                await(()->second.snapshot().actors().stream().noneMatch(a->a.id()==old),second);
                try(var fresh=connect(port,"C1 nova sessao",true)){
                    await(()->fresh.playerSheet()!=null&&!fresh.revisions().blocked(),fresh,second);
                    assertNotEquals(old,fresh.id());assertNotEquals("thunder",fresh.playerSheet().progress().domain());
                }
            }
            assertTrue(process.waitFor(20,TimeUnit.SECONDS),"Processo não encerrou");
            assertEquals(0,process.exitValue(),Files.readString(log));
            try(var socket=new Socket()){
                assertThrows(java.io.IOException.class,()->socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(),port),500));
            }
        }finally{if(process.isAlive()){process.destroy();if(!process.waitFor(3,TimeUnit.SECONDS))process.destroyForcibly().waitFor();}}
    }

    /** Uma falha real do owner encerra a espera ilimitada e conserva a causa para o supervisor. */
    @Test void ownerFailureStopsDedicatedWait()throws Exception {
        var cause=new IllegalStateException("falha sintetica C1");
        SessionSimulation world=new SessionSimulation(){
            public boolean join(int id,String name){return false;}
            public void leave(int id){}
            public boolean accept(int id,Protocol.Intent intent){return false;}
            public void step(){throw cause;}
            public Protocol.State snapshot(){return new Protocol.State(0,List.of());}
        };
        try(var server=new LocalSimulationServer(InetAddress.getLoopbackAddress(),0,world)){
            server.start();
            var failure=assertTimeoutPreemptively(Duration.ofSeconds(3),()->assertThrows(IllegalStateException.class,
                    ()->LocalSimulationServer.awaitTermination(server,0)));
            assertSame(cause,failure.getCause());
            Task201CharacterSessionTest.waitFor(()->!server.running());
        }
    }
}
