package de.mcscript.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CoreTest {
    @TempDir Path dir;
    private Scene parse(String text) throws Exception { Path p=dir.resolve("test.mcs"); Files.writeString(p,text); return SceneParser.read(p); }
    @Test void validatesParallel() throws Exception {
        Scene s=parse(""" 
          {"version":1,"name":"demo","steps":[[{"type":"move","direction":"forward","ticks":2},{"type":"look","yaw":90,"pitch":0,"ticks":2}]]}
          """);
        assertEquals(2,s.steps().getFirst().size());
    }
    @Test void rejectsConflictsAndUnknownFields() {
        assertThrows(IllegalArgumentException.class,() -> parse("{\"version\":1,\"name\":\"x\",\"steps\":[[{\"type\":\"move\",\"direction\":\"left\",\"ticks\":2},{\"type\":\"move\",\"direction\":\"right\",\"ticks\":2}]]}"));
        assertThrows(IllegalArgumentException.class,() -> parse("{\"version\":1,\"name\":\"x\",\"steps\":[{\"type\":\"wait\",\"ticks\":1,\"bogus\":true}]}"));
        assertThrows(IllegalArgumentException.class,() -> parse("{\"version\":1,\"version\":1,\"name\":\"x\",\"steps\":[]}"));
        assertThrows(IllegalArgumentException.class,() -> parse("{\"version\":2,\"name\":\"x\",\"steps\":[]}"));
    }
    @Test void pauseResumeAndStopReleaseInputs() throws Exception {
        Scene s=parse("{\"version\":1,\"name\":\"x\",\"steps\":[{\"type\":\"move\",\"direction\":\"forward\",\"ticks\":2}]}");
        class Driver implements Engine.Driver { int ticks,releases; public void start(Scene.Action a){} public void tick(Scene.Action a,int t){ticks++;} public void finish(Scene.Action a){} public void cancel(Scene.Action a){} public void release(){releases++;} }
        Driver d=new Driver(); Engine e=new Engine(d); e.play(s); e.tick(); assertEquals(1,d.ticks); e.pause(); e.tick(); assertEquals(1,d.ticks); e.resume(); e.tick(); assertEquals(2,d.ticks); e.stop(); assertEquals(2,d.releases); assertEquals(Engine.State.CANCELLED,e.state());
    }
    @Test void groupRunsInParallel() throws Exception {
        Scene s=parse("{\"version\":1,\"name\":\"x\",\"steps\":[[{\"type\":\"wait\",\"ticks\":2},{\"type\":\"look\",\"ticks\":2,\"yaw\":90,\"pitch\":0}]]}");
        List<String> seen=new ArrayList<>(); Engine e=new Engine(new Engine.Driver(){ public void start(Scene.Action a){} public void tick(Scene.Action a,int t){ seen.add(a.type()+t); } public void finish(Scene.Action a){} public void cancel(Scene.Action a){} public void release(){} });
        e.play(s); e.tick(); assertEquals(List.of("wait1","look1"),seen); e.tick(); e.tick(); e.tick(); assertEquals(Engine.State.COMPLETED,e.state());
    }
    @Test void rejectsOversize() throws Exception { Path p=dir.resolve("big.mcs"); Files.write(p,new byte[SceneParser.MAX_BYTES+1]); assertThrows(IllegalArgumentException.class,() -> SceneParser.read(p)); }
    @Test void failedParallelActionDoesNotReleaseOtherActionAndIsNotReportedAsSuccess() throws Exception {
        Scene scene=parse("{\"version\":1,\"name\":\"x\",\"stop_on_error\":false,\"steps\":[[{\"type\":\"move\",\"direction\":\"forward\",\"ticks\":2},{\"type\":\"look\",\"ticks\":2,\"yaw\":90,\"pitch\":0}]]}");
        class Driver implements Engine.Driver {
            boolean held; int movementTicks; List<String> cancelled = new ArrayList<>();
            public void start(Scene.Action a) {}
            public void tick(Scene.Action a,int t) { if (a.type().equals("look")) throw new IllegalStateException("camera failure"); held=true; movementTicks++; }
            public void finish(Scene.Action a) { if (a.type().equals("move")) held=false; }
            public void cancel(Scene.Action a) { cancelled.add(a.type()); if (a.type().equals("move")) held=false; }
            public void release() { held=false; }
        }
        Driver d=new Driver(); Engine engine=new Engine(d); engine.play(scene); engine.tick();
        assertTrue(d.held); assertEquals(List.of("look"),d.cancelled);
        engine.tick(); engine.tick(); engine.tick();
        assertEquals(2,d.movementTicks); assertEquals(Engine.State.FAILED,engine.state());
        assertTrue(engine.status().contains("camera failure")); assertFalse(d.held);
    }
    @Test void defaultFailureCancelsOthersAndReleases() throws Exception {
        Scene scene=parse("{\"version\":1,\"name\":\"x\",\"steps\":[[{\"type\":\"move\",\"direction\":\"forward\",\"ticks\":2},{\"type\":\"look\",\"ticks\":2,\"yaw\":0,\"pitch\":0}]]}");
        class Driver implements Engine.Driver {
            boolean held; public void start(Scene.Action a) {} public void tick(Scene.Action a,int t) { if (a.type().equals("look")) throw new IllegalStateException("bad"); held=true; }
            public void finish(Scene.Action a) {} public void cancel(Scene.Action a) {} public void release(){held=false;}
        }
        Driver d=new Driver(); Engine engine=new Engine(d); engine.play(scene); engine.tick();
        assertEquals(Engine.State.FAILED,engine.state()); assertFalse(d.held); assertTrue(engine.status().contains("bad"));
    }

    @Test void newActionsValidateAndClaimResources() throws Exception {
        Scene s=parse("{\"version\":1,\"name\":\"film\",\"steps\":[[{\"type\":\"look_relative\",\"ticks\":20,\"yaw\":40,\"pitch\":-5},{\"type\":\"caption\",\"ticks\":20,\"text\":\"Hallo\"},{\"type\":\"move\",\"ticks\":20,\"direction\":\"sprint_forward\"}],{\"type\":\"hotbar\",\"slot\":9},{\"type\":\"use_block\",\"hand\":\"off\"}]}");
        assertEquals(3,s.steps().getFirst().size());
        assertTrue(s.steps().get(1).getFirst().resources().contains(Scene.Resource.INVENTORY));
        assertTrue(s.steps().get(2).getFirst().resources().contains(Scene.Resource.OFF_HAND));
    }
    @Test void newActionsRejectInvalidValuesAndUnsafeParallelInteractions() {
        assertThrows(IllegalArgumentException.class, () -> parse("{\"version\":1,\"name\":\"x\",\"steps\":[{\"type\":\"hotbar\",\"slot\":10}]}"));
        assertThrows(IllegalArgumentException.class, () -> parse("{\"version\":1,\"name\":\"x\",\"steps\":[{\"type\":\"use_block\",\"hand\":\"both\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> parse("{\"version\":1,\"name\":\"x\",\"steps\":[[{\"type\":\"use_block\",\"hand\":\"main\"},{\"type\":\"look\",\"ticks\":2,\"yaw\":0,\"pitch\":0}]]}"));
        assertThrows(IllegalArgumentException.class, () -> parse("{\"version\":1,\"name\":\"x\",\"steps\":[[{\"type\":\"caption\",\"ticks\":2,\"text\":\"one\"},{\"type\":\"caption\",\"ticks\":2,\"text\":\"two\"}]]}"));
    }

    @Test void validatesWorldInteractionActions() throws Exception {
        Scene s=parse("{\"version\":1,\"name\":\"world\",\"steps\":[{\"type\":\"place_block\",\"hand\":\"main\"},{\"type\":\"mine_block\",\"ticks\":100},{\"type\":\"use_entity\",\"hand\":\"off\"}]} ");
        assertEquals(100,s.steps().get(1).getFirst().ticks());
        assertTrue(s.steps().get(1).getFirst().resources().contains(Scene.Resource.CAMERA));
        assertTrue(s.steps().get(2).getFirst().resources().contains(Scene.Resource.OFF_HAND));
    }
    @Test void rejectsUnsafeWorldActionCombinationsAndInvalidValues() {
        assertThrows(IllegalArgumentException.class,() -> parse("{\"version\":1,\"name\":\"x\",\"steps\":[{\"type\":\"mine_block\",\"ticks\":0}]}"));
        assertThrows(IllegalArgumentException.class,() -> parse("{\"version\":1,\"name\":\"x\",\"steps\":[{\"type\":\"place_block\",\"hand\":\"left\"}]}"));
        assertThrows(IllegalArgumentException.class,() -> parse("{\"version\":1,\"name\":\"x\",\"steps\":[[{\"type\":\"mine_block\",\"ticks\":10},{\"type\":\"move\",\"direction\":\"forward\",\"ticks\":10}]]}"));
        assertThrows(IllegalArgumentException.class,() -> parse("{\"version\":1,\"name\":\"x\",\"steps\":[[{\"type\":\"use_entity\",\"hand\":\"off\"},{\"type\":\"hotbar\",\"slot\":1}]]}"));
    }

}
