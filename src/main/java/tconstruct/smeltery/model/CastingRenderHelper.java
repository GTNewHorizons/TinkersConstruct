package tconstruct.smeltery.model;

import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import tconstruct.tools.entity.FancyEntityItem;

@SideOnly(Side.CLIENT)
final class CastingRenderHelper {

    private CastingRenderHelper() {}

    static final class CoolingTint {

        final float r;
        final float g;
        final float b;
        final float alpha;

        CoolingTint(float r, float g, float b, float alpha) {
            this.r = r;
            this.g = g;
            this.b = b;
            this.alpha = alpha;
        }
    }

    static CoolingTint computeCoolingTint(int castingDelay, int maxDelay) {
        int timer = maxDelay - castingDelay;
        int opacity4 = (4 * 255) * timer / maxDelay;
        float alpha = (opacity4 / 4) / 255f;
        // Temperature tint fades from hot orange (0xFF8020) to white over the last 25% of cooling.
        int temperature = opacity4 > 3 * 255 ? (4 * 255 - opacity4) : 255;
        float r = 1f - temperature * (1f - 0xFF / 255f) / 255f;
        float g = 1f - temperature * (1f - 0x80 / 255f) / 255f;
        float b = 1f - temperature * (1f - 0x20 / 255f) / 255f;
        return new CoolingTint(r, g, b, alpha);
    }

    static void renderItem(World world, ItemStack stack, boolean fade, float r, float g, float b, float alpha) {
        FancyEntityItem entityitem = new FancyEntityItem(world, 0.0D, 0.0D, 0.0D, stack);
        entityitem.getEntityItem().stackSize = 1;
        entityitem.hoverStart = 0.0F;
        float prevBrightnessX = OpenGlHelper.lastBrightnessX;
        float prevBrightnessY = OpenGlHelper.lastBrightnessY;
        if (fade) {
            // Uniform tint and fade through GL_CONSTANT_COLOR (the 1.7.10 equivalent of
            // CastingItemRenderTypeBuffer). Depth test stays enabled so the model sorts its own faces.
            GL11.glEnable(GL11.GL_BLEND);
            GL14.glBlendColor(r * alpha, g * alpha, b * alpha, alpha);
            GL11.glBlendFunc(0x8001, 0x8004);
            // full-bright so the hot tint glows instead of being dimmed by world light
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240f, 240f);
        }
        RenderItem.renderInFrame = true;
        RenderManager.instance.renderEntityWithPosYaw(entityitem, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F);
        RenderItem.renderInFrame = false;
        if (fade) {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevBrightnessX, prevBrightnessY);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_BLEND);
        }
    }
}
