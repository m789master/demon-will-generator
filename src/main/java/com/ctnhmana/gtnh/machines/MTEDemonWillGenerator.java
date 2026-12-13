package com.ctnhmana.gtnh.machines;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.*;
import static gregtech.api.enums.HatchElement.*;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import com.ctnhmana.gtnh.DemonWillMod;
import com.ctnhmana.gtnh.blocks.BlockReinforcedBloodRune;
import com.gtnewhorizon.structurelib.StructureLibAPI;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.AutoPlaceEnvironment;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;

import WayofTime.alchemicalWizardry.api.items.interfaces.IBloodOrb;
import WayofTime.alchemicalWizardry.api.soulNetwork.SoulNetworkHandler;
import WayofTime.alchemicalWizardry.common.block.BloodRune;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.render.TextureFactory;
import gregtech.api.util.GTUtility;
import gregtech.api.util.MultiblockTooltipBuilder;
import org.jetbrains.annotations.NotNull;

public class MTEDemonWillGenerator extends MTEExtendedPowerMultiBlockBase<MTEDemonWillGenerator>
    implements ISurvivalConstructable {

    // ======================== 核心固定常量 ========================
    private static final double BASE_GENERATION_EU = 256.0;
    private static final int BASE_DURATION_TICKS = 66;
    private static final double SPEED_DURATION_PER_RUNE = 0.1;
    private static final double ORB_LP_CAP_FRACTION = 0.01;
    private static final double ORB_LP_PER_RUNE_FRACTION = 0.001;
    private static final String BLOOD_FLUID_NAME = "lifeessence";
    private static final String RUNE_CHANNEL = "rune";

    // ======================== 33x54x33 结构偏移 ========================
    private static final String STRUCTURE_PIECE_MAIN = "main";
    // 48 = Robust Tungstensteel Machine Casing（暗紫黑金属外壳，契合血魔法黑曜风）
    private static final int CASING_INDEX = 48;
    private static final int OFFSET_X = 16;
    private static final int OFFSET_Y = 51;
    private static final int OFFSET_Z = 15;

    // 投影仪数字 1-10（普通） / 11-20（强化）对应的内部符文编号
    private static final int[] CHANNEL_TO_RUNE_META = new int[] {
        0, // 1 / 11 -> 空白
        1, // 2 / 12 -> 速度
        3, // 3 / 13 -> 牺牲
        4, // 4 / 14 -> 自我牺牲
        6, // 5 / 15 -> 增容
        7, // 6 / 16 -> 超容
        8, // 7 / 17 -> 宝珠
        2, // 8 / 18 -> 效率
        5, // 9 / 19 -> 位移
        9  // 10 / 20 -> 加速
    };

    public static Block REINFORCED_BLOOD_RUNE_BLOCK = null;

    // 符文总等级（普通血之符文 +1，强化血之符文 +2）
    private int speedRune = 0;
    private int capacityRune = 0;
    private int augmentedRune = 0;
    private int sacrificeRune = 0;
    private int orbRune = 0;
    private int totalRuneBlocks = 0;

    // 高安多安动力仓（16A/64A/256A/1024A+）、激光源仓、无线动力仓列表
    private final List<MTEHatch> mExtraDynamoHatches = new ArrayList<>();

    // 灵魂网络状态（控制器槽位 mInventory[1]）
    private String soulNetworkOwner = "";
    private int orbMaxEssence = 0;
    private int lastLpDeposited = 0;
    private long lastOutputEuPerTick = 0;

    private static IStructureDefinition<MTEDemonWillGenerator> STRUCTURE_DEFINITION = null;

    private static Block resolveBlock(String modId, String blockName, Block fallback) {
        Block b = GameRegistry.findBlock(modId, blockName);
        return b != null ? b : fallback;
    }

    @SafeVarargs
    private static IStructureElement<MTEDemonWillGenerator> chain(
        IStructureElement<MTEDemonWillGenerator>... elements) {
        return ofChain(elements);
    }

    /**
     * 将 GTCEu 1.20.1 的 33x54 aisle 数组无损转换为 StructureLib 坐标系。
     */
    private static String[][] convertGtceuAislesToStructureLib(String[][] gtceuAisles) {
        int depth = gtceuAisles.length;
        int height = gtceuAisles[0].length;
        String[][] result = new String[depth][height];
        for (int z = 0; z < depth; z++) {
            String[] srcAisle = gtceuAisles[depth - 1 - z];
            for (int y = 0; y < height; y++) {
                result[z][y] = srcAisle[height - 1 - y].replace('@', '~');
            }
        }
        return result;
    }

    /**
     * 根据 GT 全息投影仪调节的数字（1-10 普通符文，11-20 强化符文，>=21 默认强化超容）
     * 解析出目标符文方块与 meta。
     */
    private static ItemStack pickTargetRuneStack(ItemStack trigger) {
        int num = trigger != null ? trigger.stackSize : 1;
        if (num <= 0) {
            num = 1;
        }
        // >= 21 默认使用强化超容符文
        if (num > 20) {
            if (REINFORCED_BLOOD_RUNE_BLOCK != null) {
                return new ItemStack(REINFORCED_BLOOD_RUNE_BLOCK, 1, 7);
            }
            return BlockReinforcedBloodRune.getVanillaRuneStack(7, 1);
        }
        if (num >= 11) {
            int reinforcedMeta = CHANNEL_TO_RUNE_META[num - 11];
            if (REINFORCED_BLOOD_RUNE_BLOCK != null) {
                return new ItemStack(REINFORCED_BLOOD_RUNE_BLOCK, 1, reinforcedMeta);
            }
            return BlockReinforcedBloodRune.getVanillaRuneStack(reinforcedMeta, 1);
        }
        int vanillaLogicalMeta = CHANNEL_TO_RUNE_META[num - 1];
        return BlockReinforcedBloodRune.getVanillaRuneStack(vanillaLogicalMeta, 1);
    }

    /**
     * 自定义高安动力仓 / 激光源仓 / 无线动力仓结构元素：
     * 绕过 HatchElement.Dynamo 仅限 <=4A 的限制，兼容全部 GTNH 发电输出仓。
     */
    private static final IStructureElement<MTEDemonWillGenerator> ANY_DYNAMO_ELEMENT = new IStructureElement<MTEDemonWillGenerator>() {

        @Override
        public boolean check(MTEDemonWillGenerator t, World world, int x, int y, int z) {
            TileEntity te = world.getTileEntity(x, y, z);
            if (te == null || te.isInvalid() || !(te instanceof IGregTechTileEntity)) {
                return false;
            }
            IGregTechTileEntity gtTe = (IGregTechTileEntity) te;
            IMetaTileEntity mte = gtTe.getMetaTileEntity();
            if (!(mte instanceof MTEHatch)) {
                return false;
            }
            String className = mte.getClass().getSimpleName();
            if (!className.contains("Dynamo")) {
                return false;
            }
            MTEHatch hatch = (MTEHatch) mte;
            hatch.updateTexture(CASING_INDEX);
            t.addExtraDynamoHatch(hatch);
            return true;
        }

        @Override
        public boolean spawnHint(MTEDemonWillGenerator t, World world, int x, int y, int z, ItemStack trigger) {
            return false;
        }

        @Override
        public boolean placeBlock(MTEDemonWillGenerator t, World world, int x, int y, int z, ItemStack trigger) {
            return false;
        }

        @Override
        public BlocksToPlace getBlocksToPlace(MTEDemonWillGenerator t, World world, int x, int y, int z,
            ItemStack trigger, AutoPlaceEnvironment env) {
            return BlocksToPlace.create(new ItemStack(GregTechAPI.sBlockCasings4, 1, 0));
        }
    };

    /**
     * 支持 GT 投影仪数字调节（含子通道 "rune"）的符文结构元素：
     * - check: 接受任意 T1/T2 血魔法符文混搭并累加等级
     * - spawnHint / placeBlock / survivalPlaceBlock: 按投影仪数字精确预览并建造对应符文
     */
    private static final IStructureElement<MTEDemonWillGenerator> RUNE_ELEMENT = new IStructureElement<MTEDemonWillGenerator>() {

        @Override
        public boolean check(MTEDemonWillGenerator t, World world, int x, int y, int z) {
            Block block = world.getBlock(x, y, z);
            int meta = world.getBlockMetadata(x, y, z);
            return t.recordRune(block, meta);
        }

        @Override
        public boolean spawnHint(MTEDemonWillGenerator t, World world, int x, int y, int z, ItemStack trigger) {
            ItemStack target = pickTargetRuneStack(trigger);
            Block block = Block.getBlockFromItem(target.getItem());
            if (block == null) {
                block = Blocks.stonebrick;
            }
            StructureLibAPI.hintParticle(world, x, y, z, block, target.getItemDamage());
            return true;
        }

        @Override
        public boolean placeBlock(MTEDemonWillGenerator t, World world, int x, int y, int z, ItemStack trigger) {
            ItemStack target = pickTargetRuneStack(trigger);
            Block block = Block.getBlockFromItem(target.getItem());
            if (block == null) {
                return false;
            }
            return world.setBlock(x, y, z, block, target.getItemDamage(), 2);
        }

        @Override
        public PlaceResult survivalPlaceBlock(MTEDemonWillGenerator t, World world, int x, int y, int z,
            ItemStack trigger, AutoPlaceEnvironment env) {
            // 已有任意合法符文时跳过，避免重复替换
            if (t.getRuneTierWeight(world.getBlock(x, y, z)) > 0) {
                return PlaceResult.SKIP;
            }
            ItemStack target = pickTargetRuneStack(trigger);
            Block block = Block.getBlockFromItem(target.getItem());
            if (block == null) {
                return PlaceResult.REJECT;
            }
            return ofBlock(block, target.getItemDamage())
                .survivalPlaceBlock(t, world, x, y, z, trigger, env);
        }

        @Override
        public BlocksToPlace getBlocksToPlace(MTEDemonWillGenerator t, World world, int x, int y, int z,
            ItemStack trigger, AutoPlaceEnvironment env) {
            return BlocksToPlace.create(pickTargetRuneStack(trigger));
        }
    };

    @Override
    public IStructureDefinition<MTEDemonWillGenerator> getStructureDefinition() {
        if (STRUCTURE_DEFINITION == null) {
            Block bmLargeBloodBrick = resolveBlock("AWWayofTime", "largeBloodStoneBrick", Blocks.nether_brick);
            Block bmBloodBrick = resolveBlock("AWWayofTime", "bloodStoneBrick", Blocks.redstone_block);
            Block bmRitualStone = resolveBlock("AWWayofTime", "ritualStone", Blocks.obsidian);
            Block botaniaBifrost = resolveBlock("Botania", "bifrostPerm", Blocks.stained_glass);
            Block aeVibrantGlass = resolveBlock("appliedenergistics2", "tile.BlockQuartzLamp", Blocks.glowstone);

            // 暗红黑曜美化配色：chain 中第 1 项用于投影预览与自动建造，第 2 项向下兼容旧存档方块
            STRUCTURE_DEFINITION = StructureDefinition.<MTEDemonWillGenerator>builder()
                .addShape(
                    STRUCTURE_PIECE_MAIN,
                    convertGtceuAislesToStructureLib(DemonWillStructureData.RAW_GTCEU_AISLES))
                .addElement('B', ofBlockAnyMeta(Blocks.nether_brick_stairs))
                .addElement(
                    'C',
                    chain(ofBlock(Blocks.nether_brick_fence, 0), ofBlockAnyMeta(Blocks.cobblestone_wall)))
                .addElement('D', ofBlock(Blocks.nether_brick_fence, 0))
                .addElement(
                    'E',
                    chain(
                        ofBlock(bmRitualStone, 0),
                        ofBlock(Blocks.obsidian, 0),
                        ofBlock(Blocks.stained_hardened_clay, 15)))
                .addElement('F', ofBlock(Blocks.iron_bars, 0))
                .addElement('G', ofBlock(Blocks.stained_glass, 14))
                .addElement(
                    'H',
                    chain(ofBlock(Blocks.stone_slab, 6), ofBlockAnyMeta(Blocks.stone_slab)))
                .addElement(
                    'I',
                    chain(ofBlock(aeVibrantGlass, 0), ofBlockAnyMeta(Blocks.redstone_lamp), ofBlock(Blocks.glowstone, 0)))
                .addElement(
                    'J',
                    chain(ofBlock(Blocks.stone_slab, 6), ofBlockAnyMeta(Blocks.stone_slab)))
                .addElement(
                    'K',
                    chain(
                        ofBlock(bmBloodBrick, 0),
                        ofBlock(Blocks.redstone_block, 0),
                        ofBlock(Blocks.stained_hardened_clay, 14)))
                .addElement(
                    'L',
                    chain(ofBlockAnyMeta(Blocks.nether_brick_stairs), ofBlockAnyMeta(Blocks.stone_brick_stairs)))
                .addElement('M', ofBlock(bmLargeBloodBrick, 0))
                .addElement('N', withChannel(RUNE_CHANNEL, RUNE_ELEMENT))
                .addElement(
                    'O',
                    buildHatchAdder(MTEDemonWillGenerator.class)
                        .atLeast(InputHatch, Dynamo, Maintenance)
                        .casingIndex(CASING_INDEX)
                        .hint(1)
                        .buildAndChain(
                            ofBlock(GregTechAPI.sBlockCasings4, 0),
                            ofBlock(GregTechAPI.sBlockCasings2, 0),
                            ANY_DYNAMO_ELEMENT))
                .addElement('P', ofBlockAnyMeta(Blocks.nether_brick_stairs))
                .addElement('Q', ofBlock(Blocks.stained_glass_pane, 14))
                .addElement('R', ofBlock(Blocks.stained_glass_pane, 11))
                .addElement('S', ofBlock(botaniaBifrost, 0))
                .addElement('T', ofBlock(Blocks.stained_glass_pane, 1))
                .addElement(
                    'U',
                    chain(ofBlock(Blocks.obsidian, 0), ofBlock(Blocks.stained_hardened_clay, 7)))
                .addElement('V', ofBlock(aeVibrantGlass, 0))
                .addElement(
                    'W',
                    chain(ofBlock(bmRitualStone, 0), ofBlock(Blocks.obsidian, 0), ofBlock(Blocks.stained_hardened_clay, 10)))
                .addElement('X', ofBlock(Blocks.stained_glass, 10))
                .addElement('Y', ofBlock(Blocks.stained_glass, 7))
                .addElement('Z', ofBlock(bmBloodBrick, 0))
                .build();
        }
        return STRUCTURE_DEFINITION;
    }

    public MTEDemonWillGenerator(int aID, String aName, String aNameRegional) {
        super(aID, aName, aNameRegional);
    }

    public MTEDemonWillGenerator(String aName) {
        super(aName);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity aTileEntity) {
        return new MTEDemonWillGenerator(this.mName);
    }

    public void addExtraDynamoHatch(MTEHatch hatch) {
        if (hatch != null && !this.mExtraDynamoHatches.contains(hatch)) {
            this.mExtraDynamoHatches.add(hatch);
        }
    }

    private int getRuneTierWeight(Block block) {
        if (block == null) return 0;
        if (block instanceof BlockReinforcedBloodRune || block == REINFORCED_BLOOD_RUNE_BLOCK) {
            return 2;
        }
        if (block instanceof BloodRune) {
            return 1;
        }
        return 0;
    }

    public boolean recordRune(Block block, int meta) {
        int weight = getRuneTierWeight(block);
        if (weight <= 0) {
            return false;
        }
        this.totalRuneBlocks++;

        int effect = ((BloodRune) block).getRuneEffect(meta);
        switch (effect) {
            case 1:
                this.speedRune += weight;
                break;
            case 3:
            case 4:
                this.sacrificeRune += weight;
                break;
            case 6:
                this.capacityRune += weight;
                break;
            case 7:
                this.augmentedRune += weight;
                break;
            case 8:
                this.orbRune += weight;
                break;
            default:
                break;
        }
        return true;
    }

    @Override
    public boolean checkMachine(IGregTechTileEntity aBaseMetaTileEntity, ItemStack aStack) {
        this.speedRune = 0;
        this.capacityRune = 0;
        this.augmentedRune = 0;
        this.sacrificeRune = 0;
        this.orbRune = 0;
        this.totalRuneBlocks = 0;
        this.mExtraDynamoHatches.clear();

        if (!checkPiece(STRUCTURE_PIECE_MAIN, OFFSET_X, OFFSET_Y, OFFSET_Z)) {
            return false;
        }
        updateBloodOrbLink();
        return !this.mDynamoHatches.isEmpty() || !this.mExtraDynamoHatches.isEmpty();
    }

    private void updateBloodOrbLink() {
        this.soulNetworkOwner = "";
        this.orbMaxEssence = 0;

        ItemStack controllerSlot = getControllerSlot();
        if (controllerSlot != null && controllerSlot.getItem() instanceof IBloodOrb) {
            String owner = SoulNetworkHandler.getOwnerName(controllerSlot);
            if (owner != null && !owner.isEmpty()) {
                this.soulNetworkOwner = owner;
                this.orbMaxEssence = ((IBloodOrb) controllerSlot.getItem()).getMaxEssence();
            }
        }
    }

    private int getBloodCostPerSecond() {
        return (int) Math.round(1000.0 * (1.0 + 0.2 * this.sacrificeRune));
    }

    private long calculateNetEuPerTick(boolean depositLp) {
        double augmentedFactor = Math.pow(DemonWillMod.augmentedMultiplier, this.augmentedRune);
        double effectiveDifference = (DemonWillMod.fixedDifference + this.capacityRune) * augmentedFactor;
        double diffTerm = effectiveDifference * Math.log(effectiveDifference + 1.0);
        double boostRate = 2.0 + 0.2 * this.sacrificeRune;

        double grossEu = BASE_GENERATION_EU * DemonWillMod.fixedDiversity * diffTerm * boostRate;
        if (Double.isInfinite(grossEu) || Double.isNaN(grossEu) || grossEu > (double) Long.MAX_VALUE) {
            grossEu = (double) Long.MAX_VALUE;
        }

        if (this.soulNetworkOwner.isEmpty() || this.orbRune <= 0) {
            this.lastLpDeposited = 0;
            return (long) grossEu;
        }

        double lpFraction = Math.min(ORB_LP_CAP_FRACTION, ORB_LP_PER_RUNE_FRACTION * this.orbRune);
        if (depositLp && lpFraction > 0.0 && !getBaseMetaTileEntity().isClientSide()) {
            double rawLp = grossEu * lpFraction;
            int lpToAdd = rawLp >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.round(rawLp);
            if (lpToAdd > 0) {
                SoulNetworkHandler.addCurrentEssenceToMaximum(this.soulNetworkOwner, lpToAdd, this.orbMaxEssence);
                this.lastLpDeposited = lpToAdd;
            }
        }

        double netEu = grossEu * (1.0 - lpFraction);
        return netEu >= (double) Long.MAX_VALUE ? Long.MAX_VALUE : (long) netEu;
    }

    private boolean consumeBlood(int amountMb) {
        int remaining = amountMb;
        for (FluidStack fluid : getStoredFluids()) {
            if (fluid != null && fluid.getFluid() != null
                && BLOOD_FLUID_NAME.equalsIgnoreCase(fluid.getFluid().getName())
                && fluid.amount > 0) {
                int take = Math.min(fluid.amount, remaining);
                remaining -= take;
                if (remaining <= 0) break;
            }
        }
        if (remaining > 0) return false;

        remaining = amountMb;
        for (FluidStack fluid : getStoredFluids()) {
            if (fluid != null && fluid.getFluid() != null
                && BLOOD_FLUID_NAME.equalsIgnoreCase(fluid.getFluid().getName())
                && fluid.amount > 0) {
                int take = Math.min(fluid.amount, remaining);
                fluid.amount -= take;
                remaining -= take;
                if (remaining <= 0) break;
            }
        }
        return true;
    }

    private long pushEnergyToExtraDynamos(long euToPush) {
        if (euToPush <= 0 || this.mExtraDynamoHatches.isEmpty()) {
            return euToPush;
        }
        long remaining = euToPush;
        for (MTEHatch hatch : this.mExtraDynamoHatches) {
            if (remaining <= 0) break;
            if (hatch == null) continue;
            IGregTechTileEntity base = hatch.getBaseMetaTileEntity();
            if (base == null || (base instanceof TileEntity && ((TileEntity) base).isInvalid())) {
                continue;
            }

            long capacity = base.getEUCapacity();
            long stored = base.getStoredEU();
            long freeSpace = capacity - stored;
            if (freeSpace <= 0) continue;

            long transfer = Math.min(remaining, freeSpace);
            if (base.increaseStoredEnergyUnits(transfer, false)) {
                remaining -= transfer;
            }
        }
        return remaining;
    }

    @Override
    public @NotNull CheckRecipeResult checkProcessing() {
        updateBloodOrbLink();

        int duration = Math.max(
            20,
            (int) Math.round(BASE_DURATION_TICKS * (1.0 + this.speedRune * SPEED_DURATION_PER_RUNE)));
        int cycleBloodCost = Math.max(1, (int) Math.round(getBloodCostPerSecond() * (duration / 20.0)));
        if (!consumeBlood(cycleBloodCost)) {
            this.lastOutputEuPerTick = 0;
            return CheckRecipeResultRegistry.NO_FUEL_FOUND;
        }

        long netEuPerTick = calculateNetEuPerTick(true);
        this.lastOutputEuPerTick = netEuPerTick;
        this.lEUt = netEuPerTick;
        this.mMaxProgresstime = duration;
        this.mEfficiency = 10000;
        this.mEfficiencyIncrease = 10000;
        return CheckRecipeResultRegistry.GENERATING;
    }

    @Override
    public boolean onRunningTick(ItemStack aStack) {
        if (this.lEUt > 0) {
            long remaining = pushEnergyToExtraDynamos(this.lEUt);
            if (remaining > 0 && !this.mDynamoHatches.isEmpty()) {
                addEnergyOutputMultipleDynamos(remaining, true);
            }
        }
        return true;
    }

    @Override
    public String[] getInfoData() {
        int tier = GTUtility.getTier(this.lastOutputEuPerTick);
        String tierName = tier < GTValues.VN.length ? GTValues.VN[tier] : "MAX";
        return new String[] {
            StatCollector.translateToLocal("GT5U.multiblock.Progress") + ": "
                + EnumChatFormatting.GREEN + (mProgresstime / 20) + EnumChatFormatting.RESET + " s / "
                + EnumChatFormatting.YELLOW + (mMaxProgresstime / 20) + EnumChatFormatting.RESET + " s",
            "当前发电量: " + EnumChatFormatting.GOLD + String.format("%,d", this.lastOutputEuPerTick)
                + " EU/t (" + tierName + ")" + EnumChatFormatting.RESET,
            "耗血速率: " + EnumChatFormatting.RED + String.format("%,d", getBloodCostPerSecond())
                + " mB/s (生命源质)" + EnumChatFormatting.RESET,
            "已连接输出仓: 标准动力仓 " + this.mDynamoHatches.size()
                + " | 高安/激光/无线仓 " + this.mExtraDynamoHatches.size(),
            "锁定参数: 浓度差 = " + DemonWillMod.fixedDifference + " | 多样性 = " + DemonWillMod.fixedDiversity
                + " | 超容单级倍率 = " + DemonWillMod.augmentedMultiplier + "x",
            String.format("符文总等级（%d 块，强化符文计 2 级）: 速度 %d | 增容 %d | 超容 %d | 牺牲 %d | 宝珠 %d",
                totalRuneBlocks, speedRune, capacityRune, augmentedRune, sacrificeRune, orbRune),
            "灵魂网络: " + (soulNetworkOwner.isEmpty()
                ? EnumChatFormatting.GRAY + "未链接（控制器槽位放入已绑定宝珠）"
                : EnumChatFormatting.GREEN + "已链接 (" + soulNetworkOwner + ") 上周期 +"
                    + String.format("%,d", lastLpDeposited) + " LP")
        };
    }

    @Override
    public void saveNBTData(NBTTagCompound aNBT) {
        super.saveNBTData(aNBT);
        aNBT.setLong("lastOutputEuPerTick", this.lastOutputEuPerTick);
        aNBT.setInteger("lastLpDeposited", this.lastLpDeposited);
    }

    @Override
    public void loadNBTData(NBTTagCompound aNBT) {
        super.loadNBTData(aNBT);
        this.lastOutputEuPerTick = aNBT.getLong("lastOutputEuPerTick");
        this.lastLpDeposited = aNBT.getInteger("lastLpDeposited");
    }

    @Override
    protected MultiblockTooltipBuilder createTooltip() {
        final MultiblockTooltipBuilder tt = new MultiblockTooltipBuilder();
        tt.addMachineType("恶魔意志发电机")
            .addInfo("仅需输入液态生命源质即可运行；浓度差锁定 " + DemonWillMod.fixedDifference
                + "，多样性锁定 " + DemonWillMod.fixedDiversity)
            .addInfo("每级超容符文提供 " + DemonWillMod.augmentedMultiplier + "× 浓度差叠乘；强化符文每块计 2 级")
            .addInfo("耗血速率: 1000 × (1 + 0.2 × 牺牲等级) mB/s")
            .addInfo("公式: 256 × 多样性 × 有效差 × ln(有效差+1) × (2 + 0.2 × 牺牲)")
            .addInfo("支持任意安培多安动力仓、激光源仓与无线动力仓；控制器槽位放已绑定宝珠可转化 LP")
            .addInfo("§b投影终端调符文（Shift+滚轮 或 子通道 [rune]）：")
            .addInfo("§7  1-10 普通符文 | 11-20 对应强化符文 | >=21 强化超容")
            .addInfo("§7  1空白 2速度 3牺牲 4自祭 5增容 6超容 7宝珠 8效率 9位移 10加速")
            .beginStructureBlock(33, 54, 33, true)
            .addController("正面底座中心（第 3 层）")
            .addDynamoHatch("任意 O 位置（坚固钨钢机械方块，支持 1A~1024A+ / 激光 / 无线）")
            .addInputHatch("任意 O 位置（输入液态生命源质）")
            .addMaintenanceHatch("任意 O 位置")
            .toolTipFinisher("CTNH-Mana Port");
        return tt;
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity baseMetaTileEntity, ForgeDirection side,
        ForgeDirection facing, int colorIndex, boolean active, boolean redstoneLevel) {
        if (side == facing) {
            return new ITexture[] {
                Textures.BlockIcons.getCasingTextureForId(CASING_INDEX),
                TextureFactory.builder()
                    .addIcon(active ? Textures.BlockIcons.OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE_ACTIVE
                                    : Textures.BlockIcons.OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE)
                    .extFacing()
                    .build()
            };
        }
        return new ITexture[] { Textures.BlockIcons.getCasingTextureForId(CASING_INDEX) };
    }

    @Override
    public void construct(ItemStack stackSize, boolean hintsOnly) {
        buildPiece(STRUCTURE_PIECE_MAIN, stackSize, hintsOnly, OFFSET_X, OFFSET_Y, OFFSET_Z);
    }

    @Override
    public int survivalConstruct(ItemStack stackSize, int elementBudget, ISurvivalBuildEnvironment env) {
        if (mMachine) return -1;
        return survivalBuildPiece(
            STRUCTURE_PIECE_MAIN,
            stackSize,
            OFFSET_X,
            OFFSET_Y,
            OFFSET_Z,
            elementBudget,
            env,
            false,
            true);
    }

    @Override
    public boolean isCorrectMachinePart(ItemStack aStack) { return true; }
    @Override
    public int getMaxEfficiency(ItemStack aStack) { return 10000; }
    @Override
    public int getDamageToComponent(ItemStack aStack) { return 0; }
    @Override
    public boolean explodesOnComponentBreak(ItemStack aStack) { return false; }
}
