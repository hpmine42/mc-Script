package de.mcscript.client;

import com.mojang.brigadier.arguments.StringArgumentType;
import de.mcscript.core.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.stream.Collectors;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class McScriptClient implements ClientModInitializer {
    private Engine engine; private Scene loaded; private Object playbackWorld; private Object playbackPlayer;
    private final Path directory=FabricLoader.getInstance().getGameDir().resolve("mcscript");
    @Override public void onInitializeClient() {
        Minecraft mc=Minecraft.getInstance(); PlayerDriver driver=new PlayerDriver(mc); engine=new Engine(driver);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (engine.state()==Engine.State.RUNNING || engine.state()==Engine.State.PAUSED) {
                if (client.level==null || client.player==null || client.level!=playbackWorld || client.player!=playbackPlayer) engine.fail("World or player changed");
                else if (client.gui.screen()!=null && engine.state()==Engine.State.RUNNING) engine.pause();
            }
            engine.tick();
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath("mcscript","playback"), (graphics,delta) -> {
            if (engine.state()==Engine.State.RUNNING || engine.state()==Engine.State.PAUSED || engine.state()==Engine.State.FAILED) graphics.text(mc.font,"MC Script: " + engine.status(),8,8,0xFFFFFFFF,true);
            if (driver.caption()!=null) graphics.centeredText(mc.font, driver.caption(), graphics.guiWidth()/2, graphics.guiHeight()-65, 0xFFFFFFFF);
        });
        ClientCommandRegistrationCallback.EVENT.register((dispatcher,registry) -> dispatcher.register(ClientCommands.literal("mcs").requires(FabricClientCommandSource::attended)
            .executes(c -> run(c.getSource(),"status",null))
            .then(ClientCommands.literal("list").executes(c -> run(c.getSource(),"list",null)))
            .then(ClientCommands.literal("load").then(ClientCommands.argument("file",StringArgumentType.word()).executes(c -> run(c.getSource(),"load",StringArgumentType.getString(c,"file")))))
            .then(ClientCommands.literal("play").executes(c -> run(c.getSource(),"play",null)))
            .then(ClientCommands.literal("pause").executes(c -> run(c.getSource(),"pause",null)))
            .then(ClientCommands.literal("resume").executes(c -> run(c.getSource(),"resume",null)))
            .then(ClientCommands.literal("stop").executes(c -> run(c.getSource(),"stop",null)))
            .then(ClientCommands.literal("status").executes(c -> run(c.getSource(),"status",null)))
            .then(ClientCommands.literal("screen").executes(c -> { Minecraft client=c.getSource().getClient(); client.execute(() -> client.gui.setScreen(new SceneScreen(engine))); return 1; }))));
    }
    private int run(FabricClientCommandSource source,String command,String argument) {
        try {
            switch(command) {
                case "list" -> { Files.createDirectories(directory); try (var files=Files.list(directory)) { String list=files.filter(p -> p.getFileName().toString().endsWith(".mcs") && Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)).map(p -> p.getFileName().toString()).sorted().limit(100).collect(Collectors.joining(", ")); say(source,list.isEmpty()?"No scenes in mcscript/":list); } return 1; }
                case "load" -> { if (engine.state()==Engine.State.RUNNING || engine.state()==Engine.State.PAUSED) throw new IllegalStateException("Stop current scene first"); if (!argument.matches("[A-Za-z0-9_-]{1,80}\\.mcs")) throw new IllegalArgumentException("Use a filename like demo.mcs (no paths)"); Files.createDirectories(directory); Path path=directory.resolve(argument); if (!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)) throw new IllegalArgumentException("File not found or is a symbolic link"); loaded=SceneParser.read(path); say(source,"Loaded " + loaded.name()); return 1; }
                case "play" -> { if (loaded==null) throw new IllegalStateException("Load a scene first"); Minecraft mc=source.getClient(); if (mc.level==null || mc.player==null) throw new IllegalStateException("Join a world first"); engine.play(loaded); playbackWorld=mc.level; playbackPlayer=mc.player; }
                case "pause" -> engine.pause();
                case "resume" -> engine.resume();
                case "stop" -> engine.stop();
                case "status" -> { }
                default -> throw new IllegalArgumentException("Unknown command");
            }
            say(source,engine.status()); return 1;
        } catch (IOException | IllegalArgumentException | IllegalStateException ex) { source.sendError(Component.literal("MC Script: " + ex.getMessage())); return 0; }
    }
    private static void say(FabricClientCommandSource source,String text) { source.sendFeedback(Component.literal("MC Script: " + text)); }
}
