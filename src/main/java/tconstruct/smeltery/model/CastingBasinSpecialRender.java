package tconstruct.smeltery.model;

import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import tconstruct.library.ItemBlocklike;
import tconstruct.smeltery.logic.CastingBasinLogic;

/* Special renderer, only used for drawing tools */

@SideOnly(Side.CLIENT)
public class CastingBasinSpecialRender extends TileEntitySpecialRenderer {

    @Override
    public void renderTileEntityAt(TileEntity logic, double var2, double var4, double var6, float var8) {
        this.render((CastingBasinLogic) logic, var2, var4, var6, var8);
    }

    public void render(CastingBasinLogic logic, double posX, double posY, double posZ, float var8) {
        GL11.glPushMatrix();
        float var10 = (float) (posX - 0.5F);
        float var11 = (float) (posY - 0.5F);
        float var12 = (float) (posZ - 0.5F);
        GL11.glTranslatef(var10, var11, var12);

        ItemStack stack = logic.getStackInSlot(0);
        if (stack != null) renderItem(logic, stack);

        stack = logic.getStackInSlot(1);
        if (stack != null) {
            renderItem(logic, stack);
        } else {
            int castingDelay = logic.getCastingDelay();
            int maxDelay = logic.getMaxCastingDelay();
            if (castingDelay > 0 && maxDelay > 0 && logic.getRenderOffset() == 0) {
                ItemStack output = logic.getRecipeOutput();
                if (output != null) {
                    // Basin stays opaque during cooling; the warm tint shows the heat.
                    CastingRenderHelper.CoolingTint tint = CastingRenderHelper
                            .computeCoolingTint(castingDelay, maxDelay);
                    renderCoolingItem(logic, output, tint);
                }
            }
        }

        GL11.glPopMatrix();
    }

    void renderItem(CastingBasinLogic logic, ItemStack stack) {
        renderItemInternal(logic, stack, false, 1f, 1f, 1f, 1f);
    }

    // Renders the cooling preview through the same entity render path as the finished item, so
    // position and size always match.
    void renderCoolingItem(CastingBasinLogic logic, ItemStack stack, CastingRenderHelper.CoolingTint tint) {
        renderItemInternal(logic, stack, true, tint.r, tint.g, tint.b, 1f);
    }

    private void renderItemInternal(CastingBasinLogic logic, ItemStack stack, boolean fade, float r, float g, float b,
            float alpha) {
        GL11.glPushMatrix();
        GL11.glTranslatef(1F, 0.675F, 1.0F);

        float rotationY = switch (logic.getRenderDirection()) {
            case 2 -> 90F;
            case 3 -> 270F;
            case 4 -> 180F;
            default -> 0F;
        };

        GL11.glRotatef(rotationY, 0F, 1F, 0F);
        GL11.glScalef(1.75F, 1.75F, 1.75F);

        if (stack.getItem() instanceof ItemBlock) {
            GL11.glScalef(1.6F, 1.6F, 1.6F);
            GL11.glTranslatef(0F, 0.045F, 0F);
        } else if (!(stack.getItem() instanceof ItemBlocklike)) {
            GL11.glRotatef(90F, 1F, 0F, 0F);
            GL11.glRotatef(90F, 0F, 0F, 1F);
            GL11.glScalef(0.75F, 0.75F, 0.75F);
            GL11.glTranslatef(0F, -0.235F, -0.36F);
        }

        CastingRenderHelper.renderItem(logic.getWorldObj(), stack, fade, r, g, b, alpha);

        GL11.glPopMatrix();
    }
}
