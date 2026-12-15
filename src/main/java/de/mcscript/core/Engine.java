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
        /** Release only this action's outputs, even if start or tick failed. */
        void cancel(Scene.Action action);
        /** Emergency release of all outputs. */
        void release();
    }
    private static final class Running {
        final Scene.Action action;
        int elapsed;
        ActionState state = ActionState.WAITING;
        Running(Scene.Action action) { this.action = action; }
    }
    private final Driver driver;
    private Scene scene;
    private State state = State.IDLE;
    private String message = "Idle";
    private String firstError;
    private int step;
    private List<Running> active = List.of();

    public Engine(Driver driver) { this.driver = Objects.requireNonNull(driver); }
    public State state() { return state; }
    public String status() { return message; }
    public void play(Scene scene) {
        if (state == State.RUNNING || state == State.PAUSED) throw new IllegalStateException("Stop current scene first");
        this.scene = Objects.requireNonNull(scene);
        step = 0; active = List.of(); firstError = null; state = State.RUNNING;
        message = "Playing " + scene.name();
    }
    public void pause() {
        if (state != State.RUNNING) throw new IllegalStateException("Not playing");
        driver.release(); state = State.PAUSED; message = "Paused " + scene.name();
    }
    public void resume() {
        if (state != State.PAUSED) throw new IllegalStateException("Not paused");
        state = State.RUNNING; message = "Playing " + scene.name();
    }
    public void stop() {
        if (state == State.RUNNING || state == State.PAUSED) {
            cancelRemaining(); driver.release(); state = State.CANCELLED; message = "Stopped";
        }
    }
    public void fail(String reason) {
        if (state == State.RUNNING || state == State.PAUSED) {
            cancelRemaining(); driver.release(); state = State.FAILED; message = "Failed: " + reason;
        }
    }
    private void cancelRemaining() {
        for (Running r : active) if (r.state == ActionState.RUNNING || r.state == ActionState.WAITING) r.state = ActionState.CANCELLED;
    }
    public void tick() {
        if (state != State.RUNNING) return;
        try {
            if (active.isEmpty()) {
                if (step >= scene.steps().size()) {
                    driver.release();
                    state = firstError == null ? State.COMPLETED : State.FAILED;
                    message = firstError == null ? "Completed " + scene.name() : "Completed with errors: " + firstError;
                    return;
                }
                active = scene.steps().get(step).stream().map(Running::new).toList();
            }
            for (Running r : active) {
                if (r.state == ActionState.COMPLETED || r.state == ActionState.FAILED) continue;
                try {
                    if (r.state == ActionState.WAITING) { driver.start(r.action); r.state = ActionState.RUNNING; }
                    // Finish on the following tick so held input survives the final game tick.
                    if (r.elapsed >= r.action.ticks()) { driver.finish(r.action); r.state = ActionState.COMPLETED; }
                    else driver.tick(r.action, ++r.elapsed);
                } catch (RuntimeException ex) {
                    r.state = ActionState.FAILED;
                    String reason = r.action.type() + ": " + (ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage());
                    if (firstError == null) firstError = reason;
                    // A cleanup failure invalidates the entire execution, regardless of policy.
                    try { driver.cancel(r.action); }
                    catch (RuntimeException cleanup) { fail("action cleanup failed: " + cleanup); return; }
                    if (scene.stopOnError()) { fail(reason); return; }
                    message = "Action failed: " + reason;
                }
            }
            if (active.stream().allMatch(r -> r.state == ActionState.COMPLETED || r.state == ActionState.FAILED)) {
                active = List.of(); step++;
            }
        } catch (RuntimeException ex) { fail(ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage()); }
    }
}
