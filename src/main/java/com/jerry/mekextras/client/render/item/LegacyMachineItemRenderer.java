package com.jerry.mekextras.client.render.item;

import com.jerry.mekextras.MekanismExtras;
import mekanism.client.render.MekanismRenderer;
import mekanism.client.render.item.MekanismItemStackRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nonnull;

/** Provides a scoped vanilla ModelRenderer path for the three legacy machine items. */
@SideOnly(Side.CLIENT)
public abstract class LegacyMachineItemRenderer extends MekanismItemStackRenderer {

    private static final String ACTINIUM_BATCHING_PROPERTY = "actinium.modelRendererBatching";
    private static boolean reportedFallback;
    private static boolean reportedDenied;

    @Override
    protected void renderWithTransform(@Nonnull ItemStack stack) {
        // A TESR item can follow any other mod's item in JEI or an inventory. Establish
        // the normal textured, depth-tested item state before drawing its opaque parts.
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        MekanismRenderer.resetColor();
        super.renderWithTransform(stack);
    }

    protected final void renderTier(ResourceLocation detail, ResourceLocation mask, int color, Runnable render) {
        MekanismRenderer.resetColor();
        if (LegacyMachineTierTexture.bind(detail, mask, color)) {
            render.run();
        } else {
            // A resource pack may supply an invalid or differently sized mask. Keep its old
            // rendering path available rather than making the machine item disappear.
            MekanismRenderer.bindTexture(detail);
            render.run();
            MekanismRenderer.bindTexture(mask);
            MekanismRenderer.color(0xFF000000 | color);
            render.run();
            MekanismRenderer.resetColor();
        }
    }

    @Override
    public final void renderByItem(@Nonnull ItemStack stack) {
        if (!Loader.isModLoaded("actinium")) {
            super.renderByItem(stack);
            return;
        }

        // Actinium reads this override at each ModelRenderer call. Its runtime options class can
        // already be loaded before late mixins are registered, so a late mixin cannot reliably
        // select the fallback. Rendering happens on the client render thread; restore the exact
        // previous value immediately afterward, including when rendering fails or is nested.
        String previous;
        try {
            previous = System.getProperty(ACTINIUM_BATCHING_PROPERTY);
            System.setProperty(ACTINIUM_BATCHING_PROPERTY, "false");
        } catch (SecurityException denied) {
            if (!reportedDenied) {
                MekanismExtras.logger.warn("Cannot select the Actinium legacy machine item fallback", denied);
                reportedDenied = true;
            }
            super.renderByItem(stack);
            return;
        }
        try {
            if (!reportedFallback) {
                MekanismExtras.logger.info("Using the scoped Actinium ModelRenderer fallback for legacy machine items");
                reportedFallback = true;
            }
            super.renderByItem(stack);
        } finally {
            if (previous == null) {
                System.clearProperty(ACTINIUM_BATCHING_PROPERTY);
            } else {
                System.setProperty(ACTINIUM_BATCHING_PROPERTY, previous);
            }
        }
    }
}
