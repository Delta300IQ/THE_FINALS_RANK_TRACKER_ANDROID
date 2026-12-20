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
| `glow` → `slate` | #8A9FB5 → #525B6A | fond (`gameBackground()`) ; **jamais de texte fin dessus** | – |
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
- `rankColors()` : reflet métallique de la ligue. `.text` pour le nom du rang et le score, `.bar` pour la jauge. Grands textes seulement (Ruby descend à 3,1:1).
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

## Mouvement

- Les pages glissent côte à côte en 300 ms (`slidePages`) : onglets dans l'ordre de la barre, saisons et articles dans l'ordre du temps.
- Paramètres et Actus arrivent par la droite et repartent par la droite. 220 ms pour l'axe du graphique. Aucun rebond.
- Le compteur de RS ne défile qu'après un match ajouté, jamais à l'ouverture.
- Le réglage Android « supprimer les animations » est respecté par Compose.

## Graphiques

- L'axe Y se cale toujours sur les matchs visibles et reste fixe pendant le défilement horizontal.
- Graduations : seuils de rang dès que deux sont visibles, sinon valeurs rondes de RS.
- Historique : trait ou bougie, toujours pleine. Prédiction : or, pointillés, zone claire, après une ligne « estimation » ; l'axe y compte les matchs restants (+5, +10…). Objectif : ligne blanche tiretée et étiquetée.
- Lire `scroll.value` et les valeurs animées **dans le dessin**, jamais en composition : c'est ce qui garde le défilement fluide.

## Vérifier une modification

```
./gradlew assembleDebug testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -S -n com.example.finalsranktracker.debug/com.example.finalsranktracker.DemoActivity --es scenario full
```

À regarder à chaque fois : `--ei widthDp 320 --ef fontScale 1.3` (petit écran, grande police), `--ez en true`, et les scénarios `empty`, `few`, `huge`, `extreme`.
