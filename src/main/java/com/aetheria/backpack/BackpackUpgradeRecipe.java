package com.aetheria.backpack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.recipe.RawShapedRecipe;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.ShapedRecipe;
import net.minecraft.recipe.book.CraftingRecipeCategory;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.registry.RegistryWrapper;

/**
 * Uma receita com formato ("aetheria:backpack_upgrade", mesmo JSON de minecraft:crafting_shaped) cujo resultado herda o
 * conteúdo e o nome personalizado da mochila na grade: melhorar uma mochila mantém tudo o que está dentro.
 */
public final class BackpackUpgradeRecipe extends ShapedRecipe {
    private final RawShapedRecipe raw;private final ItemStack result;
    public BackpackUpgradeRecipe(String group,CraftingRecipeCategory category,RawShapedRecipe raw,ItemStack result,boolean notify){
        super(group,category,raw,result,notify);this.raw=raw;this.result=result;
    }
    @Override public ItemStack craft(CraftingRecipeInput input,RegistryWrapper.WrapperLookup lookup){
        var out=super.craft(input,lookup);
        for(int i=0;i<input.getSize();i++){var s=input.getStackInSlot(i);
            if(s.getItem() instanceof BackpackItem){
                var c=s.get(DataComponentTypes.CONTAINER);if(c!=null)out.set(DataComponentTypes.CONTAINER,c);
                var name=s.get(DataComponentTypes.CUSTOM_NAME);if(name!=null)out.set(DataComponentTypes.CUSTOM_NAME,name);
                break;}}
        return out;
    }
    @Override public RecipeSerializer<?> getSerializer(){return Backpacks.UPGRADE;}

    public static final class Serializer implements RecipeSerializer<BackpackUpgradeRecipe> {
        private static final MapCodec<BackpackUpgradeRecipe> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
            Codec.STRING.optionalFieldOf("group","").forGetter(ShapedRecipe::getGroup),
            CraftingRecipeCategory.CODEC.fieldOf("category").orElse(CraftingRecipeCategory.MISC).forGetter(ShapedRecipe::getCategory),
            RawShapedRecipe.CODEC.forGetter(r->r.raw),
            ItemStack.VALIDATED_CODEC.fieldOf("result").forGetter(r->r.result),
            Codec.BOOL.optionalFieldOf("show_notification",true).forGetter(ShapedRecipe::showNotification)
        ).apply(i,BackpackUpgradeRecipe::new));
        private static final PacketCodec<RegistryByteBuf,BackpackUpgradeRecipe> PACKET=PacketCodec.ofStatic(
            (buf,r)->{buf.writeString(r.getGroup());buf.writeEnumConstant(r.getCategory());RawShapedRecipe.PACKET_CODEC.encode(buf,r.raw);
                ItemStack.PACKET_CODEC.encode(buf,r.result);buf.writeBoolean(r.showNotification());},
            buf->new BackpackUpgradeRecipe(buf.readString(),buf.readEnumConstant(CraftingRecipeCategory.class),RawShapedRecipe.PACKET_CODEC.decode(buf),
                ItemStack.PACKET_CODEC.decode(buf),buf.readBoolean()));
        @Override public MapCodec<BackpackUpgradeRecipe> codec(){return CODEC;}
        @Override public PacketCodec<RegistryByteBuf,BackpackUpgradeRecipe> packetCodec(){return PACKET;}
    }
}
