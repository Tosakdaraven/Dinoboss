package com.jason.dinoboss;

import com.jason.dinoboss.entity.TiranoDePedraEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(DinoBossMod.MODID)
public class DinoBossMod {
    public static final String MODID = "dinoboss";

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MODID);

    public static final RegistryObject<EntityType<TiranoDePedraEntity>> TIRANO_DE_PEDRA =
            ENTITIES.register("tirano_de_pedra", () -> EntityType.Builder
                    .of(TiranoDePedraEntity::new, MobCategory.MONSTER)
                    .sized(2.6F, 4.6F)
                    .clientTrackingRange(12)
                    .updateInterval(2)
                    .fireImmune()
                    .build("tirano_de_pedra"));

    public static final RegistryObject<Item> TIRANO_SPAWN_EGG =
            ITEMS.register("tirano_de_pedra_spawn_egg", () -> new ForgeSpawnEggItem(
                    TIRANO_DE_PEDRA, 0x2E3B37, 0xFF7A00,
                    new Item.Properties()));

    public DinoBossMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(this::onAttributeCreation);
        modBus.addListener(this::onCreativeTab);
    }

    private void onAttributeCreation(EntityAttributeCreationEvent event) {
        event.put(TIRANO_DE_PEDRA.get(), TiranoDePedraEntity.createAttributes().build());
    }

    private void onCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(TIRANO_SPAWN_EGG);
        }
    }
}
