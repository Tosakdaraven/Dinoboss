package com.jason.dinoboss;

import com.jason.dinoboss.arena.ArenaStoneItem;
import com.jason.dinoboss.entity.TiranoDePedraEntity;
import com.jason.dinoboss.network.DeathCutscenePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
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
                    .sized(2.45F, 4.7F) // v1.3.0: um pouquinho maior (modelo x1.12)
                    .clientTrackingRange(12)
                    .updateInterval(2)
                    .fireImmune()
                    .build("tirano_de_pedra"));

    public static final RegistryObject<Item> TIRANO_SPAWN_EGG =
            ITEMS.register("tirano_de_pedra_spawn_egg", () -> new ForgeSpawnEggItem(
                    TIRANO_DE_PEDRA, 0x2E3B37, 0xFF7A00,
                    new Item.Properties()));

    public static final RegistryObject<Item> ARENA_STONE =
            ITEMS.register("pedra_da_arena", () -> new ArenaStoneItem(
                    new Item.Properties().stacksTo(1)));

    /** Canal para as cutscenes (servidor -> cliente). */
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MODID, "main"), () -> "1", "1"::equals, "1"::equals);

    public DinoBossMod() {
        CHANNEL.registerMessage(0, DeathCutscenePacket.class,
                DeathCutscenePacket::encode, DeathCutscenePacket::decode,
                DeathCutscenePacket::handle);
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
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ARENA_STONE);
        }
    }
}
