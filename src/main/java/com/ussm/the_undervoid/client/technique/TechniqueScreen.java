package com.ussm.the_undervoid.client.technique;

import com.ussm.the_undervoid.attachment.ModAttachments;
import com.ussm.the_undervoid.network.TechniquePayloads;
import com.ussm.the_undervoid.technique.Technique;
import com.ussm.the_undervoid.technique.TechniqueData;
import com.ussm.the_undervoid.technique.Techniques;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

// menu des techniques (K) en gros comme un inventaire, on prend a gauche et on pose dans la barre
public class TechniqueScreen extends Screen {
    private static final int W = 176, H = 104;

    private final List<Technique> all = new ArrayList<>(Techniques.all());
    private String carried = "";

    public TechniqueScreen() {
        super(Component.translatable("screen.the_undervoid.techniques"));
    }

    private TechniqueData data() {
        return minecraft.player == null ? TechniqueData.EMPTY : minecraft.player.getData(ModAttachments.TECHNIQUES);
    }

    private boolean locked() {
        return minecraft.player != null && data().locked(minecraft.player.level().getGameTime());
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    // grille 3x3 a gauche
    private int gridX(int i) {
        return left() + 8 + (i % 3) * 18;
    }

    private int gridY(int i) {
        return top() + 20 + (i / 3) * 18;
    }

    private int barX() {
        return left() + W - 8 - 18;
    }

    private int barY(int i) {
        return top() + 20 + i * 18;
    }

    private static boolean in(double mx, double my, int x, int y) {
        return mx >= x && mx < x + 18 && my >= y && my < y + 18;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        TechniqueData data = data();
        int x0 = left(), y0 = top();
        panel(g, x0, y0, W, H);
        g.drawString(font, title, x0 + 8, y0 + 6, 0x404040, false);
        Component bar = Component.translatable("screen.the_undervoid.techniques.bar");
        g.drawString(font, bar, barX() + 18 - font.width(bar), y0 + 6, 0x404040, false);

        Technique hovered = null;
        boolean hoveredKnown = false;
        for (int i = 0; i < all.size(); i++) {
            Technique t = all.get(i);
            int x = gridX(i), y = gridY(i);
            slot(g, x, y);
            boolean known = data.knows(t.id());
            if (known && !t.id().equals(carried)) g.blit(TechniqueClient.icon(t.id()), x + 1, y + 1, 0, 0, 16, 16, 16, 16);
            if (!known) g.drawCenteredString(font, "?", x + 9, y + 5, 0x6E6E6E);
            if (in(mouseX, mouseY, x, y)) {
                g.fill(x + 1, y + 1, x + 17, y + 17, 0x80FFFFFF);
                hovered = t;
                hoveredKnown = known;
            }
        }

        for (int i = 0; i < TechniqueData.SLOTS; i++) {
            int x = barX(), y = barY(i);
            slot(g, x, y);
            String key = TechniqueClient.SLOT_KEYS[i].getTranslatedKeyMessage().getString();
            g.drawString(font, key, x - 4 - font.width(key), y + 5, 0x404040, false);
            Technique inSlot = Techniques.get(data.slot(i));
            if (inSlot != null) g.blit(TechniqueClient.icon(inSlot.id()), x + 1, y + 1, 0, 0, 16, 16, 16, 16);
            if(in(mouseX, mouseY, x, y)) {
                g.fill(x + 1, y + 1, x + 17, y + 17, 0x80FFFFFF);
                if (inSlot != null) {
                    hovered = inSlot;
                    hoveredKnown = true;
                }
            }
        }

        if (locked()) g.drawString(font, Component.translatable("screen.the_undervoid.techniques.locked"), x0 + 8, y0 + H - 14, 0xA03030, false);
        else g.drawString(font, Component.translatable("screen.the_undervoid.techniques.help"), x0 + 8, y0 + H - 14, 0x606060, false);

        // celle qu'on tient suit la souris comme un item
        if (!carried.isEmpty()) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            g.blit(TechniqueClient.icon(carried), mouseX - 8, mouseY - 8, 0, 0, 16, 16, 16, 16);
            g.pose().popPose();
        } else if (hovered != null) {
            List<Component> lines = new ArrayList<>();
            if (hoveredKnown) {
                lines.add(hovered.name());
                for (FormattedText line : font.getSplitter().splitLines(hovered.description(), 200, Style.EMPTY)) {
                    lines.add(Component.literal(line.getString()).withStyle(ChatFormatting.GRAY));
                }
                lines.add(Component.translatable("screen.the_undervoid.techniques.cooldown", hovered.cooldown() / 20).withStyle(ChatFormatting.DARK_GRAY));
            } else {
                lines.add(Component.translatable("screen.the_undervoid.techniques.unknown").withStyle(ChatFormatting.GRAY));
            }
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
    }

    // fond de l'inventaire vanilla, couleurs pompées direct sur la texture
    private static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 1, y, x + w - 1, y + h, 0xFF000000);
        g.fill(x, y + 1, x + w, y + h - 1, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFC6C6C6);
        g.fill(x + 1, y + 1, x + w - 2, y + 3, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 3, y + h - 2, 0xFFFFFFFF);
        g.fill(x + 2, y + h - 3, x + w - 1, y + h - 1, 0xFF555555);
        g.fill(x + w - 3, y + 2, x + w - 1, y + h - 1, 0xFF555555);
    }

    private static void slot(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF8B8B8B);
        g.fill(x, y, x + 17, y + 1, 0xFF373737);
        g.fill(x, y, x + 1, y + 17, 0xFF373737);
        g.fill(x + 1, y + 17, x + 18, y + 18, 0xFFFFFFFF);
        g.fill(x + 17, y + 1, x + 18, y + 18, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        TechniqueData data = data();
        for (int i = 0; i < all.size(); i++) {
            if (in(mouseX, mouseY, gridX(i), gridY(i))) {
                String id = all.get(i).id();
                carried = data.knows(id) && !id.equals(carried) ? id : "";
                return true;
            }
        }
        for (int i = 0; i < TechniqueData.SLOTS; i++) {
            if (in(mouseX, mouseY, barX(), barY(i))) {
                if (locked()) return true;
                // clic droit = vider la case
                if (button == 1) {
                    PacketDistributor.sendToServer(new TechniquePayloads.Equip(i, ""));
                } else if (!carried.isEmpty()) {
                    PacketDistributor.sendToServer(new TechniquePayloads.Equip(i, carried));
                    carried = "";
                } else if (!data.slot(i).isEmpty()) {
                    carried = data.slot(i);
                    PacketDistributor.sendToServer(new TechniquePayloads.Equip(i, ""));
                }
                return true;
            }
        }
        carried = "";
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (TechniqueClient.MENU_KEY.matches(keyCode, scanCode) || minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
