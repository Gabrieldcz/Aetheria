# Créditos e procedência

## Ecologia 0.12 — integração em validação

Alex's Mobs: modelos, texturas e sons de sbom_xela / Alexthe668, Carro1001, Paint_Ninja e colaboradores. Fonte: https://github.com/AlexModGuy/AlexsMobs, commit `09755dade2cfbdf14839e026d3af446f9d3ff843`, ramo 1.20. Licença LGPL versão 3 declarada no projeto oficial: https://www.curseforge.com/minecraft/mc-mods/alexs-mobs/license. Os recursos derivados permanecem sob essa licença, independentemente da licença do código original de Aetheria.

84 modelos distintos convertidos para dados de geometria hierárquica, sem executar código do mod de origem e sem dependência de Citadel. Fontes preservadas em `third_party_sources/AlexsMobs/`, com manifesto de hashes; textos integrais LGPL/GPL em `src/main/resources/licenses/`. `docs/ecology-asset-manifest.json` identifica geometria, textura, camadas e modificações. Foram omitidos acessórios opcionais (chapéu/microfone, rodas de corrida e bolha), alinhado o apoio do modelo e adaptada a lula para uma pose horizontal. Movimentos numéricos resolvidos foram convertidos para dados; movimentos complementares, comportamento e integração são de Aetheria.

Os arquivos OGG utilizados são cópias das fontes licenciadas; eventos têm legendas pt_br/en_us. Camadas do polvo e olhos do vórtice preservam os pixels originais. A textura do cágado é a variante verde completa, sem usar uma camada de casco isolada como textura principal.

114 ícones de materiais originais para Aetheria foram produzidos com a ferramenta integrada de geração de imagens. Atlases originais, instruções, hashes, seleção de recursos e conversão técnica 16×16 estão em `art_sources/ecology-0.12/`. Esses materiais não são usados para inflar a meta de cinquenta itens úteis.

Hybrid Aquatic não foi incorporado: a licença consultada é restritiva. Não há ativos desse projeto no pacote.

Modelos e texturas de terceiros anteriores: consulte **CREDITOS-MODELOS.md**, `third_party_sources/asset-manifest.json` e os textos completos em `src/main/resources/licenses/`. Esses créditos e respectivas licenças permanecem válidos; a atualização não substitui a autoria dos recursos anteriores.

Arsenal 0.10: cinquenta sprites, dezoito quadros adicionais de arcos e seis camadas de três conjuntos de armadura criados para Aetheria com a ferramenta integrada de geração de imagens. Originais, instruções, hashes e registro de conversão técnica estão em `art_sources/arsenal-0.10/`. Não há texturas externas novas neste marco. O mapa UV vanilla foi usado como referência técnica de áreas ocupadas, sem apresentar sua textura colorida como arte original.

Código de integração, receitas e definições nativas: desenvolvimento do projeto Ecos de Aetheria; licença do projeto em LICENSE. O uso dos modelos importados continua sujeito às respectivas licenças. Sons referenciados pelo arsenal são eventos existentes do Minecraft, sem redistribuir arquivos de áudio vanilla. Não foi produzido um novo pacote de áudio.


Marcenaria 0.11: três desenhos originais de porta produzidos com a ferramenta integrada de geração de imagens, usando as tábuas originais da 0.8 como referência. Originais, instruções e hashes em art_sources/woodwork-0.11. Conversão técnica para faces 16×16; painel inferior reaproveitado no alçapão correspondente. Placas usam o veio original em atlas 64×32 e geometria/fluxo nativos. A silhueta alpha do editor é apenas referência técnica de UV; seus pixels RGB vêm das tábuas originais. Modelos de inventário das placas são geometria JSON própria. Não há novos recursos de terceiros importados neste marco.

Herobrine visual (sessão 5): skin de Herobrine 1.0.0a / hbmod, domínio público conforme https://modrinth.com/mod/hbmod; proveniência em third_party_sources/herobrine-hbmod. Rig clássico nativo Minecraft, poses Aetheria; nenhuma dependência externa adicionada.

Música de chefes (Rodada Renascimento, F5, dezembro de 2026): treze temas novos (`sounds/music/`: `cerberus_battle`, `charon_battle`, `medusa_battle`, `brood_battle`, `hag_battle`, `headless_battle`, `scorpion_battle`, `warden_battle`, `wendigo_battle`, `leviathan_battle`, `lair_battle`, `dragon_battle`, `elemental_battle`) compostos para Aetheria em `tools/aetheria_score.py` e sintetizados por `tools/music_engine.py`, sem amostras, bancos de som ou trechos de terceiros. Mesma licença do projeto.

Nivelamento dos sons de Alex's Mobs (F16, 09/12/2026): 266 vozes em `sounds/ecology/` tiveram o volume igualado ao das vozes próprias do Aetheria (ganho e limitador suave, `tools/f16_sound_level.py`). Os arquivos como vieram estão em `art_sources/f16-sounds/ecology/`. A licença e a autoria continuam as da entrada acima.

Bibliotecas e mods dentro do jar (F17, 09/12/2026): o `build.gradle` empacota três mods de terceiros como jar-in-jar (`META-INF/jars/`), sem alteração. TerraBlender 1.21.1-4.1.0.8 (Glitchfiend, LGPL-3.0, https://github.com/Glitchfiend/TerraBlender), necessário para as regiões de bioma. Sodium mc1.21.1-0.6.13 (CaffeineMC / JellySquid, PolyForm Shield License 1.0.0, https://github.com/CaffeineMC/sodium) e EMI 1.1.24 (emilyploszaj, MIT, https://github.com/emilyploszaj/emi), ambos só de cliente e marcados como `modRuntimeOnly`. O Sodium fica no jar, sem alteração, por decisão de 15/12/2026: a PolyForm Shield permite distribuir cópias desde que os termos acompanhem, e eles vão dentro do jar dele e em `licenses/Sodium-PolyForm-Shield-1.0.0.txt`; ver `docs/BUGS.md`.
