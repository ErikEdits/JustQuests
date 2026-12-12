package com.erikedits.justquests.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/**
 * Minecraft before 1.20 has no GuiGraphics. This small stand-in offers the drawing calls the quest
 * book, the tracker and the popups use, on top of this version's PoseStack, so their code is the
 * same as on 1.20.1.
 */
public final class GuiGraphics {
    private final PoseStack pose;

    public GuiGraphics(PoseStack pose) {
        this.pose = pose;
    }

    public PoseStack pose() {
        return pose;
    }

    public void fill(int x1, int y1, int x2, int y2, int color) {
        GuiComponent.fill(pose, x1, y1, x2, y2, color);
    }

    public int drawString(Font font, String s, int x, int y, int color) {
        return drawString(font, s, x, y, color, true);
    }

    public int drawString(Font font, String s, int x, int y, int color, boolean shadow) {
        return shadow ? font.drawShadow(pose, s, x, y, color) : font.draw(pose, s, x, y, color);
    }

    public int drawString(Font font, Component c, int x, int y, int color) {
        return drawString(font, c, x, y, color, true);
    }

    public int drawString(Font font, Component c, int x, int y, int color, boolean shadow) {
        return shadow ? font.drawShadow(pose, c, x, y, color) : font.draw(pose, c, x, y, color);
    }

    public int drawString(Font font, FormattedCharSequence s, int x, int y, int color) {
        return drawString(font, s, x, y, color, true);
    }

    public int drawString(Font font, FormattedCharSequence s, int x, int y, int color, boolean shadow) {
        return shadow ? font.drawShadow(pose, s, x, y, color) : font.draw(pose, s, x, y, color);
    }

    /** The item's picture without the count, like GuiGraphics.renderItem. */
    public void renderItem(ItemStack stack, int x, int y) {
        // the item renderer of this version draws with the model-view stack, not the PoseStack
        PoseStack mv = RenderSystem.getModelViewStack();
        mv.pushPose();
        mv.mulPoseMatrix(pose.last().pose());
        RenderSystem.applyModelViewMatrix();
        Minecraft.getInstance().getItemRenderer().renderGuiItem(stack, x, y);
        mv.popPose();
        RenderSystem.applyModelViewMatrix();
    }

    /** Only draw inside x1, y1 - x2, y2 (GUI coordinates), until disableScissor. */
    public void enableScissor(int x1, int y1, int x2, int y2) {
        var window = Minecraft.getInstance().getWindow();
        double s = window.getGuiScale();
        RenderSystem.enableScissor((int) (x1 * s), (int) (window.getHeight() - y2 * s),
            Math.max(0, (int) ((x2 - x1) * s)), Math.max(0, (int) ((y2 - y1) * s)));
    }

    public void disableScissor() {
        RenderSystem.disableScissor();
    }

    /** The region (u, v)-(u + uW, v + vH) of a texW x texH picture, drawn at x, y scaled to w x h. */
    public void blit(ResourceLocation tex, int x, int y, int w, int h, float u, float v, int uW, int vH, int texW, int texH) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, tex);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        GuiComponent.blit(pose, x, y, w, h, u, v, uW, vH, texW, texH);
    }
}
