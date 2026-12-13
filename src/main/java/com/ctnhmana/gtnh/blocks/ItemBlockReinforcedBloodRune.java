package com.ctnhmana.gtnh.blocks;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * 强化血之符文的 ItemBlock，负责多 meta 区分、本地化名称与悬浮 Tooltip。
 */
public class ItemBlockReinforcedBloodRune extends ItemBlock {

    public ItemBlockReinforcedBloodRune(Block block) {
        super(block);
        setHasSubtypes(true);
        setMaxDamage(0);
    }

    @Override
    public int getMetadata(int damage) {
        return damage;
    }

    @Override
    public String getUnlocalizedName(ItemStack stack) {
        int meta = stack != null ? stack.getItemDamage() : 0;
        if (meta < 0 || meta > BlockReinforcedBloodRune.MAX_META) {
            meta = 0;
        }
        return super.getUnlocalizedName() + "." + meta;
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("unchecked")
    public void addInformation(ItemStack stack, EntityPlayer player, List tooltip, boolean advanced) {
        tooltip.add(StatCollector.translateToLocal("tooltip.reinforcedBloodRune.tier"));
        int meta = stack != null ? stack.getItemDamage() : 0;
        String effectKey = "tooltip.reinforcedBloodRune.effect." + meta;
        if (StatCollector.canTranslate(effectKey)) {
            tooltip.add(StatCollector.translateToLocal(effectKey));
        }
    }
}
