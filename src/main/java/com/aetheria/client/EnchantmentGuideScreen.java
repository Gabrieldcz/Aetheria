package com.aetheria.client;

import com.aetheria.client.ui.*;
import net.fabricmc.api.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import java.util.List;

@Environment(EnvType.CLIENT)
public final class EnchantmentGuideScreen extends AetheriaScreen {
    private final ArsenalGuideScreen parent;
    /** As seis inscrições regionais, depois as quatro elementais (em página própria). */
    public static final List<String> IDS=List.of("rime_edge","venom_edge","star_sight","surefoot","divers_touch","steadfast","tectonic_edge","ember_brand","undertow","zephyr_stride");
    private static final int PER_PAGE=6;
    private int page;
    private static int pages(){return (IDS.size()+PER_PAGE-1)/PER_PAGE;}
    public EnchantmentGuideScreen(ArsenalGuideScreen parent){super("screen.aetheria.enchantment_guide",-1);this.parent=parent;}
    public void setPage(int p){page=Math.clamp(p,0,Math.max(0,pages()-1));}
    private static int accentFor(String id) {
        return switch (id) {
            case "tectonic_edge" -> 0xff000000 | com.aetheria.gear.ElementalGear.EARTH;
            case "ember_brand" -> 0xff000000 | com.aetheria.gear.ElementalGear.FIRE;
            case "undertow" -> 0xff000000 | com.aetheria.gear.ElementalGear.WATER;
            case "zephyr_stride" -> 0xff000000 | com.aetheria.gear.ElementalGear.AIR;
            default -> 0xff9B8057;
        };
    }
    @Override protected void renderPage(DrawContext c,int mx,int my,float delta){
        for(int n=0;n<PER_PAGE&&page*PER_PAGE+n<IDS.size();n++){
            int x=18+(n%2)*286,y=55+(n/2)*82;String id=IDS.get(page*PER_PAGE+n);
            int accent=accentFor(id);
            UiKit.card(c,x,y,278,76,accent);
            UiKit.text(c,textRenderer,Text.translatable("enchantment.aetheria."+id).getString()+" I–II",x+10,y+9,page>0?accent:UiKit.TEXT_GOLD);
            if(page>0){
                String slotTag=Text.translatable(id.equals("zephyr_stride")?"ui.aetheria.enchantment_slot.boots":"ui.aetheria.enchantment_slot.weapon").getString();
                UiKit.text(c,textRenderer,slotTag,x+268-textRenderer.getWidth(slotTag),y+9,UiKit.TEXT_MUTED);
            }
            UiKit.wrapped(c,textRenderer,Text.translatable("enchantment.aetheria."+id+".desc"),x+10,y+24,258,UiKit.TEXT);
        }
        UiKit.text(c,textRenderer,Text.translatable("ui.aetheria.enchantment_sources").getString(),28,305,UiKit.TEXT_MUTED);
        if(pages()>1)UiKit.button(c,378,300,94,20,Text.translatable("ui.aetheria.enchantment_page",page+1,pages()),UiKit.inside(mx,my,378,300,94,20),true);
        UiKit.button(c,478,300,90,20,Text.translatable("gui.back"),UiKit.inside(mx,my,478,300,90,20),true);
    }
    @Override protected boolean clickPage(double x,double y,int b){
        if(b==0&&pages()>1&&UiKit.inside(x,y,378,300,94,20)){page=(page+1)%pages();return true;}
        if(b==0&&UiKit.inside(x,y,478,300,90,20)){close();return true;}return false;
    }
    @Override public void close(){if(client!=null)client.setScreen(parent);}
    @Override protected Text footerText(){return Text.translatable("ui.aetheria.enchantment_footer");}
}
