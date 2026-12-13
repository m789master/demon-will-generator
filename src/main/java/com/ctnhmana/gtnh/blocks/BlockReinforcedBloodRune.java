package com.ctnhmana.gtnh.blocks;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;

import WayofTime.alchemicalWizardry.common.block.BloodRune;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * 1.7.10 强化血之符文（T2 符文），在恶魔意志发电机中每块计为 2 级符文。
 *
 * 本方块 Meta 编号（与 getRuneEffect 返回值一致）：
 * 0=空白, 1=速度, 2=效率, 3=牺牲, 4=自祭, 5=位移, 6=增容, 7=超容, 8=宝珠, 9=加速, 10=充能
 */
public class BlockReinforcedBloodRune extends BloodRune {

    public static final int MAX_META = 10;

    // 每种强化符文的专属亮色色调，配合微发光与普通 T1 符文清晰区分
    private static final int[] RUNE_TINTS = new int[] {
        0xE8D8B8, // 0 空白：暖金石
        0x88E5FF, // 1 速度：天青流光
        0xA8FFA8, // 2 效率：翠绿光
        0xFF6E6E, // 3 牺牲：炽血红
        0xFF9A6E, // 4 自祭：绯橙红
        0x9AB4FF, // 5 位移：虚空蓝
        0xFFDF66, // 6 增容：琥珀金
        0xF088FF, // 7 超容：魔能紫金
        0xFF70C8, // 8 宝珠：魂网粉金
        0x78FFD2, // 9 加速：碧青光
        0xFFD266  // 10 充能：充能金
    };

    public BlockReinforcedBloodRune() {
        super();
        setBlockName("reinforcedBloodRune");
        setHardness(3.0F);
        setResistance(10.0F);
        setLightLevel(0.45F);
    }

    /**
     * 按 Blood Magic 1.7.10 真实注册名返回对应的原生 T1 符文方块。
     */
    public static Block getVanillaRuneBlock(int reinforcedMeta) {
        String blockName;
        switch (reinforcedMeta) {
            case 1:
                blockName = "speedRune";
                break;
            case 2:
                blockName = "efficiencyRune";
                break;
            case 3:
                blockName = "runeOfSacrifice";
                break;
            case 4:
                blockName = "runeOfSelfSacrifice";
                break;
            default:
                blockName = "AlchemicalWizardrybloodRune";
                break;
        }
        Block b = GameRegistry.findBlock("AWWayofTime", blockName);
        if (b == null) {
            b = GameRegistry.findBlock("AWWayofTime", "AlchemicalWizardrybloodRune");
        }
        return b != null ? b : Blocks.stonebrick;
    }

    /**
     * 按 Blood Magic 1.7.10 真实 metadata 返回对应的原生 T1 符文 meta：
     * AlchemicalWizardrybloodRune: 0=空白, 1=增容, 2=位移, 3=宝珠, 4=超容, 5=加速
     */
    public static int getVanillaRuneMeta(int reinforcedMeta) {
        switch (reinforcedMeta) {
            case 5: // 位移
                return 2;
            case 6: // 增容
                return 1;
            case 7: // 超容
                return 4;
            case 8: // 宝珠
                return 3;
            case 9: // 加速
                return 5;
            case 10: // 充能（1.7.10 无独立充能符文，复用超容花纹）
                return 4;
            default: // 0=空白, 1=速度, 2=效率, 3=牺牲, 4=自祭（后四者为独立方块，meta 均为 0）
                return 0;
        }
    }

    /**
     * 获取与强化符文 meta 对应的原生 Blood Magic 1.7.10 物品堆。
     */
    public static ItemStack getVanillaRuneStack(int reinforcedMeta, int count) {
        return new ItemStack(getVanillaRuneBlock(reinforcedMeta), count, getVanillaRuneMeta(reinforcedMeta));
    }

    public static int getTintForMeta(int meta) {
        if (meta < 0 || meta >= RUNE_TINTS.length) {
            return RUNE_TINTS[0];
        }
        return RUNE_TINTS[meta];
    }

    @Override
    public int getRuneEffect(int meta) {
        return meta;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister iconRegister) {
        super.registerBlockIcons(iconRegister);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        Block vanillaRune = getVanillaRuneBlock(meta);
        if (vanillaRune != null && vanillaRune != this) {
            return vanillaRune.getIcon(side, getVanillaRuneMeta(meta));
        }
        return super.getIcon(side, 0);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getRenderColor(int meta) {
        return getTintForMeta(meta);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int colorMultiplier(IBlockAccess world, int x, int y, int z) {
        int meta = world.getBlockMetadata(x, y, z);
        return getTintForMeta(meta);
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("unchecked")
    public void getSubBlocks(Item item, CreativeTabs tab, List list) {
        for (int meta = 0; meta <= MAX_META; meta++) {
            list.add(new ItemStack(item, 1, meta));
        }
    }
}
