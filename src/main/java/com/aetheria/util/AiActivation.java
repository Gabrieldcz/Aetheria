package com.aetheria.util;
import net.minecraft.entity.mob.MobEntity;
/**
 * Mobs que ninguém está olhando pensam com menos frequência. Uma criatura ou cidadão longe de todos os jogadores (além de 24 blocos) e
 * fora do campo de visão de todos roda a sua IA um tick em cada quatro; física, gravidade e colisões ainda rodam todo
 * tick, e qualquer um em combate, montado, preso por guia ou ferido continua totalmente acordado. Como as faixas de ativação dos softwares de
 * servidor, mas baseado no que os jogadores realmente conseguem ver.
 *
 * <p>Duas coisas impedem que a economia custe comportamento. Primeiro, só o <i>pensamento</i> é pulado: um mob que está
 * percorrendo um caminho mantém os pés ({@link #motor}) em todo tick, para não andar três ticks às cegas entre
 * pensamentos, passando da esquina, saindo do adarve ou batendo no batente da porta. Segundo, qualquer um com assunto urgente
 * ({@link #urgent}: fugindo, recuando, correndo para um alarme, pegando fogo, de escudo erguido) nunca cochila. O que sobra
 * para cochilar é ficar parado, esperar e passear, quando um pensamento a cada quatro ticks basta. Um mob cochilando pensa exatamente
 * nos ticks em que {@code (age+id)%STRIDE==0}; código que roda dentro de goals ou de {@code mobTick} deve, portanto, usar
 * contagens regressivas ou fases múltiplas do passo, nunca uma fase como {@code %100==50}, que não pode cair num deles.</p>
 */
public final class AiActivation {
    private static final double NEAR=24*24,SEEN=128*128,FOV_COS=.25;
    /** Um mob cochilando pensa um tick a cada tantos. */
    public static final int STRIDE=4;
    /** -Daetheria.noCull=true desliga as economias baseadas na visão, para testes A/B de desempenho. */
    public static final boolean ENABLED=!Boolean.getBoolean("aetheria.noCull");
    public static boolean dormant(MobEntity m){
        if(!ENABLED||m.getWorld().isClient()||(m.age+m.getId())%STRIDE==0)return false;
        if(m.getTarget()!=null||m.hasPassengers()||m.hasVehicle()||m.hurtTime>0||m.isLeashed())return false;
        if(urgent(m))return false;
        for(var p:m.getWorld().getPlayers()){
            if(p.isSpectator())continue;
            double d2=p.squaredDistanceTo(m);
            if(d2<NEAR)return false;
            if(d2<SEEN){
                var look=p.getRotationVec(1F);var eye=p.getEyePos();
                double dx=m.getX()-eye.x,dy=m.getBodyY(.5)-eye.y,dz=m.getZ()-eye.z;
                if(look.x*dx+look.y*dy+look.z*dz>FOV_COS*Math.sqrt(d2))return false; // dentro do cone de visão
            }
        }
        return true;
    }
    /**
     * Assuntos que não esperam plateia. Um cidadão diz isso ele mesmo (fugindo de um monstro, um guarda recuando ou
     * correndo para um portão cujo sino toca, um escudo erguido, uma conversa em andamento); para o resto é estar pegando fogo, ter
     * sido atingido nos últimos cinco segundos, ou estar com pressa (um rebanho em fuga e uma retirada correm a 1,3 ou mais, enquanto
     * passear, pastar e a rotina diária ficam em 1 ou menos).
     */
    public static boolean urgent(MobEntity m){
        if(m.isOnFire()||m.isUsingItem())return true;
        if(m.getAttacker()!=null&&m.age-m.getLastAttackedTime()<100)return true;
        if(m instanceof com.aetheria.entity.CitizenEntity c)return c.urgent();
        return !m.getNavigation().isIdle()&&m.getMoveControl().getSpeed()>=1.25;
    }
    /**
     * A parte de um tick de IA pulado que nunca é pulada: os pés. Enquanto um caminho está sendo seguido, a navegação ainda
     * o avança e os controles de movimento e de pulo ainda conduzem, exatamente como num tick acordado, para que o corpo nunca seja levado
     * às cegas pela velocidade de três ticks atrás. Goals, escolha de alvo e {@code mobTick} (a parte custosa) continuam
     * pulados. Um mob parado não custa nada aqui. Na água ou na lava o controle de pulo é deixado em paz: lá "pular"
     * é como um animal terrestre se mantém flutuando (SwimGoal o ativa nos ticks de pensamento), e limpá-lo entre pensamentos
     * deixaria afundar um nadador cochilando.
     */
    public static void motor(MobEntity m){
        if(m.getNavigation().isIdle())return;
        m.getNavigation().tick();m.getMoveControl().tick();
        if(!m.isTouchingWater()&&!m.isInLava())m.getJumpControl().tick();
    }
    private AiActivation(){}
}
