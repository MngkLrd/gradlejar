package dev.minemods.worldlogic.fauna.client;

import dev.minemods.worldlogic.fauna.client.VanillaAnimalEyesLayer.EyeLayout;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.horse.*;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import java.util.List;
import java.util.function.Function;

/** Applies the same size-based eye rule to common vanilla land animals. */
public final class FaunaVanillaEyes {
    private FaunaVanillaEyes(){}

    public static void addLayers(EntityRenderersEvent.AddLayers event){
        addQuadruped(event,EntityType.COW,EyeLayout.front(2.4f,-1.8f,-6f));
        addQuadruped(event,EntityType.SHEEP,EyeLayout.front(1.6f,-1.6f,-4f));
        addQuadruped(event,EntityType.PIG,EyeLayout.front(2.2f,-1f,-5f));
        addQuadruped(event,EntityType.GOAT,EyeLayout.front(1.6f,-1.8f,-6f));
        add(event,EntityType.CHICKEN,(ChickenModel<Chicken> m)->List.of(m.head),EyeLayout.front(1f,-3f,-2f));

        add(event,EntityType.WOLF,(WolfModel<Wolf> m)->List.of(m.head,m.realHead),EyeLayout.front(1.4f,-1f,-2f));
        add(event,EntityType.FOX,(FoxModel<Fox> m)->List.of(m.head),EyeLayout.front(1.5f,-1f,-4f));
        add(event,EntityType.RABBIT,(RabbitModel<Rabbit> m)->List.of(m.head),EyeLayout.front(1f,-.5f,-1f));
        add(event,EntityType.OCELOT,(OcelotModel<Ocelot> m)->List.of(m.head),EyeLayout.front(1.4f,-1.2f,-4f));
        add(event,EntityType.CAT,(OcelotModel<Cat> m)->List.of(m.head),EyeLayout.front(1.4f,-1.2f,-4f));

        add(event,EntityType.HORSE,(HorseModel<Horse> m)->List.of(m.headParts),EyeLayout.front(1.1f,-1.2f,-6f));
        add(event,EntityType.DONKEY,(HorseModel<Donkey> m)->List.of(m.headParts),EyeLayout.front(1.1f,-1.2f,-6f));
        add(event,EntityType.MULE,(HorseModel<Mule> m)->List.of(m.headParts),EyeLayout.front(1.1f,-1.2f,-6f));
        add(event,EntityType.LLAMA,(LlamaModel<Llama> m)->List.of(m.head),EyeLayout.front(1.2f,-1.5f,-5f));
        add(event,EntityType.TRADER_LLAMA,(LlamaModel<Llama> m)->List.of(m.head),EyeLayout.front(1.2f,-1.5f,-5f));
        add(event,EntityType.CAMEL,(CamelModel<Camel> m)->List.of(m.root(),m.root().getChild("head")),EyeLayout.sides(3f,-1.5f,-4f));

        addQuadruped(event,EntityType.POLAR_BEAR,EyeLayout.front(3f,-2f,-5f));
        addQuadruped(event,EntityType.PANDA,EyeLayout.front(2.5f,-1.5f,-5f));
        addQuadruped(event,EntityType.TURTLE,EyeLayout.front(1.8f,-1f,-4f));
    }

    private static <T extends LivingEntity> void addQuadruped(EntityRenderersEvent.AddLayers event,EntityType<T> type,EyeLayout layout){
        add(event,type,(QuadrupedModel<T> m)->List.of(m.head),layout);
    }

    private static <T extends LivingEntity,M extends EntityModel<T>> void add(
        EntityRenderersEvent.AddLayers event,EntityType<T> type,Function<M,List<ModelPart>> headChain,EyeLayout layout){
        EntityRenderer<?> renderer=event.getRenderer(type);
        if(!(renderer instanceof LivingEntityRenderer<?,?> raw))return;
        @SuppressWarnings("unchecked")
        LivingEntityRenderer<T,M> living=(LivingEntityRenderer<T,M>)raw;
        living.addLayer(new VanillaAnimalEyesLayer<>(living,headChain,layout));
    }
}
