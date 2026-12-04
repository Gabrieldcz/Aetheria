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
 * Who is on the local player's side, as far as the client can tell: the clanmates the server named, whatever they or
 * the player tamed, tamed dragons, and anything one of them rides. Used only to keep friends and bystanders out of
 * the aim lock; the server alone decides who can be hurt.
 */
@Environment(EnvType.CLIENT)
public final class ClientAllies {
    private static final Set<UUID> MATES=new HashSet<>();

    public static void receive(AlliesPayload p){MATES.clear();MATES.addAll(p.mates());}
    public static void reset(){MATES.clear();}
    public static boolean mate(UUID id){return id!=null&&MATES.contains(id);}
    public static int count(){return MATES.size();}

    /** The player, a clanmate or teammate, their pets and summons, a tamed dragon, or a mount one of them is on. */
    public static boolean friendly(PlayerEntity me,Entity e){
        if(e==me)return true;
        if(e instanceof PlayerEntity other)return mate(other.getUuid())||me.isTeammate(other);
        if(e instanceof Tameable pet){UUID owner=pet.getOwnerUuid();if(owner!=null&&(owner.equals(me.getUuid())||mate(owner)))return true;}
        if(e instanceof ElementalDragonEntity dragon&&!dragon.wild())return true;
        for(Entity rider:e.getPassengerList())if(rider==me||rider instanceof PlayerEntity other&&(mate(other.getUuid())||me.isTeammate(other)))return true;
        return false;
    }
    /** Townsfolk, story characters, guides, travellers and traders: nobody a lock should ever settle on. */
    public static boolean bystander(Entity e){
        return e instanceof CitizenEntity||e instanceof StoryNpcEntity||e instanceof EchoGuideEntity||e instanceof TravelerEntity||e instanceof MerchantEntity;
    }
    private ClientAllies(){}
}
