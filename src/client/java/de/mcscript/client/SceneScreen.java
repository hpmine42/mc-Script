package de.mcscript.client;

import de.mcscript.core.Engine;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Compact playback controls; scene selection and loading use commands. */
final class SceneScreen extends Screen {
    private final Engine engine;
    SceneScreen(Engine engine) { super(Component.literal("MC Script")); this.engine=engine; }
    @Override protected void init() {
        addRenderableWidget(Button.builder(Component.literal("Stop"), b -> engine.stop()).bounds(width/2-60,height/2,120,20).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).bounds(width/2-60,height/2+24,120,20).build());
    }
    @Override public void extractRenderState(GuiGraphicsExtractor graphics,int mouseX,int mouseY,float delta) {
        super.extractRenderState(graphics,mouseX,mouseY,delta);
        graphics.centeredText(font,"MC Script: " + engine.status(),width/2,height/2-24,0xFFFFFFFF);
    }
}
