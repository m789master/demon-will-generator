package com.ctnhmana.gtnh.blocks;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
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
 * Meta 复用血魔法 1 原生 BloodRune 编号：
 * 0=空白, 1=速度, 2=效率, 3=牺牲, 4=自祭, 5=位移, 6=增容, 7=超容, 8=宝珠, 9=加速, 10=充能
 */
public class BlockReinforcedBloodRune extends BloodRune {

    public static final int MAX_META = 10;
    private static final int REINFORCED_TINT = 0xFFD0A0; // 淡淡的暗金高亮色调，便于与 T1 符文区分

    public BlockReinforcedBloodRune() {
        super();
        setBlockName("reinforcedBloodRune");
        setHardness(3.0F);
        setResistance(10.0F);
    }

    @Override
    public int getRuneEffect(int meta) {
        return meta;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister iconRegister) {
        // 复用原生 BloodRune 贴图，开箱即用无紫黑块；若需独立贴图可在此替换为自定义路径
        super.registerBlockIcons(iconRegister);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        Block vanillaRune = GameRegistry.findBlock("AWWayofTime", "AlchemicalWizardrybloodRune");
        if (vanillaRune != null && vanillaRune != this) {
            return vanillaRune.getIcon(side, meta);
        }
        return super.getIcon(side, meta);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getRenderColor(int meta) {
        return REINFORCED_TINT;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int colorMultiplier(IBlockAccess world, int x, int y, int z) {
        return REINFORCED_TINT;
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
