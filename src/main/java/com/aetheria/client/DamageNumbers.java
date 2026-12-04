package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.network.DamageNumberPayload;
import com.aetheria.util.DamageNumberRules;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import java.util.ArrayDeque;

/**
 * The number each of the player's blows took off its target, floating up from where it landed and fading: coloured by
 * element, larger for a critical hit or an elemental reaction, green with a plus sign for healing given. The server
 * sends each number to the striker alone, so nobody sees anyone else's. Off with one toggle in the HUD options (H).
 */
@Environment(EnvType.CLIENT)
public final class DamageNumbers {
    /** Ticks a number lives, and how many may float at once (the oldest gives way). */
    static final int LIFE=DamageNumberRules.LIFE,MAX=48;
    /** Indexed by {@link DamageNumberPayload#element()}: steel, fire, earth, water, air, ice, void, storm, arcane, nature. */
    private static final int[] COLORS={0xF4F1E8,0xFF8A3C,0xD9A45B,0x55AAFF,0xBFF5E0,0x9FE8FF,0xB98AFF,0xFFE45C,0xF08CFF,0x86E36A};
    private static final int HEAL=0x6EE8A0;
    private static final class Floating {
        final double x,y,z,driftX,driftZ;final OrderedText text;final int width,color;final float scale;final boolean strong;int age;
        Floating(double x,double y,double z,double driftX,double driftZ,OrderedText text,int width,int color,float scale,boolean strong){
            this.x=x;this.y=y;this.z=z;this.driftX=driftX;this.driftZ=driftZ;this.text=text;this.width=width;this.color=color;this.scale=scale;this.strong=strong;
        }
    }
    private static final ArrayDeque<Floating> ACTIVE=new ArrayDeque<>();
    /** One matrix for every number of every frame (the text is written into the buffer during the call). */
    private static final Matrix4f PLACE=new Matrix4f();
    private static ClientWorld world;
    private static int shown;

    public static void init(){
        ClientPlayNetworking.registerGlobalReceiver(DamageNumberPayload.ID,(p,ctx)->ctx.client().execute(()->receive(p)));
        ClientTickEvents.END_CLIENT_TICK.register(DamageNumbers::tick);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(DamageNumbers::render);
    }
    public static void reset(){ACTIVE.clear();world=null;}
    /** How many numbers were shown this session (QA reads it). */
    public static int shown(){return shown;}
    public static int active(){return ACTIVE.size();}

    static void receive(DamageNumberPayload p){
        var c=MinecraftClient.getInstance();if(c.world==null||c.player==null||!ClientPreferences.get().damageNumbers)return;
        var e=c.world.getEntityById(p.entity());if(e==null)return;
        if(world!=c.world){ACTIVE.clear();world=c.world;}
        var r=c.world.random;boolean calm=ClientPreferences.get().reducedMotion;
        // In front of the body as the player sees it, so the number is never drawn inside the model.
        Vec3d eye=c.gameRenderer.getCamera().getPos(),centre=e.getPos().add(0,e.getHeight()*.5,0),toward=eye.subtract(centre);
        double l=Math.sqrt(toward.x*toward.x+toward.z*toward.z);double fx=l<1e-3?0:toward.x/l,fz=l<1e-3?0:toward.z/l;
        double out=e.getWidth()*.5+.2,spread=calm?0:(r.nextDouble()-.5)*Math.max(.5,e.getWidth());
        double x=e.getX()+fx*out-fz*spread,z=e.getZ()+fz*out+fx*spread,y=e.getY()+e.getHeight()*(calm?.9:.7+r.nextDouble()*.3);
        boolean comma=c.getLanguageManager().getLanguage().startsWith("pt");
        String label=p.heal()?"+"+DamageNumberRules.format(p.amount(),comma):DamageNumberRules.format(p.amount(),comma)+(p.crit()?"!":"");
        if(p.reaction()&&!p.heal())label="✦ "+label;
        var text=Text.literal(label).asOrderedText();
        int color=p.heal()?HEAL:COLORS[Math.min(COLORS.length-1,p.element())];
        double drift=calm?0:.012;
        if(ACTIVE.size()>=MAX)ACTIVE.pollFirst();
        ACTIVE.addLast(new Floating(x,y,z,-fz*Math.signum(spread)*drift,fx*Math.signum(spread)*drift,text,c.textRenderer.getWidth(text),color,DamageNumberRules.scale(p.amount(),p.crit(),p.reaction(),p.heal()),p.crit()||p.reaction()));
        shown++;
    }
    private static void tick(MinecraftClient c){
        if(c.world!=world){ACTIVE.clear();world=c.world;return;}
        if(ACTIVE.isEmpty()||c.isPaused())return;
        for(var it=ACTIVE.iterator();it.hasNext();)if(++it.next().age>=LIFE)it.remove();
    }
    private static void render(WorldRenderContext ctx){
        if(ACTIVE.isEmpty())return;var c=MinecraftClient.getInstance();if(c.world!=world||c.options.hudHidden)return;
        float delta=ctx.tickCounter().getTickDelta(true);var camera=ctx.camera();Vec3d cam=camera.getPos();
        var font=c.textRenderer;var immediate=c.getBufferBuilders().getEntityVertexConsumers();boolean calm=ClientPreferences.get().reducedMotion;
        for(var n:ACTIVE){
            float t=n.age+delta;
            // A quick swell as it appears, then steady; the last third fades out.
            float pop=calm?1:t<4?MathHelper.lerp(t/4F,.55F,n.strong?1.3F:1.12F):t<8?MathHelper.lerp((t-4)/4F,n.strong?1.3F:1.12F,1F):1F;
            int a=(int)(DamageNumberRules.alpha(t)*255);if(a<10)continue;
            double rx=n.x+n.driftX*t-cam.x,ry=n.y+DamageNumberRules.rise(t)-cam.y,rz=n.z+n.driftZ*t-cam.z;
            float s=n.scale*pop*DamageNumberRules.distanceScale(Math.sqrt(rx*rx+ry*ry+rz*rz));
            // Camera-relative: while the world draws, the view rotation is already applied; the quad only has to face the eye.
            Matrix4f m=PLACE.identity().translate((float)rx,(float)ry,(float)rz).rotate(camera.getRotation()).scale(s,-s,s);
            font.drawWithOutline(n.text,-n.width/2F,-4,(a<<24)|n.color,(a<<24)|0x14101A,m,immediate,LightmapTextureManager.MAX_LIGHT_COORDINATE);
        }
        immediate.draw();
    }
    private DamageNumbers(){}
}
