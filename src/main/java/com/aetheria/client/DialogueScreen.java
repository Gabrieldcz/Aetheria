package com.aetheria.client;

import com.aetheria.network.DialogueChoicePayload;
import com.aetheria.network.DialoguePayload;
import com.aetheria.network.NpcActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.List;

/**
 * A caixa de conversa: o mundo continua visível, o texto aparece letra por letra na voz de quem fala, e as
 * respostas aparecem quando a fala termina. Setas/W-S escolhem, Enter/Espaço/E/clique confirmam, 1-6 respondem direto; apertar
 * enquanto o texto ainda está aparecendo mostra tudo de uma vez.
 */
public final class DialogueScreen extends Screen {
    private static final int W=340,TEXT_W=W-28,GOLD=0xFFE6C36A,INK=0xFFF3EEE2,SHADE=0xE8121822,EDGE=0xFF8F7440;
    private final DialoguePayload data;
    private float shown;
    private int selected,lastBlip;
    private List<OrderedText> lines=List.of();

    public DialogueScreen(DialoguePayload data){super(Text.literal(said(data.name())));this.data=data;text=said(data.text());choices=data.choices().stream().map(DialogueScreen::said).toList();}
    /** What is shown: the line as sent, or, when it is a key of the language files (rumors of the Traveler's Diary), its translation. */
    private final String text;private final List<String> choices;
    static String said(String line){
        // a key with its arguments (DialogueService.line): the quest's title goes into the answer in the player's language;
        // a key may carry the words to show when this client's language files lack it (DialogueService.lineOr)
        // whole lines said one after the other (DialogueService.join), each with its own key and arguments
        if(line.indexOf(com.aetheria.dialogue.DialogueService.SEQ)>=0)return java.util.Arrays.stream(line.split(String.valueOf(com.aetheria.dialogue.DialogueService.SEQ))).map(DialogueScreen::said).collect(java.util.stream.Collectors.joining(" "));
        String sep=String.valueOf(com.aetheria.dialogue.DialogueService.ARG);
        int cut=line.indexOf(com.aetheria.dialogue.DialogueService.ARG);String head=cut<0?line:line.substring(0,cut);
        int or=head.indexOf(com.aetheria.dialogue.DialogueService.OR);String key=or<0?head:head.substring(0,or);
        if(!net.minecraft.client.resource.language.I18n.hasTranslation(key))return or<0?line:head.substring(or+1);
        if(cut<0)return net.minecraft.client.resource.language.I18n.translate(key);
        Object[] args=java.util.Arrays.stream(line.substring(cut+1).split(sep,-1)).map(DialogueScreen::said).toArray();
        return net.minecraft.client.resource.language.I18n.translate(key,args);
    }
    public DialoguePayload dialogue(){return data;}

    /** Gancho de QA: escolhe a resposta cuja ação começa com {@code tag} (accept/claim/next mantêm as palavras do paginador antigo). */
    public void action(String tag){
        if(tag.equals("next")){ClientPlayNetworking.send(new NpcActionPayload(data.entity(),0,data.quest(),"next"));return;}
        String want=switch(tag){case "accept"->"quest_start";case "claim"->"quest_claim";default->tag;};
        for(int i=0;i<data.tags().size();i++)if(data.tags().get(i).startsWith(want)){choose(i);return;}
        // A resposta pode estar uma página adiante (a página da quest): ir até lá pelo paginador antigo.
        ClientPlayNetworking.send(new NpcActionPayload(data.entity(),0,data.quest(),tag));
    }

    @Override protected void init(){lines=textRenderer.wrapLines(Text.literal(text),TEXT_W);}

    private boolean typing(){return shown<text.length();}
    private void finish(){shown=text.length();}

    private void choose(int index){
        if(index<0||index>=choices.size())return;
        client.getSoundManager().play(PositionedSoundInstance.master(net.minecraft.sound.SoundEvents.UI_BUTTON_CLICK.value(),1.4F,.35F));
        ClientPlayNetworking.send(new DialogueChoicePayload(data.entity(),index));
    }

    private void confirm(){
        if(typing()){finish();return;}
        if(choices.isEmpty())close();else choose(selected);
    }

    @Override public void tick(){
        if(!typing())return;
        float before=shown;
        shown=Math.min(text.length(),shown+1.6F);
        // Uma sílaba suave a cada poucas letras, na voz de quem fala.
        for(int i=(int)before;i<(int)shown;i++){
            char ch=text.charAt(i);
            if(Character.isLetter(ch)&&i-lastBlip>=3){
                lastBlip=i;
                var blip=com.aetheria.registry.ModSounds.get("voice_blip");
                if(blip!=null)client.getSoundManager().play(PositionedSoundInstance.master(blip,data.voice()*(.94F+(ch%7)*.02F),.32F));
            }
        }
    }

    @Override public boolean keyPressed(int key,int scan,int mods){
        int n=choices.size();
        if(key==GLFW.GLFW_KEY_ESCAPE){close();return true;}
        if(!typing()&&n>0){
            if(key==GLFW.GLFW_KEY_UP||key==GLFW.GLFW_KEY_W){selected=Math.floorMod(selected-1,n);tickSound();return true;}
            if(key==GLFW.GLFW_KEY_DOWN||key==GLFW.GLFW_KEY_S){selected=Math.floorMod(selected+1,n);tickSound();return true;}
            if(key>=GLFW.GLFW_KEY_1&&key<GLFW.GLFW_KEY_1+n){choose(key-GLFW.GLFW_KEY_1);return true;}
        }
        if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_SPACE||key==GLFW.GLFW_KEY_E||key==GLFW.GLFW_KEY_KP_ENTER){confirm();return true;}
        return super.keyPressed(key,scan,mods);
    }

    private void tickSound(){client.getSoundManager().play(PositionedSoundInstance.master(net.minecraft.sound.SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(),1.8F,.2F));}

    @Override public boolean mouseClicked(double mx,double my,int button){
        if(!typing())for(int i=0;i<choices.size();i++)if(inside(choiceBox(i),mx,my)){choose(i);return true;}
        confirm();return true;
    }

    @Override public void mouseMoved(double mx,double my){
        if(!typing())for(int i=0;i<choices.size();i++)if(inside(choiceBox(i),mx,my))selected=i;
    }

    private int[] box(){
        int h=26+Math.max(3,lines.size())*11+(typing()||choices.isEmpty()?0:6+choices.size()*14);
        int x=width/2-W/2,y=height-h-46;
        return new int[]{x,y,W,h};
    }
    private int[] choiceBox(int i){var b=box();int top=b[1]+18+Math.max(3,lines.size())*11+6;return new int[]{b[0]+12,top+i*14-2,W-24,13};}
    private static boolean inside(int[] r,double mx,double my){return mx>=r[0]&&mx<r[0]+r[2]&&my>=r[1]&&my<r[1]+r[3];}

    @Override public void renderBackground(DrawContext c,int mx,int my,float dt){}

    @Override public void render(DrawContext c,int mx,int my,float dt){
        var b=box();int x=b[0],y=b[1],h=b[3];
        // Caixa: vidro escuro com filete duplo dourado; o nome fica numa aba acima do canto esquerdo.
        com.aetheria.client.ui.UiKit.framed(c,x-4,y-4,W+8,h+8);
        int nameW=textRenderer.getWidth(title)+40;
        c.drawGuiTexture(com.aetheria.client.ui.UiKit.BANNER,x+6,y-18,nameW,22);
        c.drawTextWithShadow(textRenderer,title,x+26,y-11,0xFFFFE9B0);
        // Texto, revelado letra por letra ao longo das linhas quebradas.
        int budget=(int)shown,ty=y+14;
        for(var line:lines){
            var sb=new StringBuilder();
            line.accept((i,style,cp)->{sb.appendCodePoint(cp);return true;});
            String s=sb.toString();
            if(budget<=0)break;
            c.drawTextWithShadow(textRenderer,s.substring(0,Math.min(s.length(),budget)),x+14,ty,INK);
            budget-=s.length()+(s.endsWith(" ")?0:1);ty+=11;
        }
        if(!typing()){
            if(choices.isEmpty()){
                if((System.currentTimeMillis()/400)%2==0)c.drawTextWithShadow(textRenderer,"▼",x+W-18,y+h-14,GOLD);
            }else for(int i=0;i<choices.size();i++){
                var r=choiceBox(i);boolean on=i==selected;
                if(on){c.fillGradient(r[0],r[1],r[0]+r[2],r[1]+r[3],0x305CDECE,0x105CDECE);c.fill(r[0],r[1]+r[3]-1,r[0]+r[2],r[1]+r[3],0x80E6C36A);}
                c.drawTextWithShadow(textRenderer,(on?"✦ ":"   ")+choices.get(i),r[0]+4,r[1]+3,on?GOLD:0xFFC9CED6);
            }
        }
    }

    @Override public boolean shouldPause(){return false;}
}
