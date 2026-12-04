package com.aetheria.util;

import java.util.Locale;

/** Como um número de dano flutuante é lido, cresce e sobe. Puro, para que os testes de unidade o fixem sem o jogo. */
public final class DamageNumberRules {
    /** Ticks que um número vive. */
    public static final int LIFE=26;

    /** 12 para 12.4, 7,2 para 7.2 (vírgula para leitores que a usam), 3 para 3.0: números inteiros de dez para cima, uma casa decimal abaixo disso. */
    public static String format(float amount,boolean comma){
        if(!Float.isFinite(amount)||amount<0)amount=0;
        if(amount>=9.95F)return Integer.toString(Math.round(amount));
        String s=String.format(Locale.ROOT,"%.1f",amount);
        if(s.endsWith(".0"))s=s.substring(0,s.length()-2);
        return comma?s.replace('.',','):s;
    }
    /** O tamanho de um número: um pouco maior para golpes mais fortes (pelo logaritmo), maior para um crítico ou uma reação. */
    public static float scale(float amount,boolean crit,boolean reaction,boolean heal){
        float s=.026F*(1F+Math.min(.45F,(float)Math.log10(1+Math.max(0,amount))*.18F));
        if(crit)s*=1.3F;
        if(reaction)s*=1.35F;
        if(heal)s*=.95F;
        return s;
    }
    /**
     * Como um número é redimensionado conforme a distância até o olho. Um número é desenhado no mundo, então, sem ajuste,
     * encheria a tela a um braço de distância e sumiria do outro lado de um campo: dentro de cinco blocos ele encolhe com a distância (mantém
     * o tamanho que tem a cinco), e a partir de catorze blocos cresce um pouco para continuar legível.
     */
    public static float distanceScale(double blocks){
        if(!(blocks>0))return .35F;
        if(blocks<5)return (float)Math.max(.35,blocks/5);
        return (float)Math.min(1.8,Math.max(1,blocks/14));
    }
    /** Blocos que um número subiu depois de t ticks: rápido no início, assentando enquanto desaparece; nunca volta a cair. */
    public static double rise(float t){double k=Math.max(0,Math.min(1,t/LIFE));return 1.05*(1-(1-k)*(1-k));}
    /** Opacidade depois de t ticks: total por dois terços da vida, depois sumindo até nada. */
    public static float alpha(float t){return t>LIFE*.66F?Math.max(0F,1F-(t-LIFE*.66F)/(LIFE*.34F)):1F;}

    private DamageNumberRules(){}
}
