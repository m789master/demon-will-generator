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

public final class ModRecipes {

    private ModRecipes() {}

    public static void registerRecipes() {
        registerReinforcedRuneRecipes();
        registerControllerRecipe();
    }

    private static void registerReinforcedRuneRecipes() {
        if (DemonWillMod.reinforcedBloodRuneBlock == null) {
            return;
        }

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
            // 使用真实 1.7.10 Blood Magic 符文方块与 meta 作为配方输入
            ItemStack baseRune4 = BlockReinforcedBloodRune.getVanillaRuneStack(meta, 4);
            ItemStack baseRune1 = BlockReinforcedBloodRune.getVanillaRuneStack(meta, 1);
            ItemStack outputRune = new ItemStack(DemonWillMod.reinforcedBloodRuneBlock, 1, meta);

            // 1) GT 组装机主配方（IV 级）
            GTValues.RA.stdBuilder()
                .itemInputs(baseRune4, slateStack.copy(), metalPlate.copy(), GTUtility.getIntegratedCircuit(2))
                .fluidInputs(bloodInput.copy())
                .itemOutputs(outputRune.copy())
                .duration(15 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(assemblerRecipes);

            // 2) 可选工作台兜底配方（避免 meta 10 与 meta 7 冲突，meta 10 仅走组装机）
            if (DemonWillMod.enableCraftingTableFallback && meta <= 9) {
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
        ItemStack reinforcedAugmentedRune = new ItemStack(DemonWillMod.reinforcedBloodRuneBlock, 4, 7);
        FluidStack bloodInput = lifeEssence != null
            ? new FluidStack(lifeEssence, 16000)
            : Materials.Redstone.getMolten(2304);

        GTValues.RA.stdBuilder()
            .itemInputs(
                ItemList.Hull_LuV.get(1L),
                brickStack,
                orbStack,
                reinforcedAugmentedRune,
                GTOreDictUnificator.get(OrePrefixes.circuit, Materials.LuV, 4L),
                ItemList.Field_Generator_LuV.get(2L))
            .fluidInputs(bloodInput)
            .itemOutputs(DemonWillMod.demonWillGeneratorController.copy())
            .duration(60 * SECONDS)
            .eut(TierEU.RECIPE_LuV)
            .addTo(assemblerRecipes);
    }
}
