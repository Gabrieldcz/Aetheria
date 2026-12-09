package com.aetheria.client.model;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.util.CreaturePoseRules;
import com.aetheria.util.StrikeBeat;
import com.aetheria.wildlife.AetherCreatureEntity;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The blow of every creature of the catalogue, drawn on whatever rig it has. A blow is three poses and the way between
 * them ({@link StrikeBeat}): the body gathers itself (anticipation), throws the blow, is at full stretch on the very
 * tick the server lands the damage (contact), holds there a moment and recovers. Each kind of blow says what the
 * anticipation and the contact look like for the bones a rig may have (neck, head, jaw, mandibles, arms or forelegs,
 * tail, sting, wings, trunk); the whole body is moved with it (thrown forward by the creature's own
 * {@code lunge}, tipped, squashed and stretched), so a rig with none of those bones still visibly strikes.
 *
 * <p>Which blow a swing is comes from {@link AetherCreatureEntity#blow()}: the same on the server and on every
 * client. Authored clips of the licensed rigs are used where they exist ({@code clip:<name>@<contact tick>}), with their
 * time warped so that the clip's contact frame falls on the damage tick.</p>
 */
final class StrikeAnimations {
    private static final Pattern NECK=Pattern.compile("neck_?\\d*"),HEAD=Pattern.compile("head|headbase|head_base|head1|headpivot"),
        JAW=Pattern.compile("jaw|lowerjaw|lower_jaw|jaw1|bottomjaw|mouth"),UPPER_JAW=Pattern.compile("upperjaw|upper_jaw|topjaw"),
        MANDIBLE=Pattern.compile("mandible_?(?:l|r|left|right)|fang_(?:left|right)"),
        ARM=Pattern.compile("(?:left|right)_?(?:upper)?arm(?:pivot)?|(?:upper)?arm_?(?:left|right|l|r)|shoulder_(?:left|right)|leg[lr]1|legfront_(?:left|right)|legtop[lr]1(?:_1)?|pectoralfin_(?:left|right)"),
        FOREARM=Pattern.compile("(?:left|right)arm2|forearm_(?:left|right)|(?:left|right)lowerarm|(?:left|right)elbow|arm(?:left|right)2|leg[lr]2"),
        TAIL=Pattern.compile("tail_?\\d*"),STING=Pattern.compile("stinger|abdomen"),
        BODY=Pattern.compile("body|main_body|body1|front_body"),UPPER=Pattern.compile("upperbody|upper_body|bodyupper|body_upper|torso|chest"),
        LEFT=Pattern.compile(".*(?:left|_l$|armL$).*|.*(?:arml|legl1|mandiblel)$"),RIGHT=Pattern.compile(".*(?:right|_r$).*|.*(?:armr|legr1|mandibler)$");

    /** The bones of one rig a blow can use; any of them may be missing. Built once per model. */
    static final class Rig {
        final List<ModelPart> neck=new ArrayList<>(),tail=new ArrayList<>(),legs=new ArrayList<>();
        ModelPart head,jaw,upperJaw,mandibleL,mandibleR,armL,armR,foreL,foreR,sting,wingL,wingR,body;
        /** Has an arm on each side: with a body taller than it is wide, one that stands upright and swings them. */
        boolean armed;
    }
    /** +1 for the creature's left, -1 for its right: by the name where the name says, by which side of the body the bone hangs on otherwise. */
    private static int side(String name,ModelPart part){
        if(name.contains("left"))return 1;
        if(name.contains("right"))return -1;
        if(name.matches(".*(?:arml|legl1|mandiblel|_l)$"))return 1;
        if(name.matches(".*(?:armr|mandibler|_r)$")||name.matches("legr1"))return -1;
        return part.getDefaultTransform().pivotX>=0?1:-1;
    }
    static Rig rig(Map<String,ModelPart> parts){
        var r=new Rig();ModelPart upper=null;
        // The map is in the order the hierarchy is walked, parents first: the first bone of a kind is the outermost one.
        for(var entry:parts.entrySet()){
            String n=entry.getKey();ModelPart p=entry.getValue();
            if(n.startsWith("snake"))continue; // the gorgon's hair has heads and jaws of its own
            if(NECK.matcher(n).matches())r.neck.add(p);
            else if(HEAD.matcher(n).matches()){if(r.head==null)r.head=p;}
            else if(JAW.matcher(n).matches()){if(r.jaw==null)r.jaw=p;}
            else if(UPPER_JAW.matcher(n).matches()){if(r.upperJaw==null)r.upperJaw=p;}
            else if(MANDIBLE.matcher(n).matches()){if(side(n,p)>0){if(r.mandibleL==null)r.mandibleL=p;}else if(r.mandibleR==null)r.mandibleR=p;}
            else if(ARM.matcher(n).matches()){if(side(n,p)>0){if(r.armL==null)r.armL=p;}else if(r.armR==null)r.armR=p;}
            else if(FOREARM.matcher(n).matches()){if(side(n,p)>0){if(r.foreL==null)r.foreL=p;}else if(r.foreR==null)r.foreR=p;}
            else if(TAIL.matcher(n).matches())r.tail.add(p);
            else if(STING.matcher(n).matches()){if(r.sting==null)r.sting=p;}
            else if(CreaturePoseRules.primaryWing(n)||n.matches("wing_?(?:left|right|l|r)|(?:left|right)_?wing|wingtop_(?:left|right)")){if(side(n,p)>0){if(r.wingL==null)r.wingL=p;}else if(r.wingR==null)r.wingR=p;}
            else if(UPPER.matcher(n).matches()){if(upper==null)upper=p;}
            else if(BODY.matcher(n).matches()){if(r.body==null)r.body=p;}
            else if(CreaturePoseRules.primaryLeg(n))r.legs.add(p);
        }
        // A trunk that carries the legs is the whole animal: turning it would lift the feet off the ground, so the bend
        // goes to the upper body where the rig has one and is left to the whole-body motion where it has not.
        if(r.body!=null){var legs=r.legs;var trunk=r.body;if(trunk.traverse().anyMatch(part->part!=trunk&&legs.contains(part)))r.body=upper;}
        else r.body=upper;
        r.armed=r.armL!=null&&r.armR!=null;
        return r;
    }

    private static final int BITE=0,PAW=1,SLASH=2,SLAM=3,STING_=4,JAB=5,RAM=6,DIVE=7,WHIRL=8,ENGULF=9,CLIP=10,POUNCE=11;
    private static int kind(String blow){
        if(blow.startsWith("clip:"))return CLIP;
        return switch(blow){
            case "paw_l","paw_r" -> PAW;case "slash_l","slash_r" -> SLASH;case "slam" -> SLAM;case "sting" -> STING_;case "jab" -> JAB;
            case "ram" -> RAM;case "dive" -> DIVE;case "whirl" -> WHIRL;case "engulf" -> ENGULF;default -> BITE;
        };
    }
    /** One reusable beat per call site: the render thread draws one creature at a time. */
    private static final StrikeBeat BEAT=new StrikeBeat();
    private static float calm(){return ClientPreferences.get().reducedMotion?.45F:1;}
    /** Whether this creature is in a blow or a body leap this frame, with the beat of it left in {@code beat}. */
    private static int beat(AetherCreatureEntity e,float delta,StrikeBeat beat){
        var ecology=e.ecology();if(ecology==null)return -1;
        if(e.action()==1){
            String blow=e.blow();int kind=kind(blow);
            beat.strike(e.actionAge(delta),ecology.windup(),Math.max(ecology.windup()+4,e.actionDuration()));
            return kind;
        }
        if(e.action()==2&&e.pounces()){beat.pounce(e.actionAge(delta),16);return POUNCE;}
        return -1;
    }
    private static void turn(ModelPart p,float pitch,float yaw,float roll){if(p!=null){p.pitch+=pitch;p.yaw+=yaw;p.roll+=roll;}}
    /** The foremost leg on side {@code s} (+1 left, +X in model space; the head is toward -Z). */
    private static ModelPart frontLeg(Rig r,int s){ModelPart best=null;for(var p:r.legs)if(p.pivotX*s>0&&(best==null||p.pivotZ<best.pivotZ))best=p;return best;}

    /** The bones: called after the rig's own pose (gait, flight, idle) has been set for the frame. */
    static void pose(String id,Rig r,Map<String,ModelPart> parts,AetherCreatureEntity e,float delta){
        var b=BEAT;int kind=beat(e,delta,b);if(kind<0)return;
        float a=b.gather,h=b.hit,open=b.open,k=calm();
        String blow=e.action()==1?e.blow():"";int s=blow.endsWith("_l")?1:-1;
        if(kind==CLIP){
            int at=blow.indexOf('@');String name=blow.substring(5,at);float contact=Float.parseFloat(blow.substring(at+1));
            float ticks=EcologyAnimations.clipTicks(id,name);
            if(ticks>0){EcologyAnimations.clip(id,name,parts,b.warp(contact,ticks));return;}
            kind=BITE;
        }
        // A chain of bones shares one bend between its links, however many the rig cut it into.
        int n=Math.max(1,r.neck.size()),t=Math.max(1,r.tail.size());
        switch(kind){
            case BITE -> {
                // The head rears, then is thrown straight at the prey at its own height (not down at its feet).
                for(var p:r.neck)turn(p,(-.45F*a+.05F*h)*k/n,0,0);
                turn(r.head,(r.neck.isEmpty()?-.45F*a+.2F*h:-.35F*a+.12F*h)*k,0,0);
                // Without a neck to stretch (the Tiger), the head itself is drawn back and thrust out at the prey.
                if(r.neck.isEmpty()&&r.head!=null){r.head.pivotZ+=(1.2F*a-3.5F*h)*k;r.head.pivotY+=(-.6F*a+1.2F*h)*k;}
                jaws(r,open,1F);
                turn(r.body,(-.06F*a+.08F*h)*k,0,0);
                for(var p:r.tail)turn(p,(.25F*a-.35F*h)*k/t,0,0);
            }
            case PAW -> {
                // A rig without arms (the drakes) strikes with its front leg on that side, not with nothing.
                ModelPart arm=s>0?r.armL:r.armR,other=s>0?r.armR:r.armL;
                if(arm==null){arm=frontLeg(r,s);other=frontLeg(r,-s);}
                turn(arm,(.35F*a-1.35F*h)*k,0,(-s*.35F*a+s*.3F*h)*k);turn(other,.2F*h*k,0,0);
                turn(r.head,(-.15F*a+.25F*h)*k,0,s*(.12F*a-.1F*h)*k);jaws(r,open,.4F);
                turn(r.body,(-.1F*a+.06F*h)*k,0,0);
                for(var p:r.tail)turn(p,(.3F*a-.3F*h)*k/t,0,0);
            }
            case SLASH -> {
                ModelPart arm=s>0?r.armL:r.armR,other=s>0?r.armR:r.armL,fore=s>0?r.foreL:r.foreR;
                turn(arm,(-2.5F*a-1.35F*h)*k,0,(-s*.5F*a+s*.35F*h)*k);turn(fore,(-.5F*a-.1F*h)*k,0,0);
                turn(other,(.3F*a+.15F*h)*k,0,0);
                turn(r.body,(-.12F*a+.15F*h)*k,(s*.25F*a-s*.3F*h)*k,0);turn(r.head,.15F*h*k,(-s*.2F*a+s*.2F*h)*k,0);jaws(r,open,.35F);
            }
            case SLAM -> {
                turn(r.armL,(-2.9F*a-1.2F*h)*k,0,(-.25F*a+.1F*h)*k);turn(r.armR,(-2.9F*a-1.2F*h)*k,0,(.25F*a-.1F*h)*k);
                turn(r.foreL,-.3F*a*k,0,0);turn(r.foreR,-.3F*a*k,0,0);
                turn(r.body,(-.2F*a+.32F*h)*k,0,0);turn(r.head,(-.3F*a+.1F*h)*k,0,0);jaws(r,open,.6F);
            }
            case STING_ -> {
                if(r.tail.size()>=2){
                    // A tail carried over the back whips forward over the head.
                    // Its root leans forward and the rest opens out, so the point reaches ahead instead of curling in on itself.
                    int root=Math.max(1,(t+2)/3),i=0;
                    for(var p:r.tail)turn(p,(i++<root?(-.3F*a+1.1F*h)/root:(.15F*a-1.6F*h)/Math.max(1,t-root))*k,0,0);
                    turn(r.sting,(.2F*a+.5F*h)*k,0,0);turn(r.body,(-.05F*a+.15F*h)*k,0,0);turn(r.head,.15F*h*k,0,0);jaws(r,open,.5F);
                }else{
                    // A wasp rears up and brings its sting under itself and forward.
                    turn(r.body,(-.25F*a-.7F*h)*k,0,0);turn(r.sting,(.25F*a-.85F*h)*k,0,0);for(var p:r.tail)turn(p,(.25F*a-.85F*h)*k/t,0,0);
                    for(var p:r.legs)turn(p,-.35F*h*k,0,0);turn(r.head,.5F*h*k,0,0);
                }
            }
            case JAB -> {
                for(var p:r.neck)turn(p,(-.3F*a+.15F*h)*k/n,0,0);
                turn(r.head,(-.25F*a+.45F*h)*k,0,0);jaws(r,open,.3F);turn(r.body,(-.1F*a+.05F*h)*k,0,0);
            }
            case RAM -> {
                for(var p:r.neck)turn(p,(.3F*a-.1F*h)*k/n,0,0);
                turn(r.head,(.5F*a-.25F*h)*k,0,0);turn(r.body,(.1F*a-.08F*h)*k,0,0);
                for(var p:r.tail)turn(p,(-.4F*a+.5F*h)*k/t,0,0);
            }
            case DIVE -> {
                for(var p:r.legs)turn(p,(.3F*a-1.2F*h)*k,0,0);
                turn(r.wingL,0,0,(-.5F*a+.35F*h)*k);turn(r.wingR,0,0,(.5F*a-.35F*h)*k);
                turn(r.head,(-.2F*a+.3F*h)*k,0,0);jaws(r,open,.6F);
            }
            case WHIRL -> {turn(r.head,.2F*h*k,0,0);turn(r.armL,-1.2F*h*k,0,-.8F*h*k);turn(r.armR,-1.2F*h*k,0,.8F*h*k);}
            case ENGULF -> {
                turn(r.head,(-.3F*a+.15F*h)*k,0,0);jaws(r,Math.max(open,a),1.1F);
                if(r.jaw!=null){float grow=1+.35F*Math.max(open,a)*k;r.jaw.xScale*=grow;r.jaw.yScale*=grow;}
            }
            case POUNCE -> {
                // Gathered on its haunches, then stretched out in the air with the forepaws reaching.
                turn(r.armL,(.45F*a-1.4F*h)*k,0,-.2F*h*k);turn(r.armR,(.45F*a-1.4F*h)*k,0,.2F*h*k);
                for(var p:r.legs)turn(p,(-.25F*a+.7F*h)*k,0,0);
                turn(r.head,(.2F*a-.25F*h)*k,0,0);jaws(r,h,.9F);
                for(var p:r.tail)turn(p,(-.6F*a+.5F*h)*k/t,0,0);
            }
            default -> {}
        }
    }
    /** Jaws and mandibles parted by {@code open} (0 shut, 1 wide). */
    private static void jaws(Rig r,float open,float much){
        turn(r.jaw,.9F*open*much,0,0);turn(r.upperJaw,-.3F*open*much,0,0);
        turn(r.mandibleL,0,.5F*open*much,0);turn(r.mandibleR,0,-.5F*open*much,0);
    }

    /**
     * The whole body: called where the renderer scales the model, in the creature's own frame (forward is -Z, up is
     * -Y there, and the origin is at its feet). {@code height} and {@code lunge} are in blocks.
     */
    static void root(AetherCreatureEntity e,float delta,MatrixStack m,boolean champion,boolean armed){
        var b=BEAT;int kind=beat(e,delta,b);if(kind<0)return;
        var ecology=e.ecology();float a=b.gather,h=b.hit,k=calm();
        float lunge=(float)Math.max(.1,ecology.lunge()),height=e.getHeight();
        float forward=-.3F*a+h,lift=0,pitch=0,yaw=0,sy=1,sz=1,sx=1;
        String blow=e.action()==1?e.blow():"";int s=blow.endsWith("_l")?1:-1;
        if(champion){m.translate(0,0,-lunge*forward*.6F*k);return;}
        switch(kind){
            case BITE -> {pitch=-4*a+4*h;sz=1+.05F*h-.04F*a;sy=1-.05F*a;}
            case PAW -> {forward=-.25F*a+h;pitch=-9*a+5*h;yaw=s*(10*a-12*h);lift=.1F*b.arc;}
            case SLASH -> {forward=-.2F*a+h;pitch=-4*a+8*h;}
            case SLAM -> {forward=-.15F*a+h;pitch=-8*a+14*h;sy=1+.04F*a-.06F*h;}
            case STING_ -> {forward=-.2F*a+h;lift=.12F*h;pitch=3*a-4*h;}
            case JAB -> {forward=-.45F*a+h;pitch=-3*a+9*h;sz=1+.08F*h-.05F*a;}
            case RAM -> {forward=-.5F*a+h;pitch=6*a-6*h;sz=1+.05F*a-.07F*h;}
            case DIVE -> {forward=-.2F*a+h;lift=.25F*a-.05F*h;pitch=-15*a+22*h;}
            case WHIRL -> {forward=-.2F*a+h;yaw=360*b.turn;sy=1-.15F*a+.15F*h;sx=1+.1F*a-.08F*h;sz=sx;}
            case ENGULF -> {forward=-.25F*a+h;sy=1-.28F*a-.06F*h;sx=1+.16F*a-.03F*h;sz=1+.16F*a+.3F*h;}
            case CLIP -> {forward=-.15F*a+.8F*h;pitch=-2*a+4*h;}
            case POUNCE -> {forward=-.2F*a;lunge=.6F;sy=1-.2F*a+.04F*h;sz=1+.06F*a+.14F*h;pitch=-6*a+12*h;}
            default -> {}
        }
        if(k<1){sx=sy=sz=1;yaw=kind==WHIRL?yaw:0;}
        // A body that stands upright and swings its arms leans from the waist: tipped whole it would topple like a plank.
        if(armed&&height>1.4F*e.getWidth())pitch*=.35F;
        m.translate(0,-lift*k,-lunge*forward*k);
        if(pitch!=0||yaw!=0){
            m.translate(0,-height*.5F,0);
            if(yaw!=0)m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
            if(pitch!=0)m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch*k));
            m.translate(0,height*.5F,0);
        }
        if(sx!=1||sy!=1||sz!=1)m.scale(sx,sy,sz);
    }
    private StrikeAnimations(){}
}
