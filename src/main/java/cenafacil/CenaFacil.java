package cenafacil;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class CenaFacil implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyBinding menu = key("Abrir menu", GLFW.GLFW_KEY_G);
        KeyBinding record = key("Gravar / parar", GLFW.GLFW_KEY_R);
        KeyBinding play = key("Assistir / parar", GLFW.GLFW_KEY_H);
        KeyBinding point = key("Marcar ponto de câmera", GLFW.GLFW_KEY_K);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;
            while (menu.wasPressed()) client.setScreen(new Menu());
            while (record.wasPressed()) Studio.toggleRecord();
            while (play.wasPressed()) Studio.togglePlay();
            while (point.wasPressed()) Studio.addPoint();
            Studio.tick();
        });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(Studio::load));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            Studio.state = Studio.State.PARADO;
            Studio.stop();
            Studio.tracks.clear();
            Studio.points.clear();
        }));

        HudRenderCallback.EVENT.register((context, delta) -> {
            if (Studio.state == Studio.State.GRAVANDO) {
                context.drawTextWithShadow(MinecraftClient.getInstance().textRenderer,
                        "● GRAVANDO " + Studio.tick / 20 + "s  (R para parar)", 8, 8, 0xFF5555);
            }
        });
    }

    private static KeyBinding key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyBinding(name, InputUtil.Type.KEYSYM, code, "Cena Fácil"));
    }
}
