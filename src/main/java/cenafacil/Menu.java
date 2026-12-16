package cenafacil;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Menu único, com tudo à vista. */
public class Menu extends Screen {
    private int row;

    public Menu() {
        super(Text.literal("Cena Fácil"));
    }

    @Override
    protected void init() {
        row = 0;
        pair("● Gravar ator (R)", () -> { close(); Studio.toggleRecord(); },
             "▶ Assistir (H)", () -> { close(); Studio.togglePlay(); });
        pair("+ Ponto de câmera (K)", () -> { Studio.addPoint(); refresh(); },
             "Apagar último ponto", () -> { Studio.removeLastPoint(); refresh(); });
        pair("Câmera: " + (Studio.useCamera ? "LIGADA" : "DESLIGADA"),
             () -> { Studio.useCamera = !Studio.useCamera; refresh(); },
             "Entre pontos: " + Studio.secondsPerPoint + "s",
             () -> {
                 Studio.secondsPerPoint = Studio.secondsPerPoint >= 10 ? 1 : Studio.secondsPerPoint + 1;
                 Studio.save();
                 refresh();
             });
        pair("Repetir: " + (Studio.loop ? "SIM" : "NÃO"), () -> { Studio.loop = !Studio.loop; refresh(); },
             "Cena " + Studio.scene + " de 5 (trocar)", () -> { Studio.nextScene(); refresh(); });
        pair("Apagar último ator", () -> { Studio.removeLastActor(); refresh(); },
             "Apagar a cena toda", () -> client.setScreen(new net.minecraft.client.gui.screen.ConfirmScreen(
                     yes -> {
                         if (yes) Studio.clear();
                         client.setScreen(new Menu());
                     },
                     Text.literal("Apagar a cena toda?"), Text.literal("Não dá para desfazer."))));
    }

    private void refresh() {
        clearAndInit();
    }

    private void pair(String left, Runnable a, String right, Runnable b) {
        int y = 55 + row++ * 24;
        addDrawableChild(ButtonWidget.builder(Text.literal(left), x -> a.run())
                .dimensions(width / 2 - 154, y, 150, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(right), x -> b.run())
                .dimensions(width / 2 + 4, y, 150, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 20, 0xFFFF55);
        context.drawCenteredTextWithShadow(textRenderer,
                "Atores: " + Studio.tracks.size() + "   Pontos de câmera: " + Studio.points.size(),
                width / 2, 36, 0xFFFFFF);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
