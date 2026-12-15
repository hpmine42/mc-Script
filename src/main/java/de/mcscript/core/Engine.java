package de.mcscript.core;

import java.util.*;

/** Single-threaded tick scheduler. Validated groups have disjoint resource ownership. */
public final class Engine {
    public enum State { IDLE, RUNNING, PAUSED, COMPLETED, FAILED, CANCELLED }
    public enum ActionState { WAITING, RUNNING, COMPLETED, FAILED, CANCELLED }
    public interface Driver {
        void start(Scene.Action action);
        void tick(Scene.Action action, int elapsed);
        void finish(Scene.Action action);
        void release();
    }
    private static final class Running { final Scene.Action action; int elapsed; ActionState state=ActionState.WAITING; Running(Scene.Action a) { action=a; } }
    private final Driver driver;
    private Scene scene; private State state=State.IDLE; private String message="Idle"; private int step; private List<Running> active=List.of();
    public Engine(Driver driver) { this.driver=Objects.requireNonNull(driver); }
    public State state() { return state; }
    public String status() { return message; }
    public void play(Scene s) { if (state==State.RUNNING || state==State.PAUSED) throw new IllegalStateException("Stop current scene first"); scene=Objects.requireNonNull(s); step=0; active=List.of(); state=State.RUNNING; message="Playing " + s.name(); }
    public void pause() { if (state!=State.RUNNING) throw new IllegalStateException("Not playing"); driver.release(); state=State.PAUSED; message="Paused " + scene.name(); }
    public void resume() { if (state!=State.PAUSED) throw new IllegalStateException("Not paused"); state=State.RUNNING; message="Playing " + scene.name(); }
    public void stop() { if (state==State.RUNNING || state==State.PAUSED) { for (Running r:active) if (r.state==ActionState.RUNNING || r.state==ActionState.WAITING) r.state=ActionState.CANCELLED; driver.release(); state=State.CANCELLED; message="Stopped"; } }
    public void fail(String reason) { if (state==State.RUNNING || state==State.PAUSED) { for (Running r:active) if (r.state==ActionState.RUNNING || r.state==ActionState.WAITING) r.state=ActionState.CANCELLED; driver.release(); state=State.FAILED; message="Failed: " + reason; } }
    public void tick() {
        if (state!=State.RUNNING) return;
        try {
            if (active.isEmpty()) { if (step>=scene.steps().size()) { driver.release(); state=State.COMPLETED; message="Completed " + scene.name(); return; } active=scene.steps().get(step).stream().map(Running::new).toList(); }
            for (Running r:active) {
                if (r.state==ActionState.COMPLETED || r.state==ActionState.FAILED) continue;
                try { if (r.state==ActionState.WAITING) { driver.start(r.action); r.state=ActionState.RUNNING; } if (r.elapsed>=r.action.ticks()) { driver.finish(r.action); r.state=ActionState.COMPLETED; } else { driver.tick(r.action,++r.elapsed); } }
                catch (RuntimeException ex) { r.state=ActionState.FAILED; driver.release(); if (scene.stopOnError()) { fail(ex.getMessage()); return; } message="Action failed: " + ex.getMessage(); }
            }
            if (active.stream().allMatch(r -> r.state==ActionState.COMPLETED || r.state==ActionState.FAILED)) { active=List.of(); step++; }
        } catch (RuntimeException ex) { fail(ex.getMessage()); }
    }
}
