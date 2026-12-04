package com.aetheria.util;

import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import java.util.*;

/**
 * Onde, no momento, dói ficar parado por causa da habilidade de um jogador: poças em chamas, ácido, leitos de espinhos, nuvens de
 * tempestade, o círculo avisado de um meteoro. O código de conjuração registra um círculo com tempo de vida; a IA das criaturas pergunta
 * se está dentro de um e sai andando (veja {@link Tactics#leavesHazard}). Uma lista curta percorrida linearmente: as habilidades a mantêm
 * minúscula, ela é podada enquanto é lida e nada aqui toca no mundo.
 */
public final class HazardZones {
    /** {@code telegraph}: um golpe avisado que ainda não caiu (só os espertos leem esses), ao contrário de uma poça. */
    public record Zone(int id,RegistryKey<World> world,double x,double y,double z,double radius,long until,UUID owner,boolean telegraph){
        public boolean covers(double px,double py,double pz,double margin){
            double dx=px-x,dz=pz-z,r=radius+margin;
            return dx*dx+dz*dz<r*r&&py>y-2.5&&py<y+4;
        }
    }
    private static final int CAP=96;
    private static final ArrayList<Zone> ZONES=new ArrayList<>();
    private static int next;
    public static void add(ServerWorld w,Vec3d c,double radius,int ticks,UUID owner,boolean telegraph){
        if(radius<=0||ticks<=0)return;
        if(ZONES.size()>=CAP)ZONES.removeFirst();
        ZONES.add(new Zone(++next,w.getRegistryKey(),c.x,c.y,c.z,radius,w.getTime()+ticks,owner,telegraph));
    }
    /** A zona que cobre um ponto (com meia largura do corpo como margem), ou null; zonas expiradas são descartadas no caminho. */
    public static Zone at(World w,double x,double y,double z,double margin){
        if(ZONES.isEmpty())return null;
        long now=w.getTime();var key=w.getRegistryKey();Zone found=null;
        for(var it=ZONES.iterator();it.hasNext();){
            var zone=it.next();
            if(zone.world()!=key)continue;
            if(zone.until()<=now){it.remove();continue;}
            if(found==null&&zone.covers(x,y,z,margin))found=zone;
        }
        return found;
    }
    public static boolean any(){return !ZONES.isEmpty();}
    public static int size(){return ZONES.size();}
    public static void clear(){ZONES.clear();}
    public static void forget(UUID owner){ZONES.removeIf(zone->owner.equals(zone.owner()));}
    private HazardZones(){}
}
