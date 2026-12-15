package de.mcscript.client;

import de.mcscript.core.Engine;
import de.mcscript.core.Scene;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;

/** Uses regular key mappings and player view rotation, never position or velocity writes. */
final class PlayerDriver implements Engine.Driver {
    private final Minecraft client; private KeyMapping held; private float startYaw,startPitch,deltaYaw;
    PlayerDriver(Minecraft client) { this.client=client; }
    public void start(Scene.Action a) {
        if (client.player==null) throw new IllegalStateException("No player");
        if (a.type().equals("look")) { startYaw=client.player.getYRot(); startPitch=client.player.getXRot(); deltaYaw=((a.yaw()-startYaw+540)%360+360)%360-180; }
    }
    public void tick(Scene.Action a,int elapsed) {
        if (client.player==null) throw new IllegalStateException("No player");
        switch (a.type()) {
            case "move" -> { KeyMapping key=switch(a.direction()) { case "forward" -> client.options.keyUp; case "back" -> client.options.keyDown; case "left" -> client.options.keyLeft; case "right" -> client.options.keyRight; case "jump" -> client.options.keyJump; case "sneak" -> client.options.keyShift; default -> throw new IllegalStateException("Invalid direction"); }; held=key; key.setDown(true); }
            case "look" -> { float t=(float)elapsed/a.ticks(); t=t*t*(3-2*t); client.player.setYRot(startYaw+deltaYaw*t); client.player.setXRot(startPitch+(a.pitch()-startPitch)*t); }
            case "wait" -> { }
            default -> throw new IllegalStateException("Unknown action");
        }
    }
    public void finish(Scene.Action a) { if (a.type().equals("move")) release(); }
    public void cancel(Scene.Action a) { if (a.type().equals("move")) release(); }
    public void release() { if (held!=null) { held.setDown(false); held=null; } }
}
