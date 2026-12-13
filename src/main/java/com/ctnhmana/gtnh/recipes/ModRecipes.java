package com.ctnhmana.gtnh.recipes;

import static gregtech.api.recipe.RecipeMaps.assemblerRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.ctnhmana.gtnh.DemonWillMod;
import com.ctnhmana.gtnh.blocks.BlockReinforcedBloodRune;

import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTUtility;

/**
 * 注册强化血之符文（T2）与恶魔意志发电机控制器的配方。
 * 所有配方均内置了跨模组物品安全查找，方便按你的 GTNH 存档阶段自由调整电压和材料。
 */
public final class ModRecipes {

    private ModRecipes() {}

    public static void registerRecipes() {
        registerReinforcedRuneRecipes();
        registerControllerRecipe();
    }

    private static void registerReinforcedRuneRecipes() {
        Block vanillaRuneBlock = GameRegistry.findBlock("AWWayofTime", "AlchemicalWizardrybloodRune");
        if (vanillaRuneBlock == null || DemonWillMod.reinforcedBloodRuneBlock == null) {
            DemonWillMod.LOG.warn("BloodMagic BloodRune block not found; skipping Reinforced Blood Rune recipes.");
            return;
        }

        // 血魔法恶魔石板（Demonic Slate）；若未找到则回退到注魔石板 / 红石块
        Item slateItem = GameRegistry.findItem("AWWayofTime", "demonicSlate");
        if (slateItem == null) {
            slateItem = GameRegistry.findItem("AWWayofTime", "imbuedSlate");
        }
        ItemStack slateStack = slateItem != null ? new ItemStack(slateItem, 4) : new ItemStack(Blocks.redstone_block, 4);
        ItemStack singleSlate = slateItem != null ? new ItemStack(slateItem, 1) : new ItemStack(Items.redstone, 1);

        Fluid lifeEssence = FluidRegistry.getFluid("lifeessence");
        FluidStack bloodInput = lifeEssence != null
            ? new FluidStack(lifeEssence, 4000)
            : Materials.Redstone.getMolten(576);

        ItemStack metalPlate = GTOreDictUnificator.get(OrePrefixes.plate, Materials.TungstenSteel, 2L);

        for (int meta = 0; meta <= BlockReinforcedBloodRune.MAX_META; meta++) {
            ItemStack baseRune4 = new ItemStack(vanillaRuneBlock, 4, meta);
            ItemStack baseRune1 = new ItemStack(vanillaRuneBlock, 1, meta);
            ItemStack outputRune = new ItemStack(DemonWillMod.reinforcedBloodRuneBlock, 1, meta);

            // 1) GT 组装机主配方（IV 级，4x 普通对应符文 + 4x 恶魔石板 + 2x 钨钢板 + 4000mB 生命源质 -> 1x 强化符文）
            GTValues.RA.stdBuilder()
                .itemInputs(baseRune4, slateStack.copy(), metalPlate.copy(), GTUtility.getIntegratedCircuit(2))
                .fluidInputs(bloodInput.copy())
                .itemOutputs(outputRune.copy())
                .duration(15 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(assemblerRecipes);

            // 2) 可选工作台兜底配方（四周 4 块普通符文 + 四角恶魔石板 + 中心红石块）
            if (DemonWillMod.enableCraftingTableFallback) {
                GameRegistry.addShapedRecipe(
                    outputRune.copy(),
                    "SRS",
                    "RBR",
                    "SRS",
                    'R', baseRune1,
                    'S', singleSlate,
                    'B', Blocks.redstone_block);
            }
        }
    }

    private static void registerControllerRecipe() {
        if (DemonWillMod.demonWillGeneratorController == null) {
            return;
        }

        Block largeBloodBrick = GameRegistry.findBlock("AWWayofTime", "largeBloodStoneBrick");
        Item masterOrb = GameRegistry.findItem("AWWayofTime", "masterBloodOrb");
        Fluid lifeEssence = FluidRegistry.getFluid("lifeessence");

        ItemStack brickStack = largeBloodBrick != null
            ? new ItemStack(largeBloodBrick, 16)
            : new ItemStack(Blocks.nether_brick, 16);
        ItemStack orbStack = masterOrb != null
            ? new ItemStack(masterOrb, 1)
            : new ItemStack(Items.nether_star, 4);
        ItemStack reinforcedCapacityRune = new ItemStack(DemonWillMod.reinforcedBloodRuneBlock, 4, 7);
        FluidStack bloodInput = lifeEssence != null
            ? new FluidStack(lifeEssence, 16000)
            : Materials.Redstone.getMolten(2304);

        // GT 组装机控制器配方（LuV 级，可按存档阶段自行调整）
        GTValues.RA.stdBuilder()
            .itemInputs(
                ItemList.Hull_LuV.get(1L),
                brickStack,
                orbStack,
                reinforcedCapacityRune,
                GTOreDictUnificator.get(OrePrefixes.circuit, Materials.LuV, 4L),
                ItemList.Field_Generator_LuV.get(2L))
            .fluidInputs(bloodInput)
            .itemOutputs(DemonWillMod.demonWillGeneratorController.copy())
            .duration(60 * SECONDS)
            .eut(TierEU.RECIPE_LuV)
            .addTo(assemblerRecipes);
    }
}
