package com.ctnhmana.gtnh;

import java.io.File;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.config.Configuration;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.ctnhmana.gtnh.blocks.BlockReinforcedBloodRune;
import com.ctnhmana.gtnh.blocks.ItemBlockReinforcedBloodRune;
import com.ctnhmana.gtnh.machines.MTEDemonWillGenerator;
import com.ctnhmana.gtnh.recipes.ModRecipes;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.registry.GameRegistry;

@Mod(
    modid = DemonWillMod.MODID,
    name = DemonWillMod.NAME,
    version = DemonWillMod.VERSION,
    dependencies = "required-after:gregtech;required-after:structurelib;required-after:AWWayofTime;after:Botania;after:appliedenergistics2")
public class DemonWillMod {

    public static final String MODID = "demonwillgen";
    public static final String NAME = "Demon Will Generator Port";
    public static final String VERSION = "1.0.0";

    public static final Logger LOG = LogManager.getLogger(MODID);

    @Mod.Instance(MODID)
    public static DemonWillMod instance;

    @SidedProxy(
        clientSide = "com.ctnhmana.gtnh.ClientProxy",
        serverSide = "com.ctnhmana.gtnh.CommonProxy")
    public static CommonProxy proxy;

    // 已注册对象
    public static Block reinforcedBloodRuneBlock;
    public static ItemStack demonWillGeneratorController;

    // 配置文件参数（config/demonwillgen.cfg）
    public static int controllerMetaTileEntityId = 29999;
    public static double fixedDifference = 500.0;
    public static double fixedDiversity = 1.0;
    public static double augmentedMultiplier = 1.2;
    public static boolean enableCraftingTableFallback = true;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        loadConfig(event.getSuggestedConfigurationFile());

        reinforcedBloodRuneBlock = new BlockReinforcedBloodRune();
        GameRegistry.registerBlock(
            reinforcedBloodRuneBlock,
            ItemBlockReinforcedBloodRune.class,
            "reinforcedBloodRune");
        MTEDemonWillGenerator.REINFORCED_BLOOD_RUNE_BLOCK = reinforcedBloodRuneBlock;

        proxy.preInit(event);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        demonWillGeneratorController = new MTEDemonWillGenerator(
            controllerMetaTileEntityId,
            "multimachine.demonwillgenerator",
            "恶魔意志发电机（觉恋贴贴发电机）").getStackForm(1L);

        proxy.init(event);
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        ModRecipes.registerRecipes();
        proxy.postInit(event);
    }

    private void loadConfig(File configFile) {
        Configuration cfg = new Configuration(configFile);
        try {
            cfg.load();
            controllerMetaTileEntityId = cfg.getInt(
                "controllerMetaTileEntityId",
                "machine",
                29999,
                1,
                32766,
                "GT5u MetaTileEntity ID for the Demon Will Generator controller. Change if it conflicts with another GT addon.");
            fixedDifference = cfg.getFloat(
                "fixedDifference",
                "balance",
                500.0F,
                1.0F,
                1000000.0F,
                "Locked demon will concentration difference (default 500.0).");
            fixedDiversity = cfg.getFloat(
                "fixedDiversity",
                "balance",
                1.0F,
                0.01F,
                10.0F,
                "Locked diversity factor (1.0 = exact 5-will balance max, 1.44 = tooltip theoretical max).");
            augmentedMultiplier = cfg.getFloat(
                "augmentedMultiplier",
                "balance",
                1.2F,
                1.0F,
                5.0F,
                "Per-level multiplier granted by Augmented Capacity Runes (default 1.2x per level, T2 rune = 2 levels).");
            enableCraftingTableFallback = cfg.getBoolean(
                "enableCraftingTableFallback",
                "recipes",
                true,
                "If true, registers a shaped crafting table recipe for Reinforced Blood Runes in addition to GT Assembler recipes.");
        } finally {
            if (cfg.hasChanged()) {
                cfg.save();
            }
        }
    }
}
