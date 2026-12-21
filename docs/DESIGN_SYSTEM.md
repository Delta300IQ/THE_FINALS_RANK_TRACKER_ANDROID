# Système de design

Code : `ui/Design.kt` (jetons), `ui/Components.kt` (composants), `ui/Icons.kt` (trois icônes absentes du jeu Material de base).
Règle unique : **un écran n'invente ni couleur, ni taille de texte, ni rayon.** S'il manque quelque chose, on l'ajoute ici.

## Idée directrice

L'app doit ressembler aux menus de THE FINALS : dégradé ardoise, cartes sombres, or, et rouge pour les Paramètres.
Trois signatures, chacune avec un seul sens :

| Signature | Sens | Où |
|---|---|---|
| Barlow Condensed italique, or | titre de section | cartes |
| Bloc blanc, texte sombre | sélectionné ou meilleur | onglet actif, choix, meilleure valeur d'une comparaison |
| Bloc or à coins coupés | action principale | « + Match », « Enregistrer » : une seule par écran |

## Couleurs

Contraste mesuré (WCAG 2.2) sur `bar` / `panel` / `raised`. Minimum : 4,5:1 pour du texte, 3:1 pour un texte en grand ou un contour utile.

| Jeton | Valeur | Rôle | Contraste |
|---|---|---|---|
| `glow` → `slate` | #8A9FB5 → #525B6A | fond (`GameBackdrop()`, avec la fumée) ; **jamais de texte fin dessus** | – |
| `bar` | #14181E | barre du bas, saison, cadre intérieur | – |
| `panel` | #303039 | carte, feuille, dialogue | – |
| `raised` | #484D58 | contrôle posé sur une carte | – |
| `line` / `edge` | #4C505B / #6B7684 | filet / contour de carte, décoratifs | – |
| `control` | #8F9BAB | contour d'un champ, axe zéro | 6,3 / 4,6 / 3,0 |
| `text` | #FFFFFF | texte principal | 17,8 / 13,1 / 8,5 |
| `soft` | #BFC3CB | texte secondaire | 10,1 / 7,4 / 4,8 |
| `ink` | #14181E | texte sur or ou blanc | 10,3 sur or |
| `gold` | #F7BB2A | action principale, titres, prédiction | 10,3 / 7,5 / 4,9 |
| `gain` | #4ADE80 | RS gagné | 10,2 / 7,5 / 4,9 |
| `loss` | #FF6478 | RS perdu, en texte | 6,2 / 4,6 / 3,0 |
| `lossFill` | #FF0033 | RS perdu, en aplat (bougie, barre, case) | 4,5 / 3,3 / 2,1 |
| `warn` | #FF9F43 | alerte, saisie à vérifier | 8,7 / 6,4 / 4,2 |

- `loss` et `lossFill` ne se posent pas sur `raised`.
- Paramètres : `red` → `redEnd` en fond, `redPanel` pour les groupes, `redDeep` pour les contrôles et les filets, `redSoft` pour le texte secondaire (7,3:1 sur `redPanel`).
- `rankMaterial()` : matière de la ligue, voir « Matière ». Grands textes seulement.
- `series` : jusqu'à six saisons comparées, toujours doublées d'un trait plein, tireté ou pointillé.

**La couleur n'est jamais la seule information.** Vert et rouge sont presque confondus en deutéranopie. Un chiffre de gain ou de perte porte un signe
et une flèche, une barre est au-dessus ou au-dessous de zéro. Les bougies et les cases du calendrier, pleines dans les deux sens, donnent leur valeur signée au toucher.

## Vocabulaire

- On parle de **gains** et de **pertes**, jamais de victoires ni de défaites : un match est un tournoi, une 4e place peut rapporter des RS selon le seed.
- « Taux de gain » = part des matchs qui ont rapporté des RS, matchs nuls exclus.
- Heure toujours sur 24 h, en français comme en anglais.

## Texte

| Jeton | Taille / ligne | Usage |
|---|---|---|
| `hero` | 68 / 68 | le RS de l'accueil, une seule fois dans l'app |
| `title` | 28 / 32 italique | rang, titre d'écran |
| `figure` | 28 / 32 | chiffre clé |
| `heading` | 20 / 24 | titre de groupe, jour de l'historique |
| `sectionTitle` | 18 / 24 italique | section |
| `number` | 18 / 24 | valeur dans une ligne |
| `body` | 17 / 22 | libellé, bouton |
| `label` | 15 / 20 | précision |
| `caption` | 14 / 18 | le plus petit texte autorisé (axes du graphique : 13) |
| `read` | 15 / 22, police du système | phrases : explications, articles |

- Chiffres à chasse fixe (`tnum`) : un score ne bouge pas quand il change.
- Barlow pour ce qui se lit d'un coup d'œil, police du système pour ce qui se lit en phrases.
- `FitText` réduit un texte d'une ligne au lieu de le couper. À réserver aux libellés courts dans une largeur imposée.

## Espace et forme

- Grille de 4 dp : `xs` 4, `sm` 8, `md` 12, `lg` 16, `xl` 24, `gap` 12 entre deux cartes. Marge d'écran : 16.
- Zone tactile : 48 dp au minimum (`touch`), même quand le dessin est plus petit.
- Rayon unique de 4 dp, 12 dp en haut des feuilles, coin coupé de 10 dp pour l'action principale seulement.
- Pas d'ombre : la profondeur vient du fond, puis `panel`, puis `raised` ; `bar` creuse un cadre dans une carte.
- Une section = une carte (`Panel`), titre compris. Une seule exception : l'historique, où une carte = un jour.
- `readable()` : colonne de 640 dp au plus, centrée, pour les tablettes.

## Composants

| Besoin | Composant |
|---|---|
| Carte | `Panel`, ou `Modifier.panel()` pour une ligne cliquable |
| Action principale / secondaire / discrète | `PrimaryButton` / `SecondaryButton` / `TextAction` |
| Bouton icône | `IconTile` (description obligatoire) |
| 2 à 4 choix courts / choix nombreux ou multiples | `Segmented` / `Chip` |
| Oui / non | `AppSwitch` |
| Saisie | `AppField` |
| Chiffre clé, variation de RS, bilan d'un jour | `Figure`, `Delta`, `GainLoss` |
| Emblème de rang | `Emblem` (jamais `painterResource` : l'image fait 1 024 px) |
| Tâche courte sans quitter l'écran | `AppSheet` |
| Confirmation, petite saisie | `AppDialog` |
| Résultat d'une action | `Notice`, avec « Annuler » si l'action modifie des données |
| Écran par-dessus un autre | `Modifier.screen()` (opaque, bloque les appuis vers le dessous) |

## États

| État | Rendu |
|---|---|
| Sélectionné | bloc blanc, texte sombre |
| Désactivé | fond `raised` ou texte atténué, jamais masqué |
| À vérifier | contour `warn` et phrase qui dit quoi faire |
| Destructeur | texte `loss`, confirmation, puis « Annuler » pendant 6 s |
| Chargement | `CircularProgressIndicator` or, avec une phrase |
| Vide | mascotte, ce qui manque, l'action pour y remédier |

## Matière

Le nom du rang, le score et la jauge sont taillés dans la matière du logo de la ligue (`ui/Material.kt` pour les couleurs, `ui/Carve.kt` pour la taille).

- Taille : chaque lettre a un biseau plat jusqu'à une fraction de l'épaisseur de ses traits (42 % pour le métal, 60 % pour la pierre), éclairé d'en haut à gauche, et une ombre de 1 dp dessous.
- Métal (Bronze, Argent, Or, Platine) : face éclairée en haut, ligne d'horizon sombre au milieu de la lettre, reflet du sol en bas, brossage horizontal ; biseaux clairs en haut et à gauche, sombres en bas et à droite. Le Platine est un chrome poli, à l'horizon plus franc.
- Pierre (Diamant, Ruby) : la face est un morceau du logo de la ligue (là où il ne montre que la pierre), avivé ; facettes du plus sombre au plus clair selon la lumière, lueur colorée là où la lumière ressort (en bas à droite), éclat blanc sur les arêtes.
- La texture d'une pierre couvre toute la largeur sans se répéter : une longue jauge en montre une bande agrandie.
- La taille est calculée une fois hors du fil principal (30 à 50 ms, jusqu'à 250 ms sans profil de compilation), gardée en mémoire et dans le cache de l'app (24 images au plus) : à l'ouverture, elle est là dès la première image. Changer `CARVE_VERSION` quand son aspect change.
- Pendant qu'un score défile, le texte reste peint d'un simple dégradé ; la taille revient en fondu une fois le chiffre arrêté.
- La teinte la plus sombre garde 2,5:1 au moins sur `panel` ; ces textes font 28 sp et plus.
- Un reflet traverse le nom, le score puis la jauge 0,6 s après l'ouverture ou un changement de rang, puis toutes les 8 s.
- Jauge : rainure `bar` creusée dans la carte, paliers passés à 60 % d'opacité. En Ruby, une seule jauge va du 500e (à gauche) au n°1 (à droite) : place du profil importé si elle est dans les 500, sinon place que donne le score parmi les 500 scores lus avec le seuil ; un éclat reste visible au 500e.
- Fond : halo ardoise et deux nappes de fumée blanche (11 % et 7 % au plus) qui dérivent à 3 et 5 dp par seconde, en sens inverse. Le tout est peint au quart de la résolution dans un calque gardé en mémoire puis agrandi, un pas toutes les 100 ms ; la dérive s'arrête quand l'app n'est plus à l'écran. **Ne pas peindre la fumée en pleine résolution par-dessus le halo** : mesuré, les glissements passaient de 14 à 18 ms par image.
- Un écran posé par-dessus (`screen()`) peint son propre fond : `GameBackdrop()` pour les Actus, le rouge pour les Paramètres, sans halo caché dessous.

## Mouvement

- Les pages glissent côte à côte en 300 ms (`slidePages`) : onglets dans l'ordre de la barre, saisons et articles dans l'ordre du temps.
- Le carré blanc de la barre du bas glisse vers l'onglet choisi au même rythme ; icône et libellé foncent à mesure qu'il passe dessous.
- Paramètres et Actus arrivent par la droite et repartent par la droite. 220 ms pour l'axe du graphique. Aucun rebond.
- Le compteur de RS ne défile qu'après un match ajouté, jamais à l'ouverture.
- Le réglage Android « supprimer les animations » est respecté par Compose ; le reflet et la fumée restent alors immobiles (`animationsOff`).

## Graphiques

- L'axe Y se cale toujours sur les matchs visibles et reste fixe pendant le défilement horizontal.
- Graduations : seuils de rang dès que deux sont visibles, sinon valeurs rondes de RS.
- Historique : trait ou bougie, toujours pleine. Prédiction : or, pointillés, zone claire, après une ligne « estimation » ; l'axe x compte les matchs restants (+5, +10…). Pas de ligne d'objectif : l'objectif se lit sur l'accueil.
- Axe vertical : noms des rangs, et pour la saison en cours les places Top 250, 100, 50, 10, N°1 au score actuel de ces places.
- Objectif d'un joueur Ruby : des places (Top 250, 100, 50, 10, N°1) avec le score de la place et sa montée par jour ; la carte Objectif ajoute « Le #100 prend ~76 RS par jour (compté) ».
- Lire `scroll.value` et les valeurs animées **dans le dessin**, jamais en composition : c'est ce qui garde le défilement fluide.

## Vérifier une modification

```
./gradlew assembleDebug testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -S -n com.example.finalsranktracker.debug/com.example.finalsranktracker.DemoActivity --es scenario full
```

À regarder à chaque fois : `--ei widthDp 320 --ef fontScale 1.3` (petit écran, grande police), `--ez en true`, et les scénarios `empty`, `few`, `huge`, `extreme`.
