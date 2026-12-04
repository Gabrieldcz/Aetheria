package com.aetheria.client;

import com.aetheria.arsenal.*;
import net.fabricmc.api.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.client.item.ModelPredicateProviderRegistry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Formatting;

@Environment(EnvType.CLIENT)
public final class ArsenalClient {
    public static void init() {
        var key=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aetheria.arsenal",InputUtil.Type.KEYSYM,org.lwjgl.glfw.GLFW.GLFW_KEY_N,"category.aetheria"));
        ClientTickEvents.END_CLIENT_TICK.register(c->{while(key.wasPressed())if(c.player!=null)c.setScreen(c.currentScreen instanceof ArsenalGuideScreen?null:new ArsenalGuideScreen());});
        for(var s:Arsenal.SPECS)if(s.kind().equals("bow"))bowPredicates(Arsenal.ITEMS.get(s.id()));
        // O vanilla registra pull/pulling só para Items.BOW; sem eles, os arcos de gema nunca trocam para os modelos puxados.
        for(var item:com.aetheria.gear.GemGear.GEAR.values())if(item instanceof net.minecraft.item.BowItem)bowPredicates(item);
        ItemTooltipCallback.EVENT.register((stack,context,type,lines)->{
            for(var enchantment:net.minecraft.enchantment.EnchantmentHelper.getEnchantments(stack).getEnchantments()){
                var id=enchantment.getKey().orElseThrow().getValue();
                if(id.getNamespace().equals("aetheria")&&EnchantmentGuideScreen.IDS.contains(id.getPath())){
                    for(var part:net.minecraft.client.MinecraftClient.getInstance().textRenderer.wrapLines(Text.translatable("enchantment.aetheria."+id.getPath()+".desc").formatted(Formatting.DARK_AQUA),260))lines.add(Text.literal(orderedString(part)).formatted(Formatting.DARK_AQUA));
                }
            }
            var s=Arsenal.spec(stack.getItem());if(s==null||!s.scales())return;
            int stat=s.kind().equals("sword")?ClientStats.get().strength():ClientStats.get().arcane();
            lines.add(Text.translatable("ui.aetheria.arsenal_current_power",String.format(java.util.Locale.ROOT,"%.1f",ArsenalRules.power(s.power(),stat))).formatted(Formatting.GOLD));
        });
    }
    private static void bowPredicates(net.minecraft.item.Item item){
        ModelPredicateProviderRegistry.register(item,Identifier.ofVanilla("pull"),(stack,w,e,seed)->e!=null&&e.getActiveItem()==stack?(stack.getMaxUseTime(e)-e.getItemUseTimeLeft())/20F:0);
        ModelPredicateProviderRegistry.register(item,Identifier.ofVanilla("pulling"),(stack,w,e,seed)->e!=null&&e.isUsingItem()&&e.getActiveItem()==stack?1:0);
    }
    private static String orderedString(net.minecraft.text.OrderedText text){var value=new StringBuilder();text.accept((i,style,codepoint)->{value.appendCodePoint(codepoint);return true;});return value.toString();}
    private ArsenalClient() { }
}
