package tconstruct.library.tools;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;

import tconstruct.library.util.AoEExclusionList;
import tconstruct.library.util.BlockSideHitListener;
import tconstruct.util.config.PHConstruct;

public abstract class AOEHarvestTool extends HarvestTool {

    public int breakRadius;
    public int breakDepth;

    public AOEHarvestTool(int baseDamage, int breakRadius, int breakDepth) {
        super(baseDamage);

        this.breakRadius = breakRadius;
        this.breakDepth = breakDepth;
    }

    protected String getAOEToolName() {
        return "tool." + getToolName().toLowerCase();
    }

    @Override
    public boolean onBlockStartBreak(ItemStack stack, int x, int y, int z, EntityPlayer player) {
        if (player.worldObj.isRemote) return super.onBlockStartBreak(stack, x, y, z, player);

        // only effective materials matter. We don't want to aoe when breaking dirt with a hammer.
        String toolName = "tool." + getAOEToolName().toLowerCase();
        Block block = player.worldObj.getBlock(x, y, z);
        int meta = player.worldObj.getBlockMetadata(x, y, z);
        if (block == null || !isEffective(block, meta) || !stack.hasTagCompound())
            return super.onBlockStartBreak(stack, x, y, z, player);

        // tool broken?
        NBTTagCompound toolTags = stack.getTagCompound().getCompoundTag("InfiTool");
        if (toolTags == null || toolTags.getBoolean("Broken")) return super.onBlockStartBreak(stack, x, y, z, player);

        if (player.isSneaking()) return super.onBlockStartBreak(stack, x, y, z, player);

        int sideHit = BlockSideHitListener.getSideHit(player);

        // Width++ expands horizontally by 1 on each side; Height++ adds +2 height (centered by default, or shifted
        // upward on walls when configured so eye-level mining keeps the tunnel floor aligned with the player's feet).
        boolean hasWidth = toolTags.getBoolean("Width++");
        boolean hasHeight = toolTags.getBoolean("Height++");
        int widthRange = breakRadius + (hasWidth ? 1 : 0);
        int heightRange = breakRadius + (hasHeight ? 1 : 0);

        // we successfully destroyed a block. time to do AOE!
        int xMin = -widthRange, xMax = widthRange;
        int yMin = hasHeight && PHConstruct.shiftHeightExpanderUp ? -breakRadius : -heightRange;
        int yMax = hasHeight && PHConstruct.shiftHeightExpanderUp ? breakRadius + 2 : heightRange;
        int zMin = -breakDepth, zMax = breakDepth;
        switch (sideHit) {
            case 0:
            case 1: {
                // floor/ceiling: width sits perpendicular to the player's facing, height runs along it
                int facing = MathHelper.floor_double((player.rotationYaw * 4F) / 360F + 0.5D) & 3;
                boolean facingZ = facing == 0 || facing == 2;
                int xRange = facingZ ? widthRange : heightRange;
                int zRange = facingZ ? heightRange : widthRange;
                xMin = -xRange;
                xMax = xRange;
                yMin = -breakDepth;
                yMax = breakDepth;
                zMin = -zRange;
                zMax = zRange;
                break;
            }
            case 2:
            case 3:
                xMin = -widthRange;
                xMax = widthRange;
                zMin = -breakDepth;
                zMax = breakDepth;
                break;
            case 4:
            case 5:
                xMin = -breakDepth;
                xMax = breakDepth;
                zMin = -widthRange;
                zMax = widthRange;
                break;
        }

        for (int xPos = x + xMin; xPos <= x + xMax; xPos++)
            for (int yPos = y + yMin; yPos <= y + yMax; yPos++) for (int zPos = z + zMin; zPos <= z + zMax; zPos++) {
                // don't break the originally already broken block, duh
                if (xPos == x && yPos == y && zPos == z) continue;

                Block targetBlock = player.worldObj.getBlock(xPos, yPos, zPos);
                int targetMeta = player.worldObj.getBlockMetadata(xPos, yPos, zPos);

                if (!AoEExclusionList.isBlockExcluded(toolName, targetBlock, targetMeta)) {
                    if (!super.onBlockStartBreak(stack, xPos, yPos, zPos, player))
                        breakExtraBlock(player.worldObj, xPos, yPos, zPos, sideHit, player, x, y, z);
                }
            }

        return super.onBlockStartBreak(stack, x, y, z, player);
    }
}
