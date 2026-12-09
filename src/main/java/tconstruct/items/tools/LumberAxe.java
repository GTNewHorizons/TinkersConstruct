package tconstruct.items.tools;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.Stack;
import java.util.WeakHashMap;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;

import com.google.common.collect.Lists;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gnu.trove.set.hash.THashSet;
import mantle.player.PlayerUtils;
import tconstruct.library.ActiveToolMod;
import tconstruct.library.TConstructRegistry;
import tconstruct.library.tools.AOEHarvestTool;
import tconstruct.library.tools.AbilityHelper;
import tconstruct.tools.TinkerTools;

public class LumberAxe extends AOEHarvestTool {

    public LumberAxe() {
        super(0, 1, 1);
        this.setUnlocalizedName("InfiTool.LumberAxe");
    }

    @Override
    protected String getAOEToolName() {
        return "lumberaxe";
    }

    @Override
    protected Material[] getEffectiveMaterials() {
        return materials;
    }

    @Override
    protected String getHarvestType() {
        return "axe";
    }

    @Override
    public float getRepairCost() {
        return 4.0f;
    }

    @Override
    public float getDurabilityModifier() {
        return 2.5f;
    }

    @Override
    public boolean onBlockDestroyed(ItemStack itemstack, World world, Block block, int x, int y, int z,
            EntityLivingBase player) {
        if (block != null && block.getMaterial() == Material.leaves) return false;

        return AbilityHelper.onBlockChanged(itemstack, world, block, x, y, z, player, random);
    }

    static Material[] materials = { Material.wood, Material.vine, Material.circuits, Material.cactus, Material.gourd };

    /* Lumber axe specific */

    /*
     * @Override public void onUpdate (ItemStack stack, World world, Entity entity, int par4, boolean par5) {
     * super.onUpdate(stack, world, entity, par4, par5); if (entity instanceof EntityPlayer) { EntityPlayer player =
     * (EntityPlayer) entity; ItemStack equipped = player.getCurrentEquippedItem(); if (equipped == stack) {
     * player.addPotionEffect(new PotionEffect(Potion.digSlowdown.id, 1, 1)); } } }
     */

    @Override
    public float breakSpeedModifier() {
        return 0.4f;
    }

    @Override
    public float stoneboundModifier() {
        return 216f;
    }

    @Override
    public boolean onBlockStartBreak(ItemStack stack, int x, int y, int z, EntityPlayer player) {
        if (!stack.hasTagCompound() || player.isSneaking()) return super.onBlockStartBreak(stack, x, y, z, player);

        World world = player.worldObj;
        final Block wood = world.getBlock(x, y, z);

        if (wood == null) return super.onBlockStartBreak(stack, x, y, z, player);

        Set<ChunkPosition> tree = null;
        if (wood.isWood(world, x, y, z) || wood.getMaterial() == Material.sponge) {
            tree = findTree(world, x, y, z);
            // the rest of a tree we could not finish has no leaves on top anymore
            if (tree == null && !world.isRemote) {
                Map<ChunkPosition, Long> unfinished = unfinished(world);
                if (unfinished.containsKey(new ChunkPosition(x, y, z))) {
                    tree = findTree(world, x, y, z, false);
                    tree.retainAll(unfinished.keySet());
                }
            }
        }
        if (tree != null) {
            // server only: in singleplayer a client task ran on the server thread
            if (!world.isRemote) {
                TreeChopTask chopper = new TreeChopTask(this, stack, new ChunkPosition(x, y, z), tree, player, 128);
                try {
                    FMLCommonHandler.instance().bus().register(chopper);
                } catch (LinkageError l) {
                    PlayerUtils.sendChatMessage(player, "Well, that's embarrassing, you missed!");
                    FMLLog.warning("Unable to spawn TreeChopTask due to LinkageError");
                }
            }
            // custom block breaking code, don't call vanilla code
            return true;
        }

        return super.onBlockStartBreak(stack, x, y, z, player);
    }

    public static boolean detectTree(World world, int pX, int pY, int pZ) {
        return findTree(world, pX, pY, pZ) != null;
    }

    /** Logs left when a chop stopped early, with the world time to forget them at. Server thread only. */
    private static final Map<World, Map<ChunkPosition, Long>> unfinishedLogs = new WeakHashMap<>();
    private static final int FORGET_AFTER_TICKS = 6000; // 5 minutes

    private static Map<ChunkPosition, Long> unfinished(World world) {
        Map<ChunkPosition, Long> logs = unfinishedLogs.computeIfAbsent(world, w -> new HashMap<>());
        long now = world.getTotalWorldTime();
        logs.values().removeIf(forgetAt -> forgetAt < now);
        return logs;
    }

    public static Set<ChunkPosition> findTree(World world, int pX, int pY, int pZ) {
        return findTree(world, pX, pY, pZ, true);
    }

    /** Returns the connected logs, or null if they are not a tree. */
    public static Set<ChunkPosition> findTree(World world, int pX, int pY, int pZ, boolean needLeaves) {
        Stack<ChunkPosition> candidates = new Stack<>();
        Set<ChunkPosition> wood = new HashSet<>();
        Set<ChunkPosition> nonWood = new HashSet<>();

        candidates.add(new ChunkPosition(pX, pY, pZ));

        while (!candidates.isEmpty()) {
            ChunkPosition candidate = candidates.pop();

            if (wood.contains(candidate) || nonWood.contains(candidate)) {
                continue;
            }

            int curX = candidate.chunkPosX, curY = candidate.chunkPosY, curZ = candidate.chunkPosZ;

            Block block = world.getBlock(curX, curY, curZ);
            if (block.isWood(world, curX, curY, curZ)) {
                for (int offX = 0; offX < 3; offX++) {
                    for (int offY = 0; offY < 2; offY++) {
                        for (int offZ = 0; offZ < 3; offZ++) {
                            ChunkPosition newCandidate = new ChunkPosition(
                                    curX - 1 + offX,
                                    curY + offY,
                                    curZ - 1 + offZ);
                            if (!(wood.contains(newCandidate) || nonWood.contains(newCandidate))) {
                                candidates.add(newCandidate);
                            }
                        }
                    }
                }
                wood.add(candidate);
            } else {
                nonWood.add(candidate);
            }

        }

        // not even one match, so there were no logs.
        if (wood.isEmpty()) {
            return null;
        }
        if (!needLeaves) {
            return wood;
        }

        ChunkPosition topmost = Collections.max(wood, Comparator.comparingInt((ChunkPosition a) -> a.chunkPosY));

        // check if there were enough leaves around the last position
        // pos now contains the block above the topmost log
        // we want at least 5 leaves in the surrounding 26 blocks
        int d = 3;
        int leaves = 0;
        for (int offX = 0; offX < d; offX++) {
            for (int offY = 0; offY < d; offY++) {
                for (int offZ = 0; offZ < d; offZ++) {
                    int xPos = topmost.chunkPosX - 1 + offX, yPos = topmost.chunkPosY - 1 + offY,
                            zPos = topmost.chunkPosZ - 1 + offZ;
                    Block leaf = world.getBlock(xPos, yPos, zPos);
                    if (leaf != null && leaf.isLeaves(world, xPos, yPos, zPos)) {
                        if (++leaves >= 5) {
                            return wood;
                        }
                    }
                }
            }
        }

        // not enough leaves. sorreh
        return null;
    }

    public static class TreeChopTask {

        public final World world;
        public final EntityPlayer player;
        public final AOEHarvestTool tool;
        public final ItemStack stack;
        public final int blocksPerTick;

        public final List<ChunkPosition> blocks;
        private int next = 0;

        public TreeChopTask(AOEHarvestTool tool, ItemStack stack, ChunkPosition start, EntityPlayer player,
                int blocksPerTick) {
            this.world = player.getEntityWorld();
            this.player = player;
            this.tool = tool;
            this.stack = stack;
            this.blocksPerTick = blocksPerTick;

            this.blocks = findLogs(start);
        }

        public TreeChopTask(AOEHarvestTool tool, ItemStack stack, ChunkPosition start, Collection<ChunkPosition> tree,
                EntityPlayer player, int blocksPerTick) {
            this.world = player.getEntityWorld();
            this.player = player;
            this.tool = tool;
            this.stack = stack;
            this.blocksPerTick = blocksPerTick;

            List<ChunkPosition> logs = new ArrayList<>(tree.size());
            for (ChunkPosition pos : tree) {
                if (isChoppable(pos.chunkPosX, pos.chunkPosY, pos.chunkPosZ)) {
                    logs.add(pos);
                }
            }
            logs.sort(
                    Comparator.comparingInt((ChunkPosition p) -> -p.chunkPosY).thenComparingInt(
                            p -> Math.abs(p.chunkPosX - start.chunkPosX) + Math.abs(p.chunkPosZ - start.chunkPosZ)));
            this.blocks = logs;
            unfinished(world).keySet().removeAll(logs);
        }

        private List<ChunkPosition> findLogs(ChunkPosition start) {
            List<ChunkPosition> logs = new ArrayList<>();
            Set<ChunkPosition> visited = new THashSet<>();
            Queue<ChunkPosition> queue = Lists.newLinkedList();
            queue.add(start);

            while (!queue.isEmpty()) {
                ChunkPosition pos = queue.remove();
                if (!visited.add(pos)) {
                    continue;
                }
                int x = pos.chunkPosX, y = pos.chunkPosY, z = pos.chunkPosZ;
                if (!isChoppable(x, y, z)) {
                    continue;
                }
                logs.add(pos);

                for (int offX = 0; offX < 3; offX++) {
                    for (int offY = 0; offY < 2; offY++) {
                        for (int offZ = 0; offZ < 3; offZ++) {
                            ChunkPosition neighbour = new ChunkPosition(x - 1 + offX, y + offY, z - 1 + offZ);
                            if (!visited.contains(neighbour)) {
                                queue.add(neighbour);
                            }
                        }
                    }
                }
            }

            // highest layer first
            logs.sort(Comparator.comparingInt((ChunkPosition p) -> p.chunkPosY).reversed());
            return logs;
        }

        private boolean isChoppable(int x, int y, int z) {
            Block block = world.getBlock(x, y, z);
            return block.isWood(world, x, y, z) && tool.isEffective(block, world.getBlockMetadata(x, y, z));
        }

        @SubscribeEvent
        public void onWorldTick(TickEvent.WorldTickEvent event) {
            if (event.side.isClient()) {
                finish();
                return;
            }
            // only if same dimension
            if (event.world.provider.dimensionId != world.provider.dimensionId) {
                return;
            }
            if (stack != player.getCurrentEquippedItem()) {
                // Player switched held item, we shouldn't proceed furthermore
                finish();
                return;
            }

            // setup
            int left = blocksPerTick;
            NBTTagCompound tags = stack.getTagCompound().getCompoundTag("InfiTool");

            // continue running
            ChunkPosition pos;
            while (left > 0) {
                // completely done or can't do our job anymore?!
                if (next >= blocks.size() || tags.getBoolean("Broken")) {
                    finish();
                    return;
                }

                pos = blocks.get(next++);
                int x = pos.chunkPosX, y = pos.chunkPosY, z = pos.chunkPosZ;

                // may have changed since the scan
                if (!isChoppable(x, y, z)) {
                    continue;
                }

                // break it, wooo!
                boolean cancelHarvest = false;
                for (ActiveToolMod mod : TConstructRegistry.activeModifiers) {
                    if (mod.beforeBlockBreak(tool, stack, x, y, z, player)) {
                        cancelHarvest = true;
                    }
                }
                if (!cancelHarvest) tool.breakExtraBlock(player.worldObj, x, y, z, 0, player, x, y, z);

                left--;
            }
        }

        private void finish() {
            // goodbye cruel world
            FMLCommonHandler.instance().bus().unregister(this);

            // remember what is left (tool broke or was switched), so it can still be chopped
            Map<ChunkPosition, Long> unfinished = unfinished(world);
            long forgetAt = world.getTotalWorldTime() + FORGET_AFTER_TICKS;
            for (ChunkPosition pos : blocks.subList(Math.min(next, blocks.size()), blocks.size())) {
                if (isChoppable(pos.chunkPosX, pos.chunkPosY, pos.chunkPosZ)) {
                    unfinished.put(pos, forgetAt);
                }
            }
        }
    }

    @Override
    public Item getHeadItem() {
        return TinkerTools.broadAxeHead;
    }

    @Override
    public Item getHandleItem() {
        return TinkerTools.toughRod;
    }

    @Override
    public Item getAccessoryItem() {
        return TinkerTools.largePlate;
    }

    @Override
    public Item getExtraItem() {
        return TinkerTools.toughBinding;
    }

    @Override
    public int getPartAmount() {
        return 4;
    }

    @Override
    public String getIconSuffix(int partType) {
        switch (partType) {
            case 0:
                return "_lumberaxe_head";
            case 1:
                return "_lumberaxe_head_broken";
            case 2:
                return "_lumberaxe_handle";
            case 3:
                return "_lumberaxe_shield";
            case 4:
                return "_lumberaxe_binding";
            default:
                return "";
        }
    }

    @Override
    public String getEffectSuffix() {
        return "_lumberaxe_effect";
    }

    @Override
    public String getDefaultFolder() {
        return "lumberaxe";
    }

    @Override
    public int durabilityTypeAccessory() {
        return 2;
    }

    @Override
    public int durabilityTypeExtra() {
        return 1;
    }
}
