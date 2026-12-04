package com.aetheria.client;

import com.aetheria.arsenal.*;
import com.aetheria.client.ui.*;
import com.aetheria.gear.ElementalGear;
import com.aetheria.util.ElementalGearRules;
import net.fabricmc.api.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import java.util.*;

/** Um guia de campo no jogo que cobre todo o arsenal original mais as 4 armas elementais forjadas. */
@Environment(EnvType.CLIENT)
public final class ArsenalGuideScreen extends AetheriaScreen {
    private static final int COLS = 11;

    private record ElemEntry(String id, String element, int color, float power, double cost, boolean mana,
                             int cooldown, double range, List<String> ingredients) {}

    public static final List<ElemEntry> ELEMENTAL_ENTRIES = List.of(
            new ElemEntry("tectonic_hammer", "earth", ElementalGear.EARTH, ElementalGearRules.HAMMER_SLAM,
                    ElementalGearRules.HAMMER_COST, false, ElementalGearRules.HAMMER_COOLDOWN, ElementalGearRules.HAMMER_RADIUS,
                    List.of("aetheria:essence_earth", "aetheria:essence_earth", "minecraft:iron_block", "minecraft:stick", "minecraft:stick")),
            new ElemEntry("ember_catalyst", "fire", ElementalGear.FIRE, ElementalGearRules.STAFF_BOLT,
                    ElementalGearRules.STAFF_COST, true, ElementalGearRules.STAFF_COOLDOWN, ElementalGearRules.STAFF_RANGE,
                    List.of("aetheria:essence_fire", "aetheria:essence_fire", "minecraft:blaze_rod", "minecraft:blaze_rod")),
            new ElemEntry("tide_trident", "water", ElementalGear.WATER, ElementalGearRules.TRIDENT_THRUST,
                    ElementalGearRules.TRIDENT_COST, false, ElementalGearRules.TRIDENT_COOLDOWN, ElementalGearRules.TRIDENT_REACH,
                    List.of("aetheria:essence_water", "aetheria:essence_water", "minecraft:prismarine_shard", "minecraft:stick", "minecraft:stick")),
            new ElemEntry("zephyr_blade", "air", ElementalGear.AIR, ElementalGearRules.BLADE_GUST,
                    ElementalGearRules.BLADE_COST, false, ElementalGearRules.BLADE_COOLDOWN, ElementalGearRules.BLADE_RADIUS,
                    List.of("aetheria:essence_air", "aetheria:essence_air", "minecraft:stick"))
    );

    public static int totalEntries() { return Arsenal.SPECS.size() + ELEMENTAL_ENTRIES.size(); }

    private int selected;
    private net.minecraft.entity.decoration.ArmorStandEntity mannequin;
    private String displayedFamily="";
    private float previewYaw=.28F;private boolean draggingPreview;
    public void previewAngle(float yaw){previewYaw=yaw;}
    public ArsenalGuideScreen(){super("screen.aetheria.arsenal",-1);}
    public void select(int index){selected=Math.clamp(index,0,totalEntries()-1);}

    private static Item itemAt(int i) {
        if (i < Arsenal.SPECS.size()) return Arsenal.ITEMS.get(Arsenal.SPECS.get(i).id());
        return ElementalGear.WEAPONS.get(ELEMENTAL_ENTRIES.get(i - Arsenal.SPECS.size()).element());
    }

    @Override protected void renderPage(DrawContext c,int mx,int my,float delta) {
        int total = totalEntries();
        for(int i=0;i<total;i++) {
            int x=18+(i%COLS)*51,y=57+(i/COLS)*27;
            boolean hover=UiKit.inside(mx,my,x,y,47,24);
            boolean elem = i >= Arsenal.SPECS.size();
            c.fill(x,y,x+47,y+24,i==selected?0xff564732:hover?0xff393A36:0xff25282A);
            if (elem) {
                int ec = 0xff000000 | ELEMENTAL_ENTRIES.get(i - Arsenal.SPECS.size()).color();
                c.fill(x, y, x + 47, y + 2, ec);
            }
            Item it = itemAt(i);
            if (it != null) c.drawItem(new ItemStack(it),x+15,y+4);
        }
        if (selected >= Arsenal.SPECS.size()) {
            var e = ELEMENTAL_ENTRIES.get(selected - Arsenal.SPECS.size());
            int accent = 0xff000000 | e.color();
            UiKit.card(c,18,200,564,118,accent);
            UiKit.text(c,textRenderer,Text.translatable("item.aetheria."+e.id()).getString(),28,209,accent);
            UiKit.button(c,449,204,123,17,Text.translatable("screen.aetheria.enchantment_guide"),UiKit.inside(mx,my,449,204,123,17),true);
            UiKit.wrapped(c,textRenderer,Text.translatable("item.aetheria."+e.id()+".passive"),28,223,540,UiKit.TEXT);
            UiKit.wrapped(c,textRenderer,Text.translatable("item.aetheria."+e.id()+".active"),28,243,540,0xff8EE4F2);
            Text metrics = Text.translatable("arsenal.aetheria.current_metrics",num(e.power()),num(e.cost()),
                    Text.translatable(e.mana()?"hud.aetheria.mana":"hud.aetheria.vigor"),num(e.cooldown()/20.0),num(e.range()));
            UiKit.text(c,textRenderer,metrics.getString(),28,269,UiKit.TEXT_MUTED);
            Text attuned = Text.translatable("gear.aetheria.elemental.attuned",
                    Text.translatable("gear.aetheria.element."+e.element()),Math.round(ElementalGearRules.WEAPON*100));
            UiKit.text(c,textRenderer,attuned.getString(),28,281,UiKit.TEXT_GOLD);
            var counts=new LinkedHashMap<String,Integer>();e.ingredients().forEach(id->counts.merge(id,1,Integer::sum));
            String ingredients=Text.translatable("ui.aetheria.arsenal_recipe").getString()+" "+String.join(", ",counts.entrySet().stream().map(en->en.getValue()+"× "+new ItemStack(Registries.ITEM.get(Identifier.of(en.getKey()))).getName().getString()).toList());
            UiKit.wrapped(c,textRenderer,Text.literal(ingredients),28,295,540,UiKit.TEXT_MUTED);
            return;
        }
        var s=Arsenal.SPECS.get(selected);int accent=0xff000000|ArsenalCombat.color(s.school());
        UiKit.card(c,18,200,564,118,accent);
        UiKit.text(c,textRenderer,Text.translatable("item.aetheria."+s.id()).getString(),28,209,accent);
        UiKit.button(c,449,204,123,17,Text.translatable("screen.aetheria.enchantment_guide"),UiKit.inside(mx,my,449,204,123,17),true);
        boolean armor=s.kind().equals("armor");
        UiKit.wrapped(c,textRenderer,Text.translatable("item.aetheria."+s.id()+".desc"),28,224,armor?400:540,UiKit.TEXT);
        if(s.cost()>0) {
            int stat=s.kind().equals("sword")?ClientStats.get().strength():ClientStats.get().arcane();
            Text metrics=s.kind().equals("bow")?Text.translatable("arsenal.aetheria.bow_metrics",num(s.cost()),num(s.cooldown()/20.0),num(s.range())):Text.translatable("arsenal.aetheria.current_metrics",num(s.scales()?ArsenalRules.power(s.power(),stat):s.power()),num(s.cost()),Text.translatable(s.mana()?"hud.aetheria.mana":"hud.aetheria.vigor"),num(s.cooldown()/20.0),num(s.range()));
            UiKit.text(c,textRenderer,metrics.getString(),28,257,UiKit.TEXT_MUTED);
        }
        var counts=new LinkedHashMap<String,Integer>();s.ingredients().forEach(id->counts.merge(id,1,Integer::sum));
        String ingredients=Text.translatable("ui.aetheria.arsenal_recipe").getString()+" "+String.join(", ",counts.entrySet().stream().map(e->e.getValue()+"× "+new ItemStack(Registries.ITEM.get(Identifier.of(e.getKey()))).getName().getString()).toList());
        UiKit.wrapped(c,textRenderer,Text.literal(ingredients),28,278,armor?400:540,UiKit.TEXT_MUTED);
        if(armor&&client!=null&&client.world!=null){
            if(mannequin==null||!displayedFamily.equals(s.action())){
                displayedFamily=s.action();mannequin=new net.minecraft.entity.decoration.ArmorStandEntity(client.world,0,0,0);mannequin.setHideBasePlate(true);mannequin.setShowArms(true);mannequin.setYaw(180);mannequin.setBodyYaw(180);mannequin.setHeadYaw(180);
                for(var piece:Arsenal.SPECS)if(piece.kind().equals("armor")&&piece.action().equals(s.action())){var item=(net.minecraft.item.ArmorItem)Arsenal.ITEMS.get(piece.id());mannequin.equipStack(item.getSlotType(),new ItemStack(item));}
            }
            float rotation=com.aetheria.client.config.ClientPreferences.get().reducedMotion?.28F:previewYaw;
            net.minecraft.client.gui.screen.ingame.InventoryScreen.drawEntity(c,524,309,38,new org.joml.Vector3f(),new org.joml.Quaternionf().rotateZ((float)Math.PI).rotateY(rotation),null,mannequin);
        }
    }
    private static String num(double v){return String.format(Locale.ROOT,"%.1f",v);}
    @Override protected boolean clickPage(double x,double y,int button){
        if(button!=0)return false;
        if(selected<Arsenal.SPECS.size()&&Arsenal.SPECS.get(selected).kind().equals("armor")&&UiKit.inside(x,y,476,225,94,88)){draggingPreview=true;return true;}
        if(UiKit.inside(x,y,449,204,123,17)){client.setScreen(new EnchantmentGuideScreen(this));return true;}
        for(int i=0;i<totalEntries();i++)if(UiKit.inside(x,y,18+(i%COLS)*51,57+(i/COLS)*27,47,24)){selected=i;return true;}
        return false;
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers){if(key==262||key==263){selected=Math.floorMod(selected+(key==262?1:-1),totalEntries());return true;}return super.keyPressed(key,scan,modifiers);}
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){if(button==0&&draggingPreview){if(!com.aetheria.client.config.ClientPreferences.get().reducedMotion)previewYaw+=(float)(dx/uiScale())*.025F;return true;}return super.mouseDragged(x,y,button,dx,dy);}
    @Override public boolean mouseReleased(double x,double y,int button){draggingPreview=false;return super.mouseReleased(x,y,button);}
    @Override protected Text footerText(){return Text.translatable("ui.aetheria.arsenal_footer");}
}
