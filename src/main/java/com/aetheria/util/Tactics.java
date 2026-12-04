package com.aetheria.util;

/**
 * Pure decisions behind the mod's creatures, dragons and bosses: how far to stand, when to circle, back off or run, which
 * move fits the moment, where prey flees. No Minecraft types, so every rule is unit-tested; the entities only feed
 * distances and fractions in and act on what comes out, a few times a second rather than every tick.
 */
public final class Tactics {
    // ---------------------------------------------------------------- creature archetypes
    /** Brawlers bite and claw, pouncers leap from mid range, casters throw bolts, zoners strike a circle at the target. */
    public enum Role { BRAWLER, POUNCER, CASTER, ZONER }
    public static Role role(String ability){
        return switch(ability){
            case "arcane","feathers","fire","frost" -> Role.CASTER;
            case "leap","charge","burrow" -> Role.POUNCER;
            case "quake","gaze","gust","mist","tide","roots" -> Role.ZONER;
            default -> Role.BRAWLER;
        };
    }
    /** The band of distance a role likes to hold while its cast cools down. */
    public static double minRange(Role r){return switch(r){case CASTER->7;case POUNCER->4.5;case ZONER->2.5;default->0;};}
    public static double maxRange(Role r){return switch(r){case CASTER->13;case POUNCER->8.5;case ZONER->6;default->2.5;};}
    /** Whether a ready cast is worth throwing from here: a leap needs room to land, bolts need range, a slam needs to be close. */
    public static boolean castFits(Role r,double dist){
        return switch(r){case CASTER->dist>=3.5&&dist<=20;case POUNCER->dist>=3&&dist<=10;case ZONER->dist<=14;default->dist<=6;};
    }

    public enum Stance { PRESS, STRAFE, KITE, RETREAT }
    /**
     * What a creature does this beat. hp and targetHp are fractions of max health; allies counts pack mates on the same
     * target; meleeReady says its bite has recovered (a brawler dances around its prey between bites instead of
     * standing in its face).
     */
    public static Stance stance(Role role,double dist,float hp,float targetHp,int allies,boolean elite,boolean meleeReady){
        if(!elite&&(hp<.15F||hp<.3F&&allies==0&&hp<targetHp))return Stance.RETREAT;
        if(targetHp<.25F&&hp>targetHp)return Stance.PRESS; // smells blood
        return switch(role){
            case CASTER -> dist<minRange(role)-2?Stance.KITE:dist>maxRange(role)?Stance.PRESS:Stance.STRAFE;
            case POUNCER -> dist>maxRange(role)||dist<3?Stance.PRESS:Stance.STRAFE;
            case ZONER -> dist>maxRange(role)||meleeReady?Stance.PRESS:Stance.STRAFE;
            default -> !meleeReady&&dist<3.5?Stance.STRAFE:Stance.PRESS;
        };
    }
    /** Once running, keep running until patched up or the bolt-hole has been used long enough; then fight again. */
    public static boolean keepRetreating(int ticks,float hp){return ticks<60||ticks<200&&hp<.45F;}

    /** Approach angle (radians, off the straight line) of pack member {@code slot}: 0, +55°, -55°, +110°, -110°... */
    public static double flankAngle(int slot,int count){
        if(count<=1||slot<=0)return 0;
        int k=(slot+1)/2;double side=slot%2==1?1:-1;
        return side*Math.min(Math.PI*.8,k*Math.toRadians(55));
    }
    /** A point {x,z} at radius r around (tx,tz), turned {@code step} radians from the mover's bearing, to side +1 or -1. */
    public static double[] orbit(double tx,double tz,double mx,double mz,double r,double step,int side){
        double a=Math.atan2(mz-tz,mx-tx)+step*side;
        return new double[]{tx+Math.cos(a)*r,tz+Math.sin(a)*r};
    }
    /** The point {x,z} at distance r from (tx,tz) along bearing (target to mover) turned by {@code angle}: a flank approach. */
    public static double[] around(double tx,double tz,double mx,double mz,double r,double angle){return orbit(tx,tz,mx,mz,r,angle,1);}

    // ---------------------------------------------------------------- dodging
    /** Closest approach of a straight shot (p, velocity v per tick) to point m: {distance, ticks until then}. */
    public static double[] closestApproach(double px,double py,double pz,double vx,double vy,double vz,double mx,double my,double mz){
        double rx=mx-px,ry=my-py,rz=mz-pz,vv=vx*vx+vy*vy+vz*vz;
        if(vv<1e-6)return new double[]{Math.sqrt(rx*rx+ry*ry+rz*rz),0};
        double t=Math.max(0,(rx*vx+ry*vy+rz*vz)/vv),dx=rx-vx*t,dy=ry-vy*t,dz=rz-vz*t;
        return new double[]{Math.sqrt(dx*dx+dy*dy+dz*dz),t};
    }
    /** A shot that will pass within {@code radius} soon, but not so soon that a sidestep is hopeless. */
    public static boolean incoming(double[] approach,double radius){return approach[0]<radius&&approach[1]>=2&&approach[1]<=24;}
    /** Unit sidestep {x,z} across a shot flying along (vx,vz), to the side the mover (offset rx,rz from the shooter) already leans. */
    public static double[] sidestep(double vx,double vz,double rx,double rz){
        double l=Math.hypot(vx,vz);if(l<1e-6)return new double[]{1,0};
        double px=-vz/l,pz=vx/l;
        return px*rx+pz*rz>=0?new double[]{px,pz}:new double[]{-px,-pz};
    }
    /** A drawn bow, crossbow or trident pointed at the mob: look vector · direction to it, and how long it has been drawn. */
    public static boolean aimedAt(double dot,int drawTicks){return dot>.965&&drawTicks>=8;}

    // ---------------------------------------------------------------- getting unstuck, watching the target
    /** Fed every few ticks while a mob tries to move; reports once it has gone nowhere for {@code limit} samples. */
    public static final class Stuck {
        private double x=Double.NaN,z;private int still;
        public boolean sample(double nx,double nz,boolean moving,int limit){
            if(!moving||Double.isNaN(x)||(nx-x)*(nx-x)+(nz-z)*(nz-z)>.36){still=0;x=nx;z=nz;return false;}
            return ++still>=limit;
        }
        public void reset(){still=0;x=Double.NaN;}
        public int samples(){return still;}
    }
    /** How long (in fed ticks) the watched target has stayed within a block and a half of one spot. */
    public static final class Stillness {
        private double x=Double.NaN,y,z;private int ticks;
        public int update(double nx,double ny,double nz,int dt){
            if(Double.isNaN(x)||(nx-x)*(nx-x)+(ny-y)*(ny-y)+(nz-z)*(nz-z)>2.25){x=nx;y=ny;z=nz;ticks=0;}else ticks+=dt;
            return ticks;
        }
        public int ticks(){return ticks;}
        public void reset(){x=Double.NaN;ticks=0;}
    }
    /** Standing in one spot this long is an invitation. */
    public static final int CAMPING=50;
    /** Samples (one every five ticks) a chasing mob may go nowhere before it tries something else: one second, not two. */
    public static final int STUCK_SAMPLES=4;

    // ---------------------------------------------------------------- the bite: track, commit, lunge
    /** A blow in three acts: the first half still follows its prey, the second half is committed to one line, and prey
     *  that got clean away ends the swing early instead of leaving the mob biting air on the spot. */
    public enum Windup { TRACK, COMMIT, CANCEL }
    /** Blocks past its reach beyond which a wound-up mob gives the blow up and gives chase again. */
    public static final double WINDUP_ESCAPE=3.5;
    public static Windup windup(int elapsed,int total,double gap){
        if(gap>WINDUP_ESCAPE)return Windup.CANCEL;
        return elapsed*2<total?Windup.TRACK:Windup.COMMIT;
    }
    /** Reach of a body beyond its own box: long necks, horns and big paws grow with the animal (the vanilla .83 for a wolf). */
    public static double meleeReach(double width){return .83+Math.clamp((width-1)*.3,0,1.1);}
    /** Blocks between the edge of a mob's reach and its prey, negative once inside it. {@code centreDist} is horizontal. */
    public static double meleeGap(double centreDist,double width,double targetWidth){return centreDist-(width/2+targetWidth/2+meleeReach(width));}
    /** How far a mob throws itself forward on the hit tick to cover a small gap: a step back is caught, a real dodge is
     *  not. 0 when it is already in reach, or when the prey is farther than its lunge. */
    public static double lunge(double gap,double width,boolean pouncer){
        double max=Math.min(2.4,(pouncer?1.5:1)+width*.35);
        return gap<=0||gap>max?0:gap+.25;
    }
    /** Whether the blow lands: inside the reach (with a little grace), on the side the mob committed to (or pressed right
     *  against it), and neither on a ledge over its head nor far below its feet. {@code dot} is committed facing · direction
     *  to the prey, both flat; {@code dy} is prey feet minus mob feet. */
    public static boolean meleeLands(double gap,double dot,double dy,double height){
        if(dy>height+.6||dy<-(1.6+height*.25))return false;
        return gap<=.2&&(dot>=-.15||gap<-.7);
    }

    // ---------------------------------------------------------------- memory of prey that broke the line of sight
    /**
     * What a hunter knows about prey it can no longer see. It heads for the last place it saw it, then casts about along
     * the way the prey was running, and gives up when the trail is seven seconds cold: it never reads the real position.
     */
    public static final class Memory {
        public enum State { SEEN, TRACKING, SEARCHING, LOST }
        public static final int SEARCH_TICKS=140;
        private double x=Double.NaN,y,z,hx,hz;private int unseen;private boolean reached;
        public State update(boolean sees,double tx,double ty,double tz,int dt){
            if(sees){
                if(!Double.isNaN(x)&&unseen==0){double dx=tx-x,dz=tz-z,l=Math.hypot(dx,dz);if(l>.05){hx=hx*.5+dx/l*.5;hz=hz*.5+dz/l*.5;}}
                x=tx;y=ty;z=tz;unseen=0;reached=false;return State.SEEN;
            }
            if(Double.isNaN(x))return State.LOST;
            unseen+=Math.max(1,dt);return state();
        }
        public State state(){return Double.isNaN(x)?State.LOST:unseen==0?State.SEEN:unseen>SEARCH_TICKS?State.LOST:reached?State.SEARCHING:State.TRACKING;}
        /** The hunter stands where it last saw its prey and still sees nothing: from now on it searches. */
        public void arrived(){reached=true;}
        public boolean known(){return !Double.isNaN(x);}
        public int unseen(){return unseen;}
        /** Where to go: the last sighting, or (once there) a few blocks on along the prey's heading, fanned out by pack slot
         *  so the pack sweeps both sides of the corner instead of queueing through it. {x, y, z}. */
        public double[] goal(int slot){
            if(!reached)return new double[]{x,y,z};
            double l=Math.hypot(hx,hz),ax,az;
            if(l<.2){double a=slot*2.4+.6;ax=Math.cos(a);az=Math.sin(a);}else{ax=hx/l;az=hz/l;}
            double turn=flankAngle(slot,slot+2)*.7,c=Math.cos(turn),s=Math.sin(turn);
            return new double[]{x+(ax*c-az*s)*6,y,z+(ax*s+az*c)*6};
        }
        public void reset(){x=Double.NaN;unseen=0;reached=false;hx=hz=0;}
    }

    // ---------------------------------------------------------------- hazards underfoot
    /** The point {x,z} just outside a hazard circle, straight out from where the mob stands; from dead centre it leaves
     *  toward (px,pz), usually away from whoever conjured it. */
    public static double[] exitPoint(double mx,double mz,double cx,double cz,double radius,double margin,double px,double pz){
        double dx=mx-cx,dz=mz-cz,l=Math.hypot(dx,dz);
        if(l<.3){dx=cx-px;dz=cz-pz;l=Math.hypot(dx,dz);if(l<1e-6){dx=1;dz=0;l=1;}}
        double k=(radius+margin)/l;return new double[]{cx+dx*k,cz+dz*k};
    }
    /** Whether to walk out of a burning pool, a cloud of acid or a bed of thorns right now. Never in the middle of a
     *  blow; the mindless stay; a boss only bothers once it has stood in it a while. */
    public static boolean leavesHazard(boolean mindless,boolean committed,boolean boss,int ticksInside){
        if(mindless||committed)return false;
        return ticksInside>=(boss?40:5);
    }
    /** A warned circle (a meteor's mark, a thunder strike) is read by the clever and by one in three of the rest. */
    public static boolean readsTelegraph(boolean elite,Role role,int id,int zone){return elite||role==Role.CASTER||Math.floorMod(id*31+zone,8)<3;}

    // ---------------------------------------------------------------- obstacles, conjured walls and the unreachable
    /** Angles (radians off the straight line to the goal) tried in order when the way ahead is shut: ±45°, ±90°, ±135°,
     *  the hinted side first. */
    public static double[] detours(int side){
        double s=side>=0?1:-1;
        return new double[]{s*Math.PI/4,-s*Math.PI/4,s*Math.PI/2,-s*Math.PI/2,s*Math.PI*.75,-s*Math.PI*.75};
    }
    public enum WallMove { AROUND, VAULT, SMASH }
    /** How a body deals with a conjured wall across its path: wings go over, the heavy break it, a leaper clears a wall it
     *  has the room to jump, everyone else walks round. */
    public static WallMove wallMove(boolean flying,boolean heavy,boolean leaper,int wallHeight,boolean headroom){
        if(flying)return WallMove.VAULT;
        if(heavy)return WallMove.SMASH;
        return leaper&&wallHeight<=3&&headroom?WallMove.VAULT:WallMove.AROUND;
    }
    /** Elites, bosses and anything built like a bull are heavy enough to break stone. */
    public static boolean heavy(double width,double height,float maxHealth,boolean elite){
        return elite||maxHealth>=AbilityMath.BOSS_HEALTH_THRESHOLD||maxHealth>=60||width>=1.4&&height>=1.3;
    }
    /** Ticks a heavy mob rears back, in plain sight, before it brings a conjured wall down. */
    public static final int SMASH_WINDUP=18;
    /** Upward speed that clears a wall that many blocks high (gravity .08, drag .98), with a little to spare. */
    public static double vaultSpeed(int wallHeight){return Math.min(1.05,.45+.15*Math.max(0,wallHeight-1));}
    public enum Unreachable { KEEP, HOLD_RANGE, CIRCLE, DISENGAGE }
    /** After three failed tries to get round: a caster with a line keeps shooting from where it is, the rest prowl below
     *  for a while, and nobody beats its head on the wall for ever. */
    public static Unreachable unreachable(Role role,int failures,boolean sees,int ticks){
        if(failures<3)return Unreachable.KEEP;
        if(role==Role.CASTER&&sees)return ticks>400?Unreachable.DISENGAGE:Unreachable.HOLD_RANGE;
        return ticks>200?Unreachable.DISENGAGE:Unreachable.CIRCLE;
    }
    /** Steering past something in the way from five short probes (true = blocked): {turn in radians, + to the left; climb
     *  in blocks}. Straight on when clear, over it when there is sky, else round the freer side, else under, else back. */
    public static double[] steer(boolean ahead,boolean left,boolean right,boolean up,boolean down,int side){
        if(!ahead)return new double[]{0,0};
        if(!up)return new double[]{0,2.5};
        if(!left||!right){boolean goLeft=!left&&(right||side>=0);return new double[]{goLeft?1.05:-1.05,0};}
        if(!down)return new double[]{0,-2};
        return new double[]{Math.PI*.9*(side>=0?1:-1),0};
    }

    // ---------------------------------------------------------------- wings: circle, dive, recover
    public enum Flight { CIRCLE, DIVE, RECOVER }
    /** A flying hunter's round: it circles above until its bite is ready, stoops on its prey, and climbs away again
     *  whether it struck or missed, instead of hovering in its victim's face. */
    /**
     * The push a wing gets per tick while it fights. The game gives every airborne mob the same feeble 0.02, which
     * caps a flying hunter at about half a walking pace whatever its species says: it could circle a standing player
     * and never catch a walking one. On the wing in a fight it gets enough to keep up with someone walking, and in the
     * stoop enough to catch someone sprinting; out of a fight nothing changes.
     */
    public static final float WING_PUSH=.045F,STOOP_PUSH=.085F,AIR_DRAG=.91F;
    /** Blocks per tick a wing settles at for a push and the forward input its move control asks for (input counts up to 1). */
    public static double wingSpeed(float push,double input){return push*Math.max(0,Math.min(1,input))/(1-AIR_DRAG);}
    /**
     * Where a swimmer (or a wing) startled by something tries to bolt, as offsets from where it is: straight away
     * first, then shorter and slanted ways, so one in a pond, a river or by a reef still finds water to bolt into
     * instead of freezing because the one far point was rock. Each entry is {x, z}; the caller takes the first that is open.
     */
    public static double[][] escapes(double awayX,double awayZ){
        double l=Math.hypot(awayX,awayZ);if(l<1e-6){awayX=1;awayZ=0;l=1;}
        double ux=awayX/l,uz=awayZ/l;double[] far={12,7,4},turn={0,.8,-.8,1.6,-1.6};
        var out=new double[far.length*turn.length][];int i=0;
        for(double d:far)for(double a:turn){double c=Math.cos(a),s=Math.sin(a);out[i++]=new double[]{(ux*c-uz*s)*d,(ux*s+uz*c)*d};}
        return out;
    }
    /**
     * How near a swimmer must come to a node of its water path for the game to count it reached: half its width for a
     * wide body, a little more than that for a small one (the game's own figures).
     */
    public static double nodeReach(float width){return width>.75F?width/2F:.75F-width/2F;}
    /**
     * Whether a body of this width can never reach a node of a water path by swimming to it. The game sends the body to
     * the middle of the node's footprint (as many blocks across as the width rounded up past one) and measures arrival
     * at the middle of the node's corner block; from one block of width up those two points are farther apart than
     * {@link #nodeReach} allows.
     */
    public static boolean wideBodyMissesNodes(float width){
        double off=(int)(width+1F)*.5-.5;
        return Math.hypot(off,off)>=nodeReach(width);
    }
    /** One chance in this many, each time it thinks, that an idle swimmer sets off again (a second or so of drifting; walkers take 35). */
    public static final int SWIM_PAUSE=12;
    /** Thoughts (two ticks each) a wandering swimmer goes on without getting a block nearer before it picks another place: three seconds. */
    public static final int SWIM_STUCK=30;
    /** How far along its first idea a wandering swimmer settles for when the far point is not water: all of it, then less and less. */
    public static final double[] SWIM_SHORTER={1,.6,.35,.2};
    public static Flight flight(Flight now,int ticks,double hDist,double above,boolean biteReady,boolean struck){
        return switch(now){
            case CIRCLE -> biteReady&&ticks>=30&&hDist<14?Flight.DIVE:Flight.CIRCLE;
            case DIVE -> struck||ticks>=50||hDist<1.2&&above<.8?Flight.RECOVER:Flight.DIVE;
            default -> ticks>=30||above>=4.5&&ticks>=12?Flight.CIRCLE:Flight.RECOVER;
        };
    }

    // ---------------------------------------------------------------- the pack: who stands where
    /** A brawler with casters behind it holds the prey's attention instead of dancing away between bites, so the line
     *  behind it stays clear; nothing else changes what the lone-wolf rule decided. */
    public static Stance packStance(Role role,Stance base,int front,int back){
        if(base==Stance.RETREAT)return base;
        if(role==Role.BRAWLER&&back>0&&base==Stance.STRAFE)return Stance.PRESS;
        if(role==Role.CASTER&&front>0&&base==Stance.KITE)return Stance.STRAFE; // the front line is its shield
        return base;
    }
    /** Radius a ranged mob holds: farther back when someone else is taking the bites. */
    public static double holdRange(Role role,int front){
        double mid=(minRange(role)+maxRange(role))/2;
        return front>0?Math.min(maxRange(role)-1,mid+2):mid;
    }
    /** Which way a caster should slide round its prey (+1/-1) to open the angle on the pack's front line, or 0 when its
     *  line is already clear of their backs. Bearings are radians, target to mob. */
    public static int openAngle(double mine,double front){
        double diff=Math.atan2(Math.sin(mine-front),Math.cos(mine-front));
        return Math.abs(diff)>Math.toRadians(35)?0:diff>=0?1:-1;
    }

    // ---------------------------------------------------------------- summoned companions
    /** Higher is a better thing for a companion to attack; negative means never. What its owner is hitting comes first,
     *  then whoever hurt the owner, then whoever is after the owner, then the nearest hostile it can actually reach. */
    public static double companionScore(boolean ownerStruckIt,boolean itStruckOwner,boolean itHuntsOwner,boolean hostile,double distToCompanion,double distToOwner,boolean reachable){
        if(!reachable||distToOwner>20)return -1;
        // The tiers are wider apart than the three points nearness can add, so being close never beats being the right target.
        double s=(ownerStruckIt?12:0)+(itStruckOwner?8:0)+(itHuntsOwner?4:0)+(hostile?1:0);
        return s<=0?-1:s+Math.max(0,3-distToCompanion*.25);
    }
    public enum Heel { STAY, FOLLOW, ASIDE, TELEPORT }
    /** Out of a fight a companion walks at its owner's heel, gets out from under their feet and their crosshair, and is
     *  brought back safely when it is stranded more than 22 blocks away (or stuck halfway). */
    public static Heel heel(double distToOwner,boolean fighting,boolean inTheWay,int stuck){
        if(distToOwner>22||stuck>=6&&distToOwner>8)return Heel.TELEPORT;
        if(fighting)return Heel.STAY;
        if(inTheWay)return Heel.ASIDE;
        return distToOwner>5?Heel.FOLLOW:Heel.STAY;
    }
    /** Standing right where the owner is looking or walking: close and inside a 40° cone. */
    public static boolean inTheWay(double dist,double dot){return dist<2.6&&dot>.76;}

    // ---------------------------------------------------------------- prey, herds and the day
    /** Distance at which a calm animal bolts from a player: a sprinter is seen far off, a walker only startles the small
     *  and skittish, a sneaker or anyone holding its food goes unnoticed. */
    public static double wariness(boolean sprinting,boolean sneaking,boolean holdsFood,boolean skittish){
        if(holdsFood||sneaking&&!sprinting)return 0;
        return sprinting?skittish?16:12:skittish?3.5:0;
    }
    /** Unit {x,z} a fleeing animal runs along: away from the threat, bent toward its herd so the herd stays together
     *  (unless the herd stands toward the threat). */
    public static double[] fleeDirection(double mx,double mz,double tx,double tz,double hx,double hz,boolean herd){
        double ax=mx-tx,az=mz-tz,l=Math.hypot(ax,az);
        if(l<1e-6){ax=1;az=0;}else{ax/=l;az/=l;}
        if(herd){
            double bx=hx-mx,bz=hz-mz,hl=Math.hypot(bx,bz);
            if(hl>1.5){bx/=hl;bz/=hl;if(bx*ax+bz*az>-.2){ax=ax*.65+bx*.35;az=az*.65+bz*.35;double n=Math.hypot(ax,az);ax/=n;az/=n;}}
        }
        return new double[]{ax,az};
    }
    public enum Routine { ACTIVE, DRINK, GATHER }
    /** Inside its waking hours an animal drinks as it wakes and before it settles, and drifts back to its herd just
     *  before it rests. timeOfDay is the day clock (0 sunrise, 13000 nightfall). */
    public static Routine routine(long timeOfDay,String activity,boolean fixedTime){
        if(fixedTime)return Routine.ACTIVE;
        int t=(int)Math.floorMod(timeOfDay,24000L);
        return switch(activity){
            case "day" -> t<1200||t>=10800&&t<11800?Routine.DRINK:t>=11800&&t<13000?Routine.GATHER:Routine.ACTIVE;
            case "night" -> t>=13000&&t<14200||t>=21000&&t<22000?Routine.DRINK:t>=22000&&t<23200?Routine.GATHER:Routine.ACTIVE;
            default -> t<900?Routine.DRINK:Routine.ACTIVE;
        };
    }
    /** Pace multiplier for a hunter closing in: an ambusher lies still while unseen, a stalker creeps, then both burst. */
    public static double stalkSpeed(double dist,boolean seen,boolean ambusher,int lurked){
        if(dist<5)return 1.35;
        if(ambusher&&!seen&&dist<16&&lurked<160)return 0;
        if(!seen&&dist>8)return .65;
        return 1.12;
    }

    // ---------------------------------------------------------------- lair beasts
    /**
     * The lair beasts' next move, scored on the situation instead of a dice roll. kind 0 Minotaur (1 charge, 2 sweep,
     * 3 stomp), 1 Naja (1 spit, 2 lunge, 3 tail), 2 Bellringer (1 toll, 2 mallet, 3 chain, 4 raise), 3 Vigia (1 lure,
     * 2 crush, 3 torrent, 4 call). still = ticks the target has camped; helpers = summons alive; repeats = how many
     * times {@code last} already ran in a row. roll in [0,1) adds a little variety (0 is deterministic).
     */
    public static int beastAttack(int kind,double d,float hp,int still,boolean sees,int helpers,int last,int repeats,double roll){
        boolean camp=still>=CAMPING;
        double[] s=new double[5];
        switch(kind){
            case 0 -> {
                s[1]=(d>8?3:d>5?1.4:0)+(camp&&d>4?2:0);if(!sees)s[1]*=.3;
                s[2]=d<4.5?3:d<6?1:0;
                s[3]=(d<4.5?2:d<9?1.2:.2)+(camp&&d<12?1.2:0)+(hp<.5F?.6:0);
            }
            case 1 -> {
                s[1]=sees?(d>=5&&d<=13?3:d>13?2:.8)+(camp?1:0):0;
                s[2]=(d>=3&&d<=9?2.5:d<3?1:.3)+(camp&&d<=9?1.2:0);
                s[3]=d<5?3:0;
            }
            case 2 -> {
                s[1]=(d<10?2:.5)+(camp?1.5:0);
                s[2]=d<4.5?3:.2;
                s[3]=sees&&d>5&&d<15?3:.2;
                s[4]=hp<.6F&&helpers<3?2.5+(hp<.35F?1:0):0;
            }
            default -> {
                s[1]=sees&&d<16?1.6+(d>9?1:0):0;
                s[2]=d<4.6?3:.2;
                s[3]=(sees&&d>4&&d<13?2.6:0)+(camp&&sees?1:0);
                s[4]=hp<.5F&&helpers<2?2.5:0;
            }
        }
        return best(s,last,repeats,roll,2);
    }
    /** Highest score after penalising a repeat and adding the variety roll; {@code fallback} when nothing scores. */
    static int best(double[] s,int last,int repeats,double roll,int fallback){
        int pick=fallback;double top=0;
        for(int i=1;i<s.length;i++){
            double v=s[i];if(v<=0)continue;
            if(i==last)v*=repeats>=1?.15:.5;
            v+=roll<=0?0:frac(roll*(i+1)*7.31)*.9;
            if(v>top){top=v;pick=i;}
        }
        return pick;
    }
    private static double frac(double v){return v-Math.floor(v);}
    /** Lower phases leave a gap between moves; the last third chains a quick follow-up now and then. */
    public static int beastRecovery(float hp,boolean camp){int base=hp<.33F?24:hp<.5F?30:45;return camp?base*2/3:base;}

    // ---------------------------------------------------------------- other bosses
    /** Root Warden spells: 0 roots under the mark, 1 volley, 2 slam around itself, 3 spores (phase 2+). */
    public static int wardenSpell(int phase,double d,int still,int last,int repeats,double roll){
        boolean camp=still>=CAMPING;
        double[] s=new double[5];
        // index shifted by one so 0 can be scored; mapped back below
        s[1]=(d>3&&d<16?2:1)+(camp?1.5:0);
        s[2]=d>7?2.6:d>4?1.2:.3;
        s[3]=d<5.5?3.2:0;
        s[4]=phase>=2?(d<10?2.2:.6)+(camp?.6:0):0;
        return best(s,last+1,repeats,roll,1)-1;
    }
    /** Leviathan: 1 jet along a locked lane, 2 charge through the water, 3 whirlpool at the mark. */
    public static int leviathanAttack(double d,boolean targetInWater,int still,boolean sees,int last,int repeats,double roll){
        boolean camp=still>=CAMPING;
        double[] s=new double[4];
        s[1]=sees?(d>6?2.6:1.2):0;
        s[2]=targetInWater&&d<14?(d>4?2.8:1.5):.3;
        s[3]=(d<11?2:.6)+(camp?1.6:0);
        return best(s,last,repeats,roll,3);
    }
    /** Seal guardians draw from a bag that guarantees every pattern; this says which draws suit the moment. */
    public static boolean guardianFits(int attack,double d,boolean sees,int still){
        return switch(attack){
            case 2 -> sees&&d<28; // beam lanes need a line
            case 3 -> d<11;       // the wave only reaches 11
            case 5 -> d<7;        // combo arcs are 6 long
            case 1 -> true;
            default -> still<CAMPING; // seekers and summons are for a target on the move; a camper gets the meteor
        };
    }

    // ---------------------------------------------------------------- Herobrine
    /**
     * Herobrine reads the fight instead of drawing at random. Patterns: 1 meteor at the mark, 2 beam lanes, 3 wave
     * around him (11), 4 seeking bolts, 5 close combo (6), 6 vex, 7 cross through the mark, 8 echoing silence.
     * d is the horizontal distance; still = ticks the target camped; ranged = it holds a bow, crossbow or trident;
     * hidden = ticks out of his sight; hp/targetHp fractions; minions alive; signature = this phase's own pattern,
     * favoured on every third cast. Closes in on campers and hiders, punishes archers at range, finishes the weak.
     */
    public static int herobrineAttack(double d,int still,boolean ranged,int hidden,float hp,float targetHp,int minions,int phase,int signature,boolean signatureTurn,int last,int repeats,double roll){
        boolean camp=still>=CAMPING,sees=hidden==0;
        double[] s=new double[9];
        s[1]=1.4+(camp?1.8:0)+(d>10?.6:0)+(targetHp<.35F?.5:0);
        s[2]=sees?(d>6?2.4:1.1)+(ranged?1.2:0):0;
        s[3]=d<9?3:d<11?1:0;
        s[4]=(sees?(d>8?1.8:.8):2.6)+(hidden>40?1:0)+(ranged&&d>12?.8:0);
        s[5]=d<6?3.4:0;
        s[6]=minions==0?(hp<.75F?1.6:.9)+(hidden>0?1.2:0):0;
        s[7]=d<14?(camp?2.8:1.2)+(ranged?.6:0):0;
        s[8]=(camp?2.2:1)+(phase>=3?.8:0)+(targetHp<.35F?.6:0);
        if(signatureTurn&&signature>0&&signature<s.length&&s[signature]>0)s[signature]+=2.5;
        return best(s,last,repeats,roll,1);
    }
    /** Hits taken on the ground inside the counting window that make him answer at once instead of waiting. */
    public static final int HEROBRINE_PUNISH_HITS=3;
    /** Where he wants to be in the air: at {@code radius} from the target, turned at most {@code maxTurn} radians a beat from
     *  where he already is (so he glides round instead of swinging across the arena), {x, z}. */
    public static double[] hoverPoint(double tx,double tz,double mx,double mz,double radius,double wantAngle,double maxTurn){
        double now=Math.atan2(mz-tz,mx-tx),diff=Math.atan2(Math.sin(wantAngle-now),Math.cos(wantAngle-now));
        double a=now+Math.clamp(diff,-maxTurn,maxTurn);
        return new double[]{tx+Math.cos(a)*radius,tz+Math.sin(a)*radius};
    }
    /** One step of {@code from} toward {@code to}, no longer than {@code max}: steady flight instead of a lerp that rushes then crawls. */
    public static double[] stepToward(double fx,double fy,double fz,double tx,double ty,double tz,double max){
        double dx=tx-fx,dy=ty-fy,dz=tz-fz,l=Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(l<=max||l<1e-9)return new double[]{tx,ty,tz};
        double k=max/l;return new double[]{fx+dx*k,fy+dy*k,fz+dz*k};
    }
    /** Turns {@code from} degrees toward {@code to} by at most {@code max} degrees (shortest way round). */
    public static float turn(float from,float to,float max){
        float diff=((to-from)%360+540)%360-180;
        return from+Math.clamp(diff,-max,max);
    }

    // ---------------------------------------------------------------- dragons
    /** Wild dragon air moves: 1 hovering breath, 2 dive and bite, 3 strafing breath run, 4 land and fight on foot. */
    public static int dragonAttack(double hDist,double above,boolean grounded,boolean sheltered,float hp,int airTicks,int last,double roll){
        double[] s=new double[5];
        if(!grounded){s[1]=3;s[2]=1.5;}
        else{
            s[1]=sheltered?0:hDist>=8&&hDist<=20?2.5:1.2;
            s[2]=above>5?(sheltered?.3:2.2)+(last==1?1:0):.4;
            s[3]=sheltered?0:hDist>10?2.4:1;
            s[4]=hp<.35F?0:sheltered?3.5:airTicks>320?2:0;
        }
        return best(s,last,0,roll,1);
    }
    /** Hurt badly once, a wild dragon breaks off to its nest and gathers itself before it comes back. */
    public static boolean dragonFlees(float hp,boolean fled){return !fled&&hp<.22F;}
    public enum Follow { STAY, WALK, FLY, LAND, TELEPORT }
    /** A tame dragon's way back to its owner: walk when near, take wing when far, high or stuck, land beside them. */
    public static Follow follow(double dist,double ownerAbove,boolean flying,boolean ownerAirborne,int stuck){
        if(dist>64)return Follow.TELEPORT;
        if(flying)return dist<10&&!ownerAirborne&&ownerAbove<4?Follow.LAND:Follow.FLY;
        if(dist>22||ownerAirborne||ownerAbove>5||stuck>=8)return Follow.FLY;
        return dist>7?Follow.WALK:Follow.STAY;
    }
    private Tactics(){}
}
