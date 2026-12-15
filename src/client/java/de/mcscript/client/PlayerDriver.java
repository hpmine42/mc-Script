package de.mcscript.client;

import de.mcscript.core.Engine;
import de.mcscript.core.Scene;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.core.BlockPos;

/** Uses normal player input, camera rotation, inventory and game-mode interaction APIs. */
final class PlayerDriver implements Engine.Driver {
    private final Minecraft client;
    private KeyMapping held, heldSecond;
    private float startYaw,startPitch,deltaYaw,targetPitch;
    private String caption;
    private BlockPos miningTarget;
    private boolean miningStarted, miningDone;
    PlayerDriver(Minecraft client) { this.client=client; }
    String caption() { return caption; }
    public void start(Scene.Action a) {
        if (client.player==null) throw new IllegalStateException("No player");
        if (a.type().equals("mine_block")) { miningTarget=null; miningStarted=false; miningDone=false; }
        if (a.type().equals("look") || a.type().equals("look_relative")) {
            startYaw=client.player.getYRot(); startPitch=client.player.getXRot();
            float targetYaw=a.type().equals("look_relative") ? startYaw+a.yaw() : a.yaw();
            targetPitch=a.type().equals("look_relative") ? Math.max(-90,Math.min(90,startPitch+a.pitch())) : a.pitch();
            deltaYaw=((targetYaw-startYaw+540)%360+360)%360-180;
        }
    }
    public void tick(Scene.Action a,int elapsed) {
        if (client.player==null) throw new IllegalStateException("No player");
        switch (a.type()) {
            case "move" -> {
                KeyMapping key=switch(a.direction()) { case "forward", "sprint_forward" -> client.options.keyUp; case "back" -> client.options.keyDown; case "left" -> client.options.keyLeft; case "right" -> client.options.keyRight; case "jump" -> client.options.keyJump; case "sneak" -> client.options.keyShift; default -> throw new IllegalStateException("Invalid direction"); };
                held=key; key.setDown(true);
                if (a.direction().equals("sprint_forward")) { heldSecond=client.options.keySprint; heldSecond.setDown(true); }
            }
            case "look", "look_relative" -> { float t=(float)elapsed/a.ticks(); t=t*t*(3-2*t); client.player.setYRot(startYaw+deltaYaw*t); client.player.setXRot(startPitch+(targetPitch-startPitch)*t); }
            case "caption" -> caption=a.direction();
            case "hotbar" -> { if (elapsed==1) client.player.getInventory().setSelectedSlot((int)a.yaw()-1); }
            case "use_block", "place_block" -> {
                if (elapsed==1) {
                    if (client.gameMode==null || !(client.hitResult instanceof BlockHitResult hit) || hit.getType()!=HitResult.Type.BLOCK) throw new IllegalStateException("No targeted block within reach");
                    InteractionHand hand=a.direction().equals("main") ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
                    if (a.type().equals("place_block") && !(client.player.getItemInHand(hand).getItem() instanceof BlockItem)) throw new IllegalStateException("Selected hand does not hold a block item");
                    var result=client.gameMode.useItemOn(client.player,hand,hit);
                    if (!result.consumesAction()) throw new IllegalStateException("Block interaction was not accepted by client");
                }
            }
            case "use_entity" -> {
                if (elapsed==1) {
                    if (client.gameMode==null || !(client.hitResult instanceof EntityHitResult hit) || hit.getType()!=HitResult.Type.ENTITY) throw new IllegalStateException("No targeted entity within reach");
                    InteractionHand hand=a.direction().equals("main") ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
                    if (!client.gameMode.interact(client.player,hit.getEntity(),hit,hand).consumesAction()) throw new IllegalStateException("Entity interaction was not accepted by client");
                }
            }
            case "mine_block" -> mine();
            case "wait" -> { }
            default -> throw new IllegalStateException("Unknown action");
        }
    }
    private void mine() {
        if (client.gameMode==null || client.level==null) throw new IllegalStateException("No world or game mode");
        if (miningDone) return;
        if (miningTarget!=null && client.level.getBlockState(miningTarget).isAir()) { miningDone=true; stopMining(); return; }
        if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType()!=HitResult.Type.BLOCK) throw new IllegalStateException("Mining target is no longer in reach");
        if (miningTarget==null) miningTarget=hit.getBlockPos().immutable();
        if (!miningTarget.equals(hit.getBlockPos())) throw new IllegalStateException("Mining target changed");
        if (!miningStarted) {
            if (!client.gameMode.startDestroyBlock(miningTarget,hit.getDirection())) throw new IllegalStateException("Cannot start mining target");
            miningStarted=true;
        } else client.gameMode.continueDestroyBlock(miningTarget,hit.getDirection());
        if (client.level.getBlockState(miningTarget).isAir()) { miningDone=true; stopMining(); }
    }
    private void stopMining() { if (miningStarted && client.gameMode!=null) client.gameMode.stopDestroyBlock(); miningStarted=false; }
    public void finish(Scene.Action a) {
        if (a.type().equals("mine_block") && !miningDone) { cancel(a); throw new IllegalStateException("Mining timed out before block became air"); }
        cancel(a);
    }
    public void cancel(Scene.Action a) { if (a.type().equals("move")) releaseMovement(); if (a.type().equals("caption")) caption=null; if (a.type().equals("mine_block")) { stopMining(); miningTarget=null; } }
    private void releaseMovement() { if (held!=null) { held.setDown(false); held=null; } if (heldSecond!=null) { heldSecond.setDown(false); heldSecond=null; } }
    public void release() { releaseMovement(); stopMining(); caption=null; }
}
