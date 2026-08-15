package com.spider.pokemon_tcg_addon.client.gui;

import com.spider.pokemon_tcg_addon.net.PokemonPackets;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class PrizePoolScreen extends Screen {
    private static final Identifier CARD_BACK_TEX =
            Identifier.fromNamespaceAndPath("pokemon_tcg_addon", "textures/item/pokemon_card.png");
    private static final int CARD_BACK_TEX_W = 1536;
    private static final int CARD_BACK_TEX_H = 1536;
    private static final float CARD_BACK_ASPECT = 488f / 680f;

    private static final int CARD_W = 58;
    private static final int CARD_H = 82;
    private static final int GAP = 12;

    private final BlockPos controllerPos;
    private final List<ItemStack> cards;
    private final boolean[] selected;
    private Button confirmButton;

    private int gridX;
    private int gridY;

    public PrizePoolScreen(BlockPos controllerPos, List<ItemStack> cards) {
        super(Component.literal("Prize Pool"));
        this.controllerPos = controllerPos;
        this.cards = cards == null ? List.of() : List.copyOf(cards);
        this.selected = new boolean[Math.min(6, this.cards.size())];
    }

    @Override
    protected void init() {
        int panelW = Math.min(292, width - 24);
        int panelH = 238;
        int panelX = (width - panelW) / 2;
        int panelY = (height - panelH) / 2;

        confirmButton = Button.builder(Component.literal("Confirm"), button -> confirm())
                .bounds(panelX + panelW - 176, panelY + panelH - 32, 80, 20)
                .build();
        addRenderableWidget(confirmButton);

        addRenderableWidget(Button.builder(Component.literal("Cancel"), button -> onClose())
                .bounds(panelX + panelW - 88, panelY + panelH - 32, 76, 20)
                .build());
    }

    @Override
    public final void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        render(new GuiGraphics(graphics), mouseX, mouseY, delta);
    }

    public void render(GuiGraphics ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0x99000000);

        int panelW = Math.min(292, width - 24);
        int panelH = 238;
        int panelX = (width - panelW) / 2;
        int panelY = (height - panelH) / 2;

        ctx.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xE0101010);
        ctx.fill(panelX + 1, panelY + 1, panelX + panelW - 1, panelY + panelH - 1, 0xE01D1D1D);
        ctx.fill(panelX, panelY, panelX + panelW, panelY + 24, 0xE00C0C0C);

        ctx.drawString(font, title, panelX + 10, panelY + 8, 0xFFFFFFFF, false);

        int cols = 3;
        int rows = 2;
        int gridW = cols * CARD_W + (cols - 1) * GAP;
        int gridH = rows * CARD_H + (rows - 1) * GAP;
        gridX = panelX + (panelW - gridW) / 2;
        gridY = panelY + 38;

        for (int i = 0; i < 6; i++) {
            int col = i % cols;
            int row = i / cols;
            int x = gridX + col * (CARD_W + GAP);
            int y = gridY + row * (CARD_H + GAP);

            boolean present = i < cards.size() && !cards.get(i).isEmpty();
            int border = i < selected.length && selected[i] ? 0xFFFFD451 : 0xFF3A3A3A;
            ctx.fill(x - 2, y - 2, x + CARD_W + 2, y + CARD_H + 2, present ? border : 0xFF202020);
            ctx.fill(x, y, x + CARD_W, y + CARD_H, 0xFF111111);

            if (present) {
                drawCardBackFit(ctx, x + 2, y + 2, CARD_W - 4, CARD_H - 4);
            }
        }

        if (confirmButton != null) confirmButton.active = selectedMask() != 0;
        super.extractRenderState(ctx.unwrap(), mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        int mx = (int) click.x();
        int my = (int) click.y();
        for (int i = 0; i < selected.length; i++) {
            int col = i % 3;
            int row = i / 3;
            int x = gridX + col * (CARD_W + GAP);
            int y = gridY + row * (CARD_H + GAP);
            if (mx >= x && mx < x + CARD_W && my >= y && my < y + CARD_H) {
                if (i < cards.size() && !cards.get(i).isEmpty()) {
                    selected[i] = !selected[i];
                }
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    private void confirm() {
        int mask = selectedMask();
        if (mask == 0) return;
        ClientPlayNetworking.send(new PokemonPackets.PrizePoolDrawC2S(controllerPos, mask));
        onClose();
    }

    private int selectedMask() {
        int mask = 0;
        for (int i = 0; i < selected.length; i++) {
            if (selected[i]) mask |= (1 << i);
        }
        return mask;
    }

    private void drawCardBackFit(GuiGraphics ctx, int x, int y, int w, int h) {
        int drawW = w;
        int drawH = (int) (drawW / CARD_BACK_ASPECT);
        if (drawH > h) {
            drawH = h;
            drawW = (int) (drawH * CARD_BACK_ASPECT);
        }

        int dx = x + (w - drawW) / 2;
        int dy = y + (h - drawH) / 2;

        ctx.blit(
                RenderPipelines.GUI_TEXTURED,
                CARD_BACK_TEX,
                dx,
                dy,
                0,
                0,
                drawW,
                drawH,
                CARD_BACK_TEX_W,
                CARD_BACK_TEX_H,
                CARD_BACK_TEX_W,
                CARD_BACK_TEX_H
        );
    }
}
