package com.jerry.mekextras.client.render.item;

import com.jerry.mekextras.client.model.ExtraModelTierNutritionalLiquifier;
import com.jerry.mekextras.common.item.ItemBlockExtraMachine;
import com.jerry.mekextras.common.tier.ExtraMachineTier;
import mekanism.client.MekanismClient;
import mekanism.client.render.MekanismRenderer;
import mekanism.client.render.item.ItemLayerWrapper;
import mekanism.common.util.MekanismUtils;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

public class ExtraRenderTierNutritionalLiquifierItem extends LegacyMachineItemRenderer {
    private static final Map<Item, ItemLayerWrapper> MODELS = new HashMap<>();
    private static final ExtraModelTierNutritionalLiquifier CUBE = new ExtraModelTierNutritionalLiquifier();

    public static void registerModel(Item item, ItemLayerWrapper model) {
        MODELS.put(item, model);
    }

    @Override
    protected void renderBlockSpecific(@NotNull ItemStack stack, TransformType transformType) {
        GlStateManager.pushMatrix();
        GlStateManager.rotate(180, 0, 0, 1);
        GlStateManager.translate(0, -1.0F, 0);
        ExtraMachineTier tier = ExtraMachineTier.byIndex(ItemBlockExtraMachine.getTier(stack).ordinal());
        int tierColor = tier.getAdvanceTier().getDisplayColor(MekanismClient.ticksPassed);
        renderTier(MekanismUtils.getResource("mekanism_extras", MekanismUtils.ResourceType.RENDER,
                        "NutritionalLiquifier_" + tierSuffix(tier) + "_detail.png"),
                MekanismUtils.getResource("mekanism_extras", MekanismUtils.ResourceType.RENDER,
                        "NutritionalLiquifier_" + tierSuffix(tier) + "_mask.png"),
                tierColor, () -> CUBE.renderTier(0.0625F));
        MekanismRenderer.bindTexture(MekanismUtils.getResource(MekanismUtils.ResourceType.RENDER, "NutritionalLiquifier.png"));
        CUBE.render(0.0625F, false);
        // The inactive model already draws the blade; its glass still needs a separate blended pass.
        CUBE.renderGlass(0.0625F, true);
        GlStateManager.popMatrix();
    }

    @Override protected void renderItemSpecific(@NotNull ItemStack stack, TransformType transformType) { }
    @Override protected @NotNull TransformType getTransform(@NotNull ItemStack stack) {
        ItemLayerWrapper model = MODELS.get(stack.getItem());
        return model == null ? TransformType.NONE : model.getTransform();
    }

    private static String tierSuffix(ExtraMachineTier tier) {
        return tier.getName();
    }
}
