package com.jerry.mekextras.client.render.item;

import com.jerry.mekextras.MekanismExtras;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Combines an item tier's detail and colored mask before drawing its geometry once. */
@SideOnly(Side.CLIENT)
public final class LegacyMachineTierTexture {
    private static final Map<ResourceLocation, Entry> ENTRIES = new HashMap<>();
    private static final Set<ResourceLocation> FAILED = new HashSet<>();

    private LegacyMachineTierTexture() {
    }

    public static boolean bind(ResourceLocation detail, ResourceLocation mask, int color) {
        if (FAILED.contains(detail)) {
            return false;
        }
        Entry entry = ENTRIES.get(detail);
        if (entry == null) {
            try {
                entry = new Entry(detail, mask);
                ENTRIES.put(detail, entry);
            } catch (IOException | RuntimeException failure) {
                FAILED.add(detail);
                MekanismExtras.logger.warn("Cannot combine legacy machine item textures {} and {}", detail, mask, failure);
                return false;
            }
        }
        try {
            entry.update(color & 0xFFFFFF);
        } catch (RuntimeException failure) {
            ENTRIES.remove(detail);
            FAILED.add(detail);
            Minecraft.getMinecraft().getTextureManager().deleteTexture(entry.location);
            MekanismExtras.logger.warn("Cannot update legacy machine item textures {} and {}", detail, mask, failure);
            return false;
        }
        Minecraft.getMinecraft().getTextureManager().bindTexture(entry.location);
        return true;
    }

    /** ModelBakeEvent is also fired after resource-pack reloads. */
    public static void clear() {
        TextureManager manager = Minecraft.getMinecraft().getTextureManager();
        for (Entry entry : ENTRIES.values()) {
            manager.deleteTexture(entry.location);
        }
        ENTRIES.clear();
        FAILED.clear();
    }

    private static BufferedImage read(IResourceManager resources, ResourceLocation location) throws IOException {
        try (InputStream input = resources.getResource(location).getInputStream()) {
            BufferedImage image = ImageIO.read(input);
            if (image == null) {
                throw new IOException("Unsupported image: " + location);
            }
            return image;
        }
    }

    private static final class Entry {
        private final int[] detail;
        private final int[] mask;
        private final DynamicTexture texture;
        private final ResourceLocation location;
        private int currentColor = -1;

        private Entry(ResourceLocation detailLocation, ResourceLocation maskLocation) throws IOException {
            Minecraft minecraft = Minecraft.getMinecraft();
            IResourceManager resources = minecraft.getResourceManager();
            BufferedImage detailImage = read(resources, detailLocation);
            BufferedImage maskImage = read(resources, maskLocation);
            int width = detailImage.getWidth();
            int height = detailImage.getHeight();
            if (width != maskImage.getWidth() || height != maskImage.getHeight()) {
                throw new IOException("Detail and mask dimensions differ");
            }
            detail = detailImage.getRGB(0, 0, width, height, null, 0, width);
            mask = maskImage.getRGB(0, 0, width, height, null, 0, width);
            texture = new DynamicTexture(width, height);
            location = minecraft.getTextureManager().getDynamicTextureLocation("mekanism_extras_legacy_item", texture);
        }

        private void update(int color) {
            if (currentColor == color) {
                return;
            }
            int[] target = texture.getTextureData();
            if (target.length < detail.length) {
                throw new IllegalStateException("Dynamic texture buffer is smaller than its source image");
            }
            // OptiFine can append normal and specular maps after the base image.
            for (int i = 0; i < detail.length; i++) {
                int source = mask[i];
                int alpha = source >>> 24;
                if (alpha == 0) {
                    target[i] = detail[i];
                    continue;
                }
                int red = ((source >> 16 & 255) * (color >> 16 & 255) + 127) / 255;
                int green = ((source >> 8 & 255) * (color >> 8 & 255) + 127) / 255;
                int blue = ((source & 255) * (color & 255) + 127) / 255;
                if (alpha == 255) {
                    target[i] = 0xFF000000 | red << 16 | green << 8 | blue;
                    continue;
                }
                int base = detail[i];
                int baseAlpha = base >>> 24;
                int inverse = 255 - alpha;
                int outAlpha = alpha + (baseAlpha * inverse + 127) / 255;
                int denominator = outAlpha * 255;
                red = (red * alpha * 255 + (base >> 16 & 255) * baseAlpha * inverse + denominator / 2) / denominator;
                green = (green * alpha * 255 + (base >> 8 & 255) * baseAlpha * inverse + denominator / 2) / denominator;
                blue = (blue * alpha * 255 + (base & 255) * baseAlpha * inverse + denominator / 2) / denominator;
                target[i] = outAlpha << 24 | red << 16 | green << 8 | blue;
            }
            texture.updateDynamicTexture();
            currentColor = color;
        }
    }
}
