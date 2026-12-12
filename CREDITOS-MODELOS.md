# Créditos dos modelos e texturas

Os recursos abaixo foram adaptados para Minecraft Fabric 1.21.1 em 20/10/2026. Aetheria não é um projeto oficial desses autores.

- **Ice and Fire**, Raptorfarian, Alexthe666 e colaboradores: https://github.com/AlexModGuy/Ice_and_Fire — LGPL-3.0. Conversão de geometria Java/Tabula para JSON, animações e comportamento de Aetheria. Texturas originais. Fontes originais, modelos convertidos e licenças acompanham esta distribuição.
- **Mystical Wildlife**, Lykrast e colaboradores: https://github.com/Lykrast/MysticalWildlife — MIT. Geometria e texturas convertidas; animações e comportamento adaptados.
- **mc-blockbench-models**, FrenchKrab: https://github.com/FrenchKrab/mc-blockbench-models — CC BY 4.0 (https://creativecommons.org/licenses/by/4.0/). Conversão de hierarquia, coordenadas e UV para atlas; animações adaptadas.

As licenças completas estão em `src/main/resources/licenses/` e dentro do JAR. Os commits exatos e arquivos originais estão em `third_party_sources/asset-manifest.json`. Modificações e fontes correspondentes dos modelos LGPL são fornecidas sem restrições adicionais; os JSONs podem ser substituídos por um pacote de recursos. Nenhum código do Citadel ou GeckoLib é necessário para carregar esses modelos.

| Criatura | Registro | Cubos | Origem | Licença |
|---|---|---:|---|---|
| Serpe Emplumada | `feathered_wyrm` | 44 | Ice and Fire | LGPL-3.0-only |
| Cocatriz dos Espinhos | `thorn_cockatrice` | 32 | Ice and Fire | LGPL-3.0-only |
| Ciclope Rúnico | `runic_cyclops` | 26 | Ice and Fire | LGPL-3.0-only |
| Mandíbula das Dunas | `dune_maw` | 38 | Ice and Fire | LGPL-3.0-only |
| Fera da Geada | `frost_beast` | 28 | Ice and Fire | LGPL-3.0-only |
| Carniçal das Criptas | `crypt_ghoul` | 9 | Ice and Fire | LGPL-3.0-only |
| Rastejante das Raízes | `root_scuttler` | 33 | Ice and Fire | LGPL-3.0-only |
| Espectro da Lanterna | `lantern_wraith` | 14 | Ice and Fire | LGPL-3.0-only |
| Górgona Lunar | `moon_gorgon` | 99 | Ice and Fire | LGPL-3.0-only |
| Hipocampo de Coral | `coral_hippocampus` | 34 | Ice and Fire | LGPL-3.0-only |
| Hipogrifo das Nuvens | `cloud_hippogryph` | 61 | Ice and Fire | LGPL-3.0-only |
| Zangão de Âmbar | `amber_drone` | 37 | Ice and Fire | LGPL-3.0-only |
| Soldado de Âmbar | `amber_soldier` | 32 | Ice and Fire | LGPL-3.0-only |
| Operário de Âmbar | `amber_worker` | 32 | Ice and Fire | LGPL-3.0-only |
| Matriarca de Âmbar | `amber_queen` | 36 | Ice and Fire | LGPL-3.0-only |
| Louva-a-deus Esmeralda | `amber_sentinel` | 37 | Ice and Fire | LGPL-3.0-only |
| Fada da Clareira | `glade_pixie` | 12 | Ice and Fire | LGPL-3.0-only |
| Ave de Bronze | `bronze_raptor` | 44 | Ice and Fire | LGPL-3.0-only |
| Troll Musgoso | `moss_troll` | 33 | Ice and Fire | LGPL-3.0-only |
| Draco de Brasa | `ember_drake` | 104 | Ice and Fire | LGPL-3.0-only |
| Draco Boreal | `frost_drake` | 110 | Ice and Fire | LGPL-3.0-only |
| Serpente das Marés | `tide_serpent` | 36 | Ice and Fire | LGPL-3.0-only |
| Caranguejo de Cristal | `river_crab` | 41 | FrenchKrab | CC-BY-4.0 |
| Rena da Aurora | `aurora_reindeer` | 24 | FrenchKrab | CC-BY-4.0 |
| Íbex das Runas | `rune_ibex` | 20 | FrenchKrab | CC-BY-4.0 |
| Broto Andarilho | `walking_sapling` | 23 | FrenchKrab | CC-BY-4.0 |
| Cicáptera | `cicaptera` | 10 | Mystical Wildlife | MIT |
| Espreitador Aveludado | `velvet_lurker` | 7 | Mystical Wildlife | MIT |
| Plumper da Clareira | `glade_plumper` | 5 | Mystical Wildlife | MIT |
| Vrontossauro | `vrontausaurus` | 11 | Mystical Wildlife | MIT |

## Recursos adicionados em 0.5.0

- cleannrooster, coleção forg-cleannrooster-assets, MIT. Modelos Gemini e Archmagefire; animações Gemini/Magus; armaduras runegleam/runeblaze e ícones de armas (entre eles `hexblade`, a Lâmina do Vazio, sem alteração). Commit a1ca6f85e56ae4fbcca31aca3c1981b190dc31a8. https://github.com/cleannrooster/forg-cleannrooster-assets
- Conversões de UV, hierarquia e coordenadas; amostragem de clipes; animação, combates e construções de Aetheria. Originais e verificações de integridade em third_party_sources/cleannrooster.
- TerraBlender Fabric 1.21.1-4.1.0.8, Glitchfiend/Adubbz, LGPL v3. Biblioteca incluída sem alterações. Fontes correspondentes em third_party_sources/terrablender. https://github.com/Glitchfiend/TerraBlender/tree/1.21.1


## Marés Vivas — 0.6.0

- **Kenney, Retro Textures Fantasy**, https://kenney.nl/assets/retro-textures-fantasy — CC0 1.0. Mosaicos e pavimento de pedra: `floor_tiles_blue_small.png` e `floor_stone_pattern_small_depth.png`, sem alterações de pixels. Arquivo original completo em `third_party_sources/kenney/original.zip`; licença no JAR.
- **Ice and Fire**, https://github.com/AlexModGuy/Ice_and_Fire — LGPL 3.0. Leviatã: modelo SeaSerpent, textura teal e 12 poses Tabula de nado, mordida e rugido. Commit e fontes originais no manifesto. Conversão nativa, interpolação, combate, magia e arquitetura implementados no Aetheria. A Serpente das Marés existente também usa as poses de nado.
- Coração, amuleto e partes da lança referenciam os recursos nativos do Minecraft disponibilizados pelo próprio jogo. Não são apresentados como arte original da equipe. A nova geometria da lança e a arquitetura do santuário são originais.


## Legados 0.7 — arte original e adaptações

Calcário, tijolos ancestrais e duas picaretas: imagens originais geradas com a ferramenta integrada image_gen, preservadas em art_sources/ com especificações, hashes e modo no manifesto. Conversão para 32 × 32 com alfa preservado. Modelos de lajes, escadas, pilares, grade e luminária: geometria própria; texturas de madeira, metais e vidro do Minecraft permanecem referenciadas por identificador. Familiares reutilizam os modelos licenciados de crypt_ghoul e walking_sapling, sem alterar sua atribuição. Novas curvas de transição, poses do Guardião e animação do personagem foram implementadas no mod.


## Bosques e Fortalezas 0.8

Três atlas de madeira originais foram gerados com a ferramenta integrada image_gen. Originais, prompts e modo estão em art_sources/woodlands-manifest.json e ARTE-ORIGINAL-0.8.md. Os quadrantes foram recortados e convertidos para 32 × 32, sem repintura. Os formatos de laje, escada, cerca e portão usam as geometrias padrão do Minecraft, referenciadas por identificador, com as novas texturas do mod. As novas copas, transições de apresentação e o desenho do HUD foram programados para esta versão. As licenças dos 33 modelos permanecem preservadas.


## Guardiões dos selos — 10/11/2026

- Os três guardiões dos selos 3–5 são arte original do Aetheria, sem geometria ou textura de terceiros: `tide_warden` (Guardiã das Marés) e `root_herald` (Arauto das Raízes) por `tools/generate_guardian_models.py`, animados por `GuardianAnimations`; `void_echo` (Eco do Vazio) por `tools/generate_void_echo_model.py`, animado por `VoidEchoAnimations`. Geometria, UV, texturas e camadas luminosas são gerados pelos scripts. Mecânicas, sons e música também são do Aetheria.
- Trilha sonora (15 peças) composta e sintetizada por `tools/generate_boss_music.py`, sem samples ou gravações de terceiros.

## Campeões elementais — 26/11/2026

- Os quatro campeões elementais são arte original do Aetheria, sem geometria ou textura de terceiros: `basalt_colossus` (Colosso de Basalto), `living_flame` (Chama Viva), `tide_guardian` (Guardião da Maré) e `gale_lord` (Senhor do Vendaval), com corpo, textura e camada de brilho gerados por `tools/generate_champion_models.py` e animados por `ChampionAnimations`/`ChampionPoses`.
- As vozes deles (48 arquivos) e os 28 efeitos sonoros das classes elementais (84 arquivos) foram sintetizados por `tools/generate_champion_voices.py` e `tools/generate_sfx.py`, sem samples ou gravações de terceiros.
- Texturas dos 13 itens elementais (essências, anéis, máscara e armas) geradas por `tools/generate_elemental_gear_textures.py`; camadas de brilho de 19 criaturas recortadas das próprias texturas por `tools/generate_creature_glow.py`; texturas dos efeitos elementais por `tools/generate_elemental_fx_textures.py`.

## Marchas geradas — 09/12/2026

- 44 rigs licenciados (LGPL-3.0, Ice and Fire e Alex's Mobs) ganharam ciclos de andar escritos por
  `tools/generate_fantasy_gaits.py` a partir dos nomes e posições dos ossos. A geometria e as texturas não mudaram;
  os ciclos de fora ficaram como estavam. Cada ciclo gerado leva `"generated": true`.

## Chefes refeitos — 12/12/2026 (F18)

- A Sentinela do Eclipse e o Arconte das Cinzas usam ainda o esqueleto e as animações Gemini/Magus de cleannrooster (MIT, acima); as caixas e as texturas do corpo agora são originais de Aetheria (`tools/generate_realm_lords.py`).
- O Leviatã Abissal usa ainda o esqueleto e as poses do SeaSerpent de Ice and Fire (LGPL 3.0, acima); as caixas e a textura do corpo agora são originais de Aetheria (`tools/generate_leviathan_model.py`).
- O Guardião da Raiz deixou de usar o troll de Ice and Fire: modelo, textura e esqueleto originais de Aetheria (`tools/generate_root_warden_model.py`).

- Os elites Górgona Lunar, Ciclope Rúnico, Matriarca de Âmbar, Draco de Brasa e Draco Boreal (geometria de Ice and Fire, LGPL 3.0) e Vigia do Vazio, Urso das Profundezas e Moscardo Distorcido (geometria de Alex's Mobs, acima) mantêm a forma, os ossos e as animações de origem; a textura de cada um agora é pintada por Aetheria (`tools/reskin_elites.py`), que só aproveita da original o recorte das faces (asas, presas, cabelo).
