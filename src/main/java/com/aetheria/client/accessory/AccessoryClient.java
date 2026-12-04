package com.aetheria.client.accessory;

import com.aetheria.accessory.Accessories;
import com.aetheria.accessory.MaskPayload;
import com.aetheria.accessory.OpenAccessoriesPayload;
import com.aetheria.gear.GemGear;
import com.aetheria.mixin.HandledScreenAccessor;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import java.util.HashMap;
import java.util.Map;

/**
 * Lado cliente dos anéis e máscaras: segurar a tecla de acessórios (Alt esquerdo por padrão) enquanto aperta a tecla do inventário
 * abre a tela de acessórios; a tecla do inventário sozinha continua abrindo o inventário normal. Um botão de joia no
 * inventário faz o mesmo. As máscaras usadas pelos outros chegam por MaskPayload e são desenhadas sobre o rosto deles.
 */
@Environment(EnvType.CLIENT)
public final class AccessoryClient {
    private static final Map<Integer,Item> MASKS=new HashMap<>();
    public static KeyBinding modifier;

    public static Item mask(int entity){return MASKS.get(entity);}
    public static void open(){ClientPlayNetworking.send(new OpenAccessoriesPayload());}

    public static void init(){
        HandledScreens.register(Accessories.SCREEN,AccessoryScreen::new);
        modifier=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aetheria.accessories",InputUtil.Type.KEYSYM,org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_ALT,"category.aetheria"));
        // Roda antes de o jogo ler a tecla do inventário neste tick: com o modificador pressionado, o aperto é nosso.
        ClientTickEvents.START_CLIENT_TICK.register(c->{
            if(c.player==null||c.currentScreen!=null||!modifier.isPressed())return;
            boolean pressed=false;while(c.options.inventoryKey.wasPressed())pressed=true;
            if(pressed)open();
        });
        ClientPlayNetworking.registerGlobalReceiver(MaskPayload.ID,(p,ctx)->ctx.client().execute(()->{if(p.mask().isEmpty())MASKS.remove(p.entity());else MASKS.put(p.entity(),p.mask().getItem());}));
        ClientPlayConnectionEvents.DISCONNECT.register((h,c)->MASKS.clear());
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type,renderer,helper,context)->{
            if(renderer instanceof PlayerEntityRenderer player)helper.register(new MaskFeature(player));});
        ScreenEvents.AFTER_INIT.register((client,screen,w,h)->{
            if(screen instanceof InventoryScreen inv)Screens.getButtons(screen).add(new RingButton(inv));});
        ItemTooltipCallback.EVENT.register((stack,context,type,lines)->{
            var gem=GemGear.material(stack.getItem());
            if(gem!=null&&stack.getItem() instanceof ArmorItem){
                lines.add(Text.translatable("gear.aetheria.set_title."+gem.id).formatted(Formatting.AQUA));
                lines.add(Text.literal("  ").append(Text.translatable("gear.aetheria.set."+gem.id)).formatted(Formatting.DARK_AQUA));}
        });
    }

    /** Um pequeno botão de joia ao lado da grade de crafting que abre os anéis e a máscara. */
    private static final class RingButton extends ClickableWidget {
        private final InventoryScreen screen;
        RingButton(InventoryScreen screen){super(0,0,18,18,Text.translatable("screen.aetheria.accessories"));this.screen=screen;
            setTooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.translatable("screen.aetheria.accessories.button",modifier.getBoundKeyLocalizedText(),MinecraftClient.getInstance().options.inventoryKey.getBoundKeyLocalizedText())));}
        @Override protected void renderWidget(DrawContext c,int mx,int my,float delta){
            // Acompanha o painel quando o livro de receitas o empurra para o lado.
            var at=(HandledScreenAccessor)screen;setX(at.aetheria$x()+151);setY(at.aetheria$y()+61);
            int x=getX(),y=getY();boolean hover=isHovered();
            c.fill(x,y,x+18,y+18,0xFF8A6418);c.fill(x+1,y+1,x+18,y+18,0xFFD8A93A);c.fill(x+1,y+1,x+17,y+17,hover?0xFF5A2440:0xFF3A1428);
            c.drawItem(new ItemStack(Accessories.ITEMS.get("ring_strength")),x+1,y+1);
        }
        @Override public void onClick(double mx,double my){open();}
        @Override protected void appendClickableNarrations(NarrationMessageBuilder b){appendDefaultNarrations(b);}
    }
    private AccessoryClient(){}
}
