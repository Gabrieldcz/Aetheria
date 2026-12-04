package com.aetheria.client;

import com.aetheria.dragon.ElementalDragonEntity;
import com.aetheria.entity.CitizenEntity;
import com.aetheria.entity.EchoGuideEntity;
import com.aetheria.entity.StoryNpcEntity;
import com.aetheria.entity.TravelerEntity;
import com.aetheria.network.AlliesPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.Tameable;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.player.PlayerEntity;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Quem está do lado do jogador local, até onde o cliente consegue saber: os colegas de clã que o servidor informou, o que eles ou
 * o jogador domesticaram, dragões domesticados e qualquer coisa que um deles esteja montando. Usado só para manter amigos e espectadores fora
 * da trava de mira; só o servidor decide quem pode ser ferido.
 */
@Environment(EnvType.CLIENT)
public final class ClientAllies {
    private static final Set<UUID> MATES=new HashSet<>();

    public static void receive(AlliesPayload p){MATES.clear();MATES.addAll(p.mates());}
    public static void reset(){MATES.clear();}
    public static boolean mate(UUID id){return id!=null&&MATES.contains(id);}
    public static int count(){return MATES.size();}

    /** O jogador, um colega de clã ou de time, seus pets e invocações, um dragão domesticado, ou uma montaria em que um deles esteja. */
    public static boolean friendly(PlayerEntity me,Entity e){
        if(e==me)return true;
        if(e instanceof PlayerEntity other)return mate(other.getUuid())||me.isTeammate(other);
        if(e instanceof Tameable pet){UUID owner=pet.getOwnerUuid();if(owner!=null&&(owner.equals(me.getUuid())||mate(owner)))return true;}
        if(e instanceof ElementalDragonEntity dragon&&!dragon.wild())return true;
        for(Entity rider:e.getPassengerList())if(rider==me||rider instanceof PlayerEntity other&&(mate(other.getUuid())||me.isTeammate(other)))return true;
        return false;
    }
    /** Moradores, personagens da história, guias, viajantes e mercadores: ninguém em quem uma trava deva parar. */
    public static boolean bystander(Entity e){
        return e instanceof CitizenEntity||e instanceof StoryNpcEntity||e instanceof EchoGuideEntity||e instanceof TravelerEntity||e instanceof MerchantEntity;
    }
    private ClientAllies(){}
}
