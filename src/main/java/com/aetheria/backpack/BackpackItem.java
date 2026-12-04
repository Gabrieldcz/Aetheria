package com.aetheria.backpack;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsage;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;
import java.util.List;

/**
 * Uma mochila: o conteúdo vive na pilha (o componente de contêiner vanilla, como numa caixa de shulker), então viaja com
 * ela por baús, drops e mortes. Use para abri-la; agache e use para colocá-la nas costas.
 */
public final class BackpackItem extends Item {
    private final BackpackTier tier;
    public BackpackItem(BackpackTier tier,Settings s){super(s);this.tier=tier;}
    public BackpackTier tier(){return tier;}

    /** Espaços que guardam alguma coisa. */
    public static int used(ItemStack s){var c=s.get(DataComponentTypes.CONTAINER);if(c==null)return 0;int n=0;for(var x:c.iterateNonEmpty())n++;return n;}

    @Override public TypedActionResult<ItemStack> use(World w,PlayerEntity p,Hand hand){
        var held=p.getStackInHand(hand);
        if(!w.isClient&&p instanceof ServerPlayerEntity sp){if(p.isSneaking()&&hand==Hand.MAIN_HAND)Backpacks.equipFromHand(sp);else Backpacks.openHand(sp,hand);}
        return TypedActionResult.success(held,w.isClient());
    }
    // Nunca dentro de outra mochila, de uma caixa de shulker ou de uma trouxa.
    @Override public boolean canBeNested(){return false;}
    // Queimada ou explodida no chão: o conteúdo se espalha, como de uma caixa de shulker.
    @Override public void onItemEntityDestroyed(ItemEntity e){
        var c=e.getStack().set(DataComponentTypes.CONTAINER,ContainerComponent.DEFAULT);
        if(c!=null)ItemUsage.spawnItemContents(e,c.iterateNonEmptyCopy());
    }
    // A mochila na mão muda a cada item movido enquanto está aberta; sem a animação de reequipar por isso.
    @Override public boolean allowComponentsUpdateAnimation(PlayerEntity p,Hand hand,ItemStack before,ItemStack after){return false;}
    @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){
        t.add(Text.translatable("backpack.aetheria.used",used(s),tier.slots()).formatted(Formatting.GRAY));
        t.add(Text.translatable("backpack.aetheria.hint").formatted(Formatting.DARK_GRAY));
    }
}
