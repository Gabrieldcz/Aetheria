package com.aetheria.util;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.aetheria.util.Tactics.*;

class TacticsTest {
    // ---------------------------------------------------------------- IA 2.0 (madrugada de 25/11/2026)
    @Test void aBiteTracksThenCommitsAndGivesUpOnPreyThatFled(){
        assertEquals(Windup.TRACK,windup(0,8,0));assertEquals(Windup.TRACK,windup(3,8,.5));assertEquals(Windup.COMMIT,windup(4,8,.5));assertEquals(Windup.COMMIT,windup(8,8,2));
        assertEquals(Windup.CANCEL,windup(1,8,WINDUP_ESCAPE+.1));assertEquals(Windup.CANCEL,windup(7,8,9));
        // O alcance cresce com o corpo e nunca fica abaixo do do lobo vanilla.
        assertEquals(.83,meleeReach(.6),1e-9);assertTrue(meleeReach(3)>meleeReach(1.5));assertTrue(meleeReach(10)<=.83+1.1+1e-9);
        assertTrue(meleeGap(1,.9,.6)<0);assertTrue(meleeGap(4,.9,.6)>1.5);
        // Um passo para trás é coberto pelo bote; uma esquiva de verdade não; os que dão bote alcançam mais longe.
        assertEquals(0,lunge(-.2,.9,false));assertTrue(lunge(.8,.9,false)>.8);assertEquals(0,lunge(3,.9,false));assertTrue(lunge(1.6,.9,true)>0);assertEquals(0,lunge(1.6,.9,false));
        // Ele cai na frente e ao alcance: não atrás da linha comprometida, não numa saliência acima da cabeça, não muito abaixo.
        assertTrue(meleeLands(0,1,0,1));assertTrue(meleeLands(.15,.5,.5,1));assertFalse(meleeLands(.5,1,0,1));assertFalse(meleeLands(0,-.8,0,1),"prey that slipped behind the committed line");
        assertTrue(meleeLands(-1,-.8,0,1),"pressed against it");assertFalse(meleeLands(0,1,2.2,1));assertFalse(meleeLands(0,1,-3,1));
    }
    @Test void stuckIsNoticedInOneSecond(){
        var s=new Stuck();assertEquals(4,STUCK_SAMPLES);
        assertFalse(s.sample(0,0,true,STUCK_SAMPLES));
        assertFalse(s.sample(.1,0,true,STUCK_SAMPLES));assertFalse(s.sample(.1,.1,true,STUCK_SAMPLES));assertFalse(s.sample(0,.1,true,STUCK_SAMPLES));
        assertTrue(s.sample(.2,0,true,STUCK_SAMPLES),"four still samples, five ticks apart: 20 ticks instead of the old 40");
        s.reset();assertFalse(s.sample(0,0,true,STUCK_SAMPLES));assertFalse(s.sample(2,0,true,STUCK_SAMPLES),"moving resets");assertEquals(0,s.samples());
        assertFalse(s.sample(2,0,false,STUCK_SAMPLES),"standing still on purpose is not stuck");
    }
    @Test void huntersRememberWherePreyWasAndThenLoseIt(){
        var m=new Memory();assertEquals(Memory.State.LOST,m.update(false,0,0,0,5),"never seen: nothing to hunt");
        assertEquals(Memory.State.SEEN,m.update(true,10,64,0,5));assertEquals(Memory.State.SEEN,m.update(true,12,64,0,5));
        // A visão se perde: ele vai para o último avistamento, nunca para onde a presa realmente está.
        assertEquals(Memory.State.TRACKING,m.update(false,30,64,30,5));double[] g=m.goal(0);assertEquals(12,g[0],1e-9);assertEquals(0,g[2],1e-9);
        m.arrived();assertEquals(Memory.State.SEARCHING,m.state());
        assertTrue(m.goal(0)[0]>12+4,"searches on along the way the prey was running");
        double[] a=m.goal(1),b=m.goal(2);assertTrue(Math.hypot(a[0]-b[0],a[2]-b[2])>2,"pack mates fan out round the corner");
        int ticks=5;while(m.update(false,99,64,99,5)!=Memory.State.LOST){ticks+=5;assertTrue(ticks<400);}
        assertTrue(ticks>=100&&ticks<=Memory.SEARCH_TICKS+10,"forgets after five to eight seconds, was "+ticks+" ticks");
        assertEquals(Memory.State.SEEN,m.update(true,1,64,1,5),"seen again: the hunt is back on");assertEquals(0,m.unseen());
    }
    @Test void creaturesWalkOutOfWhatBurnsThem(){
        double[] out=exitPoint(2,0,0,0,3,1,-10,0);assertEquals(4,out[0],1e-9);assertEquals(0,out[1],1e-9);
        assertEquals(4,exitPoint(0,0,0,0,3,1,-10,0)[0],1e-9,"from dead centre it leaves away from the caster");
        assertTrue(leavesHazard(false,false,false,5));assertFalse(leavesHazard(false,false,false,0));assertFalse(leavesHazard(false,true,false,60),"never in the middle of a blow");
        assertFalse(leavesHazard(true,false,false,60));assertFalse(leavesHazard(false,false,true,20));assertTrue(leavesHazard(false,false,true,40));
        assertTrue(readsTelegraph(true,Role.BRAWLER,7,3));assertTrue(readsTelegraph(false,Role.CASTER,7,3));
        int readers=0;for(int id=0;id<800;id++)if(readsTelegraph(false,Role.BRAWLER,id,5))readers++;assertTrue(readers>200&&readers<400,"about one in three, was "+readers);
    }
    @Test void conjuredWallsAreVaultedSmashedOrWalkedRound(){
        assertEquals(WallMove.VAULT,wallMove(true,true,false,3,false));assertEquals(WallMove.SMASH,wallMove(false,true,true,3,true));
        assertEquals(WallMove.VAULT,wallMove(false,false,true,3,true));assertEquals(WallMove.AROUND,wallMove(false,false,true,3,false),"no headroom, no leap");
        assertEquals(WallMove.AROUND,wallMove(false,false,true,4,true));assertEquals(WallMove.AROUND,wallMove(false,false,false,1,true));
        assertTrue(heavy(.9,1.2,30,true));assertTrue(heavy(.9,1.2,240,false));assertTrue(heavy(1.8,1.7,40,false));assertFalse(heavy(.6,1.8,20,false));
        // O salto realmente passa o muro: integre-o com a gravidade (.08) e o arrasto (.98) do jogo.
        for(int h=1;h<=3;h++){double v=vaultSpeed(h),y=0,top=0;for(int i=0;i<80&&(v>0||y>0);i++){y+=v;top=Math.max(top,y);v=(v-.08)*.98;}assertTrue(top>h+.2,"a wall "+h+" high, apex "+top);assertTrue(top<h+1.6,"and not a flight: "+top);}
        double[] d=detours(1);assertEquals(6,d.length);assertEquals(Math.PI/4,d[0],1e-9);assertEquals(-Math.PI/4,d[1],1e-9);assertEquals(Math.PI*.75,Math.abs(d[5]),1e-9);assertEquals(-Math.PI/4,detours(-1)[0],1e-9);
        assertEquals(Unreachable.KEEP,unreachable(Role.BRAWLER,2,true,0));assertEquals(Unreachable.CIRCLE,unreachable(Role.BRAWLER,3,true,20));assertEquals(Unreachable.DISENGAGE,unreachable(Role.BRAWLER,5,true,205));
        assertEquals(Unreachable.HOLD_RANGE,unreachable(Role.CASTER,3,true,100));assertEquals(Unreachable.CIRCLE,unreachable(Role.CASTER,3,false,100));
    }
    @Test void wingsCircleStoopAndClimbAwayAndSteerPastThings(){
        assertEquals(Flight.CIRCLE,flight(Flight.CIRCLE,10,6,4,true,false));assertEquals(Flight.DIVE,flight(Flight.CIRCLE,30,6,4,true,false));
        assertEquals(Flight.CIRCLE,flight(Flight.CIRCLE,60,6,4,false,false),"the bite is not ready");
        assertEquals(Flight.DIVE,flight(Flight.DIVE,10,5,3,true,false));assertEquals(Flight.RECOVER,flight(Flight.DIVE,10,1,.3,true,true));assertEquals(Flight.RECOVER,flight(Flight.DIVE,50,5,3,true,false),"a missed stoop is not ridden into the ground");
        assertEquals(Flight.RECOVER,flight(Flight.RECOVER,5,3,2,true,false));assertEquals(Flight.CIRCLE,flight(Flight.RECOVER,30,8,3,true,false));assertEquals(Flight.CIRCLE,flight(Flight.RECOVER,12,8,5,true,false));
        // Livre = em frente; bloqueado = por cima, senão contornando pelo lado livre, senão por baixo, senão para trás.
        assertArrayEquals(new double[]{0,0},steer(false,true,true,true,true,1));
        assertEquals(2.5,steer(true,true,true,false,true,1)[1]);
        assertTrue(steer(true,false,true,true,true,-1)[0]>0);assertTrue(steer(true,true,false,true,true,1)[0]<0);
        assertEquals(-2,steer(true,true,true,true,false,1)[1]);assertTrue(Math.abs(steer(true,true,true,true,true,1)[0])>2.5);
    }
    @Test void thePackKeepsItsShape(){
        assertEquals(Stance.PRESS,packStance(Role.BRAWLER,Stance.STRAFE,0,2),"a brawler holds the prey for the casters behind it");
        assertEquals(Stance.STRAFE,packStance(Role.BRAWLER,Stance.STRAFE,2,0));assertEquals(Stance.RETREAT,packStance(Role.BRAWLER,Stance.RETREAT,0,2));
        assertEquals(Stance.STRAFE,packStance(Role.CASTER,Stance.KITE,1,0));assertEquals(Stance.KITE,packStance(Role.CASTER,Stance.KITE,0,0));
        assertTrue(holdRange(Role.CASTER,1)>holdRange(Role.CASTER,0));assertTrue(holdRange(Role.CASTER,1)<=maxRange(Role.CASTER));
        assertEquals(0,openAngle(0,Math.PI/2));assertEquals(1,openAngle(.2,0));assertEquals(-1,openAngle(-.2,0));assertEquals(-1,openAngle(Math.PI-.1,-Math.PI+.1),"wraps the short way round");
    }
    @Test void companionsPickTheRightFightAndComeToHeel(){
        double struck=companionScore(true,false,false,true,8,8,true),attacker=companionScore(false,true,false,true,2,2,true),hunter=companionScore(false,false,true,true,2,2,true),idle=companionScore(false,false,false,true,2,2,true);
        assertTrue(struck>attacker&&attacker>hunter&&hunter>idle&&idle>0,"owner's target, then the owner's attacker, then a hunter, then any hostile");
        assertTrue(companionScore(false,false,false,false,1,1,true)<0,"a bystander is not a target");assertTrue(companionScore(true,true,true,true,1,1,false)<0,"unreachable");assertTrue(companionScore(true,false,false,true,3,25,true)<0,"too far from the owner");
        assertEquals(Heel.TELEPORT,heel(23,false,false,0));assertEquals(Heel.TELEPORT,heel(12,false,false,6));assertEquals(Heel.STAY,heel(12,true,false,0));
        assertEquals(Heel.ASIDE,heel(2,false,true,0));assertEquals(Heel.FOLLOW,heel(9,false,false,0));assertEquals(Heel.STAY,heel(3,false,false,0));
        assertTrue(inTheWay(1.5,.9));assertFalse(inTheWay(1.5,.2));assertFalse(inTheWay(4,.99));
    }
    @Test void herobrineReadsTheFight(){
        // De perto ele responde com o combo ou a onda, nunca com um raio feito para distância.
        int near=herobrineAttack(3,0,false,0,1,1,1,1,2,false,0,0,0);assertTrue(near==5||near==3,"near "+near);
        // Um arqueiro à distância leva o raio.
        assertEquals(2,herobrineAttack(16,0,true,0,1,1,1,1,0,false,0,0,0));
        // Quem se esconde fora da visão recebe os buscadores, nunca um raio que precisa de linha de visão.
        int hid=herobrineAttack(14,0,false,60,1,1,1,1,0,false,0,0,0);assertNotEquals(2,hid);assertEquals(4,hid);
        // Quem fica parado a meia distância leva a cruz ou o meteoro.
        int camp=herobrineAttack(10,80,false,0,1,1,1,1,0,false,0,0,0);assertTrue(camp==7||camp==1||camp==8,"camp "+camp);
        // A ação própria da fase vence a vez sempre que cabe, e um padrão não roda três vezes seguidas.
        assertEquals(8,herobrineAttack(10,0,false,0,.2F,1,1,4,8,true,0,0,0));
        assertNotEquals(5,herobrineAttack(3,0,false,0,1,1,1,1,0,false,5,1,0));
        for(double roll=0;roll<1;roll+=.05){int a=herobrineAttack(8,30,roll>.5,0,.5F,.5F,0,2,1,roll>.3,3,0,roll);assertTrue(a>=1&&a<=8);}
    }
    @Test void herobrineGlidesInsteadOfSnapping(){
        double[] p=hoverPoint(0,0,5,0,5,Math.PI,.1);assertEquals(5,Math.hypot(p[0],p[1]),1e-9);assertEquals(.1,Math.abs(Math.atan2(p[1],p[0])),1e-9);
        double[] s=stepToward(0,0,0,10,0,0,.3);assertEquals(.3,s[0],1e-9);double[] e=stepToward(0,0,0,.1,0,0,.3);assertEquals(.1,e[0],1e-9);
        assertEquals(10,turn(0,90,10),1e-6);assertEquals(-10,turn(0,-90,10),1e-6);assertEquals(-190,turn(-170,170,30),1e-3); // dá a volta pelo caminho curto (-190 é 170)
    }
    @Test void abilitiesMapToArchetypesWithSaneBands(){
        assertEquals(Role.CASTER,role("arcane"));assertEquals(Role.POUNCER,role("leap"));assertEquals(Role.ZONER,role("quake"));assertEquals(Role.BRAWLER,role("bite"));
        for(var r:Role.values())assertTrue(minRange(r)<maxRange(r));
        assertTrue(castFits(Role.POUNCER,6));assertFalse(castFits(Role.POUNCER,18));assertFalse(castFits(Role.CASTER,1.5));assertFalse(castFits(Role.BRAWLER,12));
    }
    @Test void castersKeepTheirDistanceAndBrawlersCircleBetweenBites(){
        assertEquals(Stance.KITE,stance(Role.CASTER,3,1,1,0,false,true));
        assertEquals(Stance.STRAFE,stance(Role.CASTER,10,1,1,0,false,true));
        assertEquals(Stance.PRESS,stance(Role.CASTER,20,1,1,0,false,true));
        assertEquals(Stance.STRAFE,stance(Role.BRAWLER,2,1,1,0,false,false));
        assertEquals(Stance.PRESS,stance(Role.BRAWLER,2,1,1,0,false,true));
        assertEquals(Stance.STRAFE,stance(Role.POUNCER,6,1,1,0,false,true));
    }
    @Test void hurtLonersRetreatButElitesAndPacksHoldOn(){
        assertEquals(Stance.RETREAT,stance(Role.BRAWLER,2,.2F,.8F,0,false,true));
        assertEquals(Stance.PRESS,stance(Role.BRAWLER,2,.2F,.8F,2,false,true));
        assertEquals(Stance.RETREAT,stance(Role.BRAWLER,2,.1F,.8F,2,false,true));
        assertNotEquals(Stance.RETREAT,stance(Role.BRAWLER,2,.1F,.8F,0,true,true));
        assertEquals(Stance.PRESS,stance(Role.CASTER,3,.9F,.1F,0,false,true)); // um alvo morrendo é finalizado
        assertTrue(keepRetreating(20,.9F));assertTrue(keepRetreating(100,.3F));assertFalse(keepRetreating(100,.6F));assertFalse(keepRetreating(250,.1F));
    }
    @Test void packMembersFanOutSymmetrically(){
        assertEquals(0,flankAngle(0,4));assertEquals(0,flankAngle(3,1));
        assertEquals(-flankAngle(1,5),flankAngle(2,5),1e-9);assertTrue(Math.abs(flankAngle(3,5))>Math.abs(flankAngle(1,5)));
        for(int i=0;i<12;i++)assertTrue(Math.abs(flankAngle(i,12))<=Math.PI*.8+1e-9);
    }
    @Test void orbitStaysOnTheCircleAndTurnsTheAskedWay(){
        double[] p=orbit(0,0,5,0,4,.5,1);assertEquals(4,Math.hypot(p[0],p[1]),1e-9);assertTrue(p[1]>0);
        double[] q=orbit(0,0,5,0,4,.5,-1);assertTrue(q[1]<0);
    }
    @Test void shotsAimedAtTheMobAreSeenAndSidesteppedAcross(){
        double[] a=closestApproach(0,1,0,0,0,1,0,1,10);assertEquals(0,a[0],1e-9);assertEquals(10,a[1],1e-9);assertTrue(incoming(a,1.5));
        assertFalse(incoming(closestApproach(0,1,0,0,0,1,5,1,10),1.5)); // passa longe
        assertFalse(incoming(closestApproach(0,1,0,0,0,-1,0,1,10),1.5)); // voando para longe
        double[] s=sidestep(0,1,.3,10);assertEquals(0,s[1],1e-9);assertEquals(1,Math.abs(s[0]),1e-9);assertTrue(s[0]>0);
        assertTrue(aimedAt(.99,12));assertFalse(aimedAt(.99,3));assertFalse(aimedAt(.8,20));
    }
    @Test void everyPlayerShotIsDodgedByTheSameRule(){
        // Not seen, too fast to read, or already upon it: never dodged, however ready the mover is.
        assertEquals(0,dodgeChance(1,1.5,12,false),1e-12);assertEquals(0,dodgeChance(1,DODGE_SPEED+.01,12,true),1e-12);assertEquals(0,dodgeChance(1,1.5,DODGE_REACT-1,true),1e-12);
        // The farther off it is noticed, the better the chance, up to the mover's own readiness.
        double near=dodgeChance(.5,1.5,5,true),mid=dodgeChance(.5,1.5,9,true),far=dodgeChance(.5,1.5,13,true);
        assertTrue(near>0&&near<mid&&mid<far,near+" "+mid+" "+far);assertEquals(.5,far,1e-12);assertEquals(.5,dodgeChance(.5,1.5,24,true),1e-12);
        // The Geomancer's rock is weighed like an arrow of the same speed: the kind of shot is not part of the rule.
        assertEquals(dodgeChance(.25,AimMath.ROCK_SPEED,8,true),dodgeChance(.25,1.5,8,true),1e-12);
        assertEquals(1,dodgeChance(7,1,20,true),1e-12);
    }
    @Test void stuckNeedsRepeatedSamplesWithoutProgress(){
        var s=new Stuck();assertFalse(s.sample(0,0,true,3));assertFalse(s.sample(.1,0,true,3));assertFalse(s.sample(.1,.1,true,3));assertTrue(s.sample(.2,.1,true,3));
        assertFalse(s.sample(3,0,true,3)); // se moveu: contador zerado
        assertFalse(s.sample(3,0,false,1)); // quem não tenta se mover nunca está travado
    }
    @Test void stillnessCountsOnlyWhileTheTargetCamps(){
        var s=new Stillness();s.update(0,0,0,5);assertEquals(5,s.update(.5,0,.5,5));assertEquals(10,s.update(1,0,0,5));assertEquals(0,s.update(4,0,0,5));
    }
    @Test void preyFleesAwayButBendsTowardItsHerd(){
        double[] lone=fleeDirection(0,0,-5,0,0,0,false);assertEquals(1,lone[0],1e-9);
        double[] herd=fleeDirection(0,0,-5,0,5,8,true);assertTrue(herd[0]>0&&herd[1]>0);assertEquals(1,Math.hypot(herd[0],herd[1]),1e-9);
        double[] trap=fleeDirection(0,0,-5,0,-8,0,true);assertEquals(1,trap[0],1e-9); // nunca na direção da ameaça para se juntar ao bando
        assertTrue(wariness(true,false,false,false)>wariness(false,false,false,false));assertEquals(0,wariness(false,false,false,false));assertTrue(wariness(false,true,false,true)<wariness(false,false,false,true));assertEquals(0,wariness(true,false,true,true));
    }
    @Test void dailyRoutineDrinksAtDawnAndDuskAndGathersBeforeRest(){
        assertEquals(Routine.DRINK,routine(500,"day",false));assertEquals(Routine.ACTIVE,routine(6000,"day",false));assertEquals(Routine.DRINK,routine(11000,"day",false));
        assertEquals(Routine.GATHER,routine(12500,"day",false));assertEquals(Routine.ACTIVE,routine(18000,"night",false));assertEquals(Routine.DRINK,routine(13500,"night",false));
        assertEquals(Routine.ACTIVE,routine(500,"day",true));assertEquals(Routine.DRINK,routine(24000L*5+100,"day",false));
    }
    @Test void huntersCreepLurkAndBurst(){
        assertEquals(1.35,stalkSpeed(3,true,false,0));assertEquals(0,stalkSpeed(10,false,true,20));assertTrue(stalkSpeed(10,false,true,400)>0);
        assertTrue(stalkSpeed(12,false,false,0)<stalkSpeed(12,true,false,0));
    }
    @Test void beastsPickMovesThatFitTheRange(){
        assertEquals(1,beastAttack(0,12,1,0,true,0,0,0,0)); // o Minotauro investe de longe
        assertEquals(2,beastAttack(0,3,1,0,true,0,0,0,0));  // e golpeia de perto
        assertEquals(1,beastAttack(1,9,1,0,true,0,0,0,0));  // a Naja cospe à distância
        assertEquals(3,beastAttack(1,2,1,0,true,0,0,0,0));  // varrida de cauda quando cercada
        assertEquals(3,beastAttack(2,10,1,0,true,0,0,0,0)); // o Sineiro fisga quem foge mantendo distância
        assertEquals(4,beastAttack(2,6,.3F,0,true,0,0,0,0)); // e ergue os mortos quando ferido
        assertNotEquals(4,beastAttack(2,6,.3F,0,true,3,0,0,0)); // a menos que já estejam de pé
        assertEquals(3,beastAttack(3,8,1,0,true,0,0,0,0));  // a Vigia despeja torrentes num alvo a meia distância
        assertNotEquals(1,beastAttack(1,9,1,0,false,0,0,0,0)); // sem cuspe sem linha de visão
    }
    @Test void beastsDoNotLoopOneMoveAndPunishCampers(){
        assertNotEquals(2,beastAttack(0,3,1,0,true,0,2,1,0));
        assertEquals(1,beastAttack(0,7,1,Tactics.CAMPING,true,0,0,0,0));
        assertTrue(beastRecovery(1,true)<beastRecovery(1,false));assertTrue(beastRecovery(.2F,false)<beastRecovery(.9F,false));
        var picks=new HashSet<Integer>();var rng=new Random(4);for(int i=0;i<200;i++)picks.add(beastAttack(2,6,.5F,0,true,0,0,0,rng.nextDouble()));assertTrue(picks.size()>=2);
    }
    @Test void wardenAndLeviathanChooseBySituation(){
        assertEquals(2,wardenSpell(1,3,0,-1,0,0));assertEquals(1,wardenSpell(1,12,0,-1,0,0));assertNotEquals(3,wardenSpell(1,8,0,-1,0,0));
        assertEquals(0,wardenSpell(1,6,CAMPING,-1,0,0));
        for(int i=0;i<20;i++){int s=wardenSpell(3,5,i*7,i%4,1,i/20.0);assertTrue(s>=0&&s<=3);}
        assertEquals(2,leviathanAttack(9,true,0,true,0,0,0));assertEquals(1,leviathanAttack(12,false,0,true,0,0,0));assertEquals(3,leviathanAttack(5,false,CAMPING,true,0,0,0));
    }
    @Test void guardianDeckPrefersFittingPatternsButStillCoversAll(){
        assertFalse(guardianFits(5,12,true,0));assertTrue(guardianFits(5,4,true,0));assertFalse(guardianFits(2,10,false,0));assertFalse(guardianFits(4,10,true,CAMPING));
        // Close in, every pattern suits: each bag deals all six, never the same twice running.
        var deck=new BossEncounterRules.Deck();var rng=new Random(3);int last=0;
        for(int cycle=0;cycle<60;cycle++){var seen=new HashSet<Integer>();for(int i=0;i<6;i++){int n=deck.next(rng,a->guardianFits(a,4,true,0));assertNotEquals(last,n);last=n;assertTrue(seen.add(n));}assertEquals(6,seen.size());}
        // Fifteen blocks off, the combo (reach 6) and the wave (11) cannot land: F5 found them cast anyway when a bag was
        // refilled or only they were left. Now every draw suits the moment, and every pattern that suits still comes round.
        var far=new BossEncounterRules.Deck();var drawn=new HashSet<Integer>();
        for(int i=0;i<300;i++){int n=far.next(rng,a->guardianFits(a,15,true,0));assertTrue(guardianFits(n,15,true,0),"drew "+n+" at 15 blocks");drawn.add(n);}
        assertEquals(Set.of(1,2,4,6),drawn);
        // Walking up to it again, the patterns that waited in the bag are dealt.
        var near=new HashSet<Integer>();for(int i=0;i<12;i++)near.add(far.next(rng,a->guardianFits(a,4,true,0)));
        assertTrue(near.contains(3)&&near.contains(5),"the combo and the wave come back when the foe is close: "+near);
    }
    @Test void dragonsChooseTheirAirMoves(){
        assertEquals(3,dragonAttack(16,4,true,false,1,0,1,0));    // um alvo distante no chão recebe um rasante (o sopro acabou de rodar)
        assertEquals(4,dragonAttack(10,10,true,true,1,0,0,0));    // escondido sob cobertura: ele pousa para desentocá-los
        assertEquals(2,dragonAttack(6,10,true,false,1,0,1,0));    // logo abaixo depois de um sopro: mergulho
        assertNotEquals(4,dragonAttack(6,10,true,true,.2F,400,0,0)); // muito ferido, ele fica no ar
        assertEquals(1,dragonAttack(6,2,false,false,1,0,0,0));    // um cavaleiro no ar enfrenta o sopro
        assertTrue(dragonFlees(.1F,false));assertFalse(dragonFlees(.1F,true));assertFalse(dragonFlees(.5F,false));
    }
    @Test void tameDragonsFollowSensibly(){
        assertEquals(Follow.TELEPORT,follow(80,0,false,false,0));assertEquals(Follow.STAY,follow(5,0,false,false,0));assertEquals(Follow.WALK,follow(12,0,false,false,0));
        assertEquals(Follow.FLY,follow(30,0,false,false,0));assertEquals(Follow.FLY,follow(12,8,false,false,0));assertEquals(Follow.FLY,follow(12,0,false,false,8));
        assertEquals(Follow.LAND,follow(6,0,true,false,0));assertEquals(Follow.FLY,follow(6,0,true,true,0));
    }
    @Test void aWingInAFightKeepsUpWithItsPreyAndAStoopCatchesARunner(){
        // O que o controle de movimento pede: a velocidade de voo da espécie (0,35) vezes a velocidade da manobra.
        double circle=1.1*.35,dive=1.45*.35;
        // O empurrão do próprio jogo deixa um caçador voador a cerca de metade do passo de caminhada (0,216 bloco por tick): o defeito antigo.
        assertTrue(Tactics.wingSpeed(.02F,dive)<.216*.6);
        // Na asa, em combate, ele agora acompanha quem anda, e no mergulho supera uma corrida (0,28).
        assertTrue(Tactics.wingSpeed(Tactics.WING_PUSH,circle)>=.19);assertTrue(Tactics.wingSpeed(Tactics.STOOP_PUSH,dive)>.28*1.4);
        // Nunca um míssil: bem abaixo de um bloco por tick mesmo com todas as entradas no teto.
        assertTrue(Tactics.wingSpeed(Tactics.STOOP_PUSH,5)<1);assertEquals(0,Tactics.wingSpeed(Tactics.STOOP_PUSH,-1),1e-9);
        // Um mergulho a partir da órbita (uns sete blocos) acaba bem dentro dos cinquenta ticks permitidos a um mergulho.
        assertTrue(7.1/Tactics.wingSpeed(Tactics.STOOP_PUSH,dive)<30);
    }
    @Test void startledSwimmersTryEveryOpenWayOutAndWanderersSettleForNearerWater(){
        var ways=Tactics.escapes(3,0);
        assertEquals(15,ways.length);
        // Primeiro direto para longe, no comprimento total; depois inclinado e mais curto, nunca de volta para a ameaça nos dez primeiros.
        assertEquals(12,ways[0][0],1e-9);assertEquals(0,ways[0][1],1e-9);
        for(int i=0;i<ways.length;i++){double l=Math.hypot(ways[i][0],ways[i][1]);assertTrue(l>=3.9&&l<=12.01);assertTrue(ways[i][0]>-.5,"way "+i+" runs at the threat");}
        double last=13;for(int i=0;i<ways.length;i+=5){double l=Math.hypot(ways[i][0],ways[i][1]);assertTrue(l<last);last=l;}
        // Sem direção dada (a ameaça está exatamente em cima dele): ainda um conjunto completo de caminhos.
        for(var w:Tactics.escapes(0,0))assertTrue(Double.isFinite(w[0])&&Double.isFinite(w[1]));
        // Um nadador vagando encurta sua primeira ideia passo a passo, nunca a alonga.
        assertEquals(1,Tactics.SWIM_SHORTER[0],1e-9);for(int i=1;i<Tactics.SWIM_SHORTER.length;i++)assertTrue(Tactics.SWIM_SHORTER[i]<Tactics.SWIM_SHORTER[i-1]&&Tactics.SWIM_SHORTER[i]>0);
    }
    @Test void aWideSwimmerNeverReachesAPathNodeTheWayTheGameMeasuresIt(){
        // Peixes pequenos (o bagre, a água-viva, o peixe-voador): um bloco de pegada, enviados para o mesmo ponto em que são medidos.
        for(float w:new float[]{.5F,.55F,.6F,.65F,.9F})assertFalse(Tactics.wideBodyMissesNodes(w),"width "+w);
        // A partir de um bloco de largura, a pegada tem dois ou mais de lado e os dois pontos se afastam 0,71 ou mais. O hipocampo
        // (1,0), o tubarão-cobra e o skelewag (1,2), o tubarão-martelo (1,35), a orca (2,6) e a baleia (3,8) são enviados a um
        // ponto que nunca contam como alcançado...
        for(float w:new float[]{1F,1.2F,1.35F,2.6F,3.8F})assertTrue(Tactics.wideBodyMissesNodes(w),"width "+w);
        // ...enquanto o urso-marinho (1,5), a serpente da maré (1,6) e a lula gigante (1,9) são largos o bastante para o próprio alcance cobri-lo.
        for(float w:new float[]{1.5F,1.6F,1.9F})assertFalse(Tactics.wideBodyMissesNodes(w),"width "+w);
        // O tubarão do tanque de QA: enviado a 0,71 de onde a chegada é medida, e a chegada pede 0,6.
        assertEquals(.6,Tactics.nodeReach(1.2F),1e-6);assertEquals(.5,Tactics.nodeReach(.5F),1e-6);
    }
    // ---------------------------------------------------------------- Renascimento, F3: blows that land
    @Test void aCastIsAimedWherePreyIsWalkingAndNeverFasterThanAWalk(){
        double[] still=lead(0,0,20,LEAD_WALK);assertEquals(0,still[0]);assertEquals(0,still[1]);
        assertEquals(0,lead(.01,.01,20,LEAD_WALK)[0],"a shuffle is not led");
        double[] walk=lead(.2,0,20,LEAD_WALK);assertEquals(4,walk[0],1e-9);assertEquals(0,walk[1],1e-9);
        double[] sprint=lead(.6,0,20,LEAD_WALK);assertEquals(LEAD_WALK*20,sprint[0],1e-9,"a sprint outruns the lead");
        double[] slant=lead(.3,-.4,10,LEAD_WALK);assertEquals(LEAD_WALK*10,Math.hypot(slant[0],slant[1]),1e-9);assertTrue(slant[0]>0&&slant[1]<0);
        assertEquals(0,lead(.2,0,0,LEAD_WALK)[0]);
        // The warning is drawn where the blow will fall and then stays put: longest for a circle, shortest for a bolt.
        assertTrue(commit(Cast.BOLT)<commit(Cast.LEAP)&&commit(Cast.LEAP)<commit(Cast.ZONE));assertTrue(commit(Cast.BOLT)>=8,"time to see a lane and step out of it");
        assertEquals(1,leadShare(Cast.BOLT));assertTrue(leadShare(Cast.ZONE)<leadShare(Cast.LEAP)&&leadShare(Cast.LEAP)<1);
        // Walking on is caught by a circle; sprinting through it gets out: the mark trails a sprinter by more than the radius.
        double ticks=commit(Cast.ZONE),walked=.2*ticks,led=lead(.2,0,ticks*leadShare(Cast.ZONE),LEAD_WALK)[0];
        assertTrue(walked-led<3,"a walker is "+(walked-led)+" from the mark when it falls");
        double sprinted=.56*ticks,ledSprint=lead(.56,0,ticks*leadShare(Cast.ZONE),LEAD_WALK)[0];
        assertTrue(sprinted-ledSprint>3,"a sprinter is "+(sprinted-ledSprint)+" from the mark");
    }
    @Test void aPouncerBitesBetweenLeapsInsteadOfCirclingOutOfReach(){
        assertEquals(Stance.STRAFE,stance(Role.POUNCER,6,1,1,0,false,true,true),"a leap is coming: it takes its distance");
        assertEquals(Stance.PRESS,stance(Role.POUNCER,6,1,1,0,false,true,false),"no leap for a while: it closes and bites");
        assertEquals(Stance.PRESS,stance(Role.POUNCER,2,1,1,0,false,true,true));
        assertEquals(stance(Role.POUNCER,6,1,1,0,false,true),stance(Role.POUNCER,6,1,1,0,false,true,true),"the older rule is the leap-ready case");
        for(Role r:new Role[]{Role.BRAWLER,Role.CASTER,Role.ZONER})for(double d:new double[]{1,5,9,16})
            assertEquals(stance(r,d,1,1,0,false,true,true),stance(r,d,1,1,0,false,true,false),r+" at "+d+" does not care about a leap");
        assertEquals(Stance.RETREAT,stance(Role.POUNCER,6,.1F,1,0,false,true,false),"badly hurt, it still runs");
    }
    @Test void reachIsMeasuredOnTheModelAndSwimmersHuntFasterThanTheyGraze(){
        // The same body with the reach its model gives it: the gap closes by exactly the difference.
        assertEquals(meleeGap(4,2,.6)+meleeReach(2)-2.5,meleeGap(4,2,.6,2.5),1e-9);
        assertTrue(meleeGap(3.9,2,.6,2.5)<=.2,"a drake's head is on its prey 3.9 blocks from its middle");assertTrue(meleeGap(3.9,2,.6)>1,"which the old rule of thumb left far out of reach");
        // Settled speed in water: push*input/(1-drag). A swimmer of ordinary speed hunts near four blocks a second.
        double input=.246,calm=FIN_CALM*input/.1*20,hunt=FIN_PUSH*input/.1*20;
        assertTrue(calm<1.5,"grazing drift "+calm);assertTrue(hunt>3.5&&hunt<4.5,"hunting "+hunt+" blocks a second");
    }
}
