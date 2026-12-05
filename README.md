# Auction House Economy (Forge 1.20.1)

Mod d'économie pour Forge 1.20.1 (47.2.20), Java 17, modid `auctionhouse`.

## Fonctionnalités
- **/ah** : hôtel des ventes (Parcourir / Vendre / Mes ventes), taxe de mise en vente, durée 48 h, limite de ventes par joueur.
- **/shop** : boutique admin (prix fixes, stock illimité).
- **/trade <joueur>** : échange sécurisé (items + argent, séquestre, anti-duplication, invitation 1 min).
- **/jobs** : métiers configurables avec niveaux et récompenses par palier définies par les admins.
- **/pay**, **/balance**, **/bal** : économie joueur.
- Thème configurable : `config/auctionhouse-theme.toml`.

## Commandes admin (op niveau 2)
- `/ah admin add|remove|limit+|limit-|setlimit|ecoadd|ecoremove|ecoset|ecobalance|setprofession ...`
- `/shop admin add <item> <achat> <vente>` / `remove <item>`
- `/ah admin job ...` : `list`, `create`, `delete`, `rename`, `maxlevel`, `xpformula`, `maxjobs`,
  `source add|remove|list`, `reward add money|item|command`, `reward clear|list`, `player setlevel|addxp|reset`

## Styles d'interface importables
Chaque joueur peut importer son propre style, appliqué à TOUTES les interfaces (/ah, /shop, /trade, /jobs, gestion admin).
Dossier : `config/auctionhouse/themes/` (créé au premier lancement).
- `<nom>/theme.json` : couleurs (`background`, `panel`, `panelLight`, `border`, `itemBorder`, `itemBorderSelected`, `offerBorder`, `offerBorderReady`, `accent`, `accentBright`, `positive`, `text`, `textDim`, `textMuted`), format `#RRGGBB` ou `#AARRGGBB`. Toutes optionnelles.
- `<nom>/background.png` : image de fond des fenêtres (optionnel, max 4096x4096, 4 Mo).
- `<nom>/head.png` : tête par défaut (optionnel).
- Un fichier `<nom>.zip` contenant ces fichiers est extrait automatiquement.

Commandes (côté client) : `/ahtheme list`, `/ahtheme use <nom>`, `/ahtheme reload`, `/ahtheme reset`,
`/ahtheme export <nom>` (crée un modèle à modifier), `/ahtheme folder` (ouvre le dossier).
Priorité : style importé > `config/auctionhouse-theme.toml` > défaut. Rouvrez l'interface après un changement.

## Compiler
Java 17 requis (`org.gradle.java.home` dans votre `gradle.properties` local si besoin).
```
./gradlew build      # jar dans build/libs
./gradlew runClient
```
Le wrapper Gradle (`gradlew`, `gradle/wrapper/`) n'est pas versionné ici : copiez celui de votre projet local, ou lancez `gradle wrapper --gradle-version 8.1.1`.
