package com.aetheria.client;

import com.aetheria.character.CharacterCatalog;
import net.minecraft.util.Language;

/**
 * Classes, lineages, abilities and talents in the player's language. The catalog (aetheria_classes.json) keeps the
 * Portuguese text; each piece has a key in the language files (class.aetheria.*, lineage.aetheria.*, ability.aetheria.*,
 * talent.aetheria.*), and the Portuguese stays as the fallback for a key a language lacks.
 */
public final class CharLang {
    // Language.get, not I18n.translate: these texts carry literal "%" signs (no arguments), which String.format would refuse.
    private static String t(String key,String fallback){var l=Language.getInstance();return l.hasTranslation(key)?l.get(key):fallback;}
    public static String name(CharacterCatalog.Ability a){return t("ability.aetheria."+a.id()+".name",a.name());}
    public static String description(CharacterCatalog.Ability a){return t("ability.aetheria."+a.id()+".description",a.description());}
    public static String name(CharacterCatalog.Talent x){return t("talent.aetheria."+x.id()+".name",x.name());}
    public static String description(CharacterCatalog.Talent x){return t("talent.aetheria."+x.id()+".description",x.description());}
    public static String name(CharacterCatalog.Vocation v){return t("class.aetheria."+v.id()+".name",v.name());}
    public static String description(CharacterCatalog.Vocation v){return t("class.aetheria."+v.id()+".description",v.description());}
    public static String role(CharacterCatalog.Vocation v){return t("class.aetheria."+v.id()+".role",v.role());}
    public static String lore(CharacterCatalog.Vocation v){return t("class.aetheria."+v.id()+".lore",v.lore());}
    public static String branch(CharacterCatalog.Vocation v,int i){return t("class.aetheria."+v.id()+".branch."+i,v.branches().get(i));}
    public static java.util.List<String> branches(CharacterCatalog.Vocation v){var out=new java.util.ArrayList<String>();for(int i=0;i<v.branches().size();i++)out.add(branch(v,i));return out;}
    public static java.util.List<String> generalBranches(){var g=CharacterCatalog.generalBranches();var out=new java.util.ArrayList<String>();for(int i=0;i<g.size();i++)out.add(t("talent.aetheria.general.branch."+i,g.get(i)));return out;}
    public static String name(CharacterCatalog.Lineage l){return t("lineage.aetheria."+l.id()+".name",l.name());}
    public static String description(CharacterCatalog.Lineage l){return t("lineage.aetheria."+l.id()+".description",l.description());}
    public static String trait(CharacterCatalog.Lineage l){return t("lineage.aetheria."+l.id()+".trait",l.trait());}
    public static String lore(CharacterCatalog.Lineage l){return t("lineage.aetheria."+l.id()+".lore",l.lore());}
    private CharLang(){}
}
