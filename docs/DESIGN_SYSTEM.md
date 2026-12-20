# Système de design

Code : `ui/Design.kt` (jetons), `ui/Components.kt` (composants), `ui/Icons.kt` (trois icônes absentes du jeu Material de base).
Règle unique : **un écran n'invente ni couleur, ni taille de texte, ni rayon.** S'il manque quelque chose, on l'ajoute ici.

## Idée directrice

THE FINALS est un jeu télévisé. L'app reprend son habillage d'antenne : un score géant, des bandeaux, des blocs francs, sur un fond uni.
Trois signatures, chacune avec un seul sens :

| Signature | Sens | Où |
|---|---|---|
| Barlow Condensed italique | titre | écrans, sections, rang |
| Bloc blanc, texte sombre | sélectionné ou meilleur | onglet actif, choix, meilleure valeur d'une comparaison |
| Bloc or à coins coupés | action principale | « + Match », « Enregistrer » : une seule par écran |

Le rouge du jeu est réservé au bandeau des Paramètres. Il ne sert jamais à dire « perte ».

## Couleurs

Contraste mesuré (WCAG 2.2) sur `base` / `panel` / `raised`. Minimum : 4,5:1 pour du texte, 3:1 pour un contour utile.

| Jeton | Valeur | Rôle | Contraste |
|---|---|---|---|
| `base` | #161B22 | fond | – |
| `panel` | #1F2630 | groupe, feuille, dialogue | – |
| `raised` | #2B3440 | contrôle posé sur un groupe | – |
| `line` | #3A4655 | filet décoratif | – |
| `control` | #7B8BA0 | contour d'un champ, axe zéro | 5,0 / 4,4 / 3,6 |
| `text` | #F5F7FA | texte principal | 16,1 / 14,2 / 11,7 |
| `soft` | #B3BECC | texte secondaire | 9,2 / 8,1 / 6,7 |
| `ink` | #161B22 | texte sur or ou blanc | 9,96 sur or |
| `gold` | #F7BB2A | action principale, prédiction, filtre actif | 10 / 8,8 / 7,2 |
| `brand` | #D11E3C | bandeau des Paramètres | 5,3 avec du blanc |
| `gain` | #4ADE80 | RS gagné | 9,9 / 8,7 / 7,2 |
| `loss` | #FF6B70 | RS perdu, suppression | 6,3 / 5,5 / 4,6 |
| `warn` | #FF9F43 | alerte, saisie à vérifier | 8,5 / 7,5 / 6,2 |

- `rankTone()` : teinte du métal de chaque ligue, pour le nom du rang et la jauge, **sur `base` ou `panel` seulement** (Ruby tombe à 4,2:1 sur `raised`).
- `series` : jusqu'à six saisons comparées, toujours doublées d'un trait plein, tireté ou pointillé.

**La couleur n'est jamais seule.** Vert et rouge sont presque confondus en deutéranopie (1,31:1 entre eux). Chaque gain ou perte porte donc aussi
un signe et une flèche, une bougie pleine ou creuse, une barre au-dessus ou au-dessous de zéro, ou un tiret dans le calendrier.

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

- Grille de 4 dp : `xs` 4, `sm` 8, `md` 12, `lg` 16, `xl` 24, `section` 32. Marge d'écran : 16.
- Zone tactile : 48 dp au minimum (`touch`), même quand le dessin est plus petit.
- Rayon unique de 4 dp, 12 dp en haut des feuilles, coin coupé de 10 dp pour l'action principale seulement.
- Pas d'ombre : la profondeur vient de `base`, puis `panel`, puis `raised`.
- Pas de carte par défaut. Un filet sépare, un `panel` regroupe ce sur quoi on agit (session, objectif, réglages).
- `readable()` : colonne de 640 dp au plus, centrée, pour les tablettes.

## Composants

| Besoin | Composant |
|---|---|
| Action principale / secondaire / discrète | `PrimaryButton` / `SecondaryButton` / `TextAction` |
| Bouton icône | `IconTile` (description obligatoire) |
| 2 à 4 choix courts / choix nombreux ou multiples | `Segmented` / `Chip` |
| Oui / non | `AppSwitch` |
| Saisie | `AppField` |
| Chiffre clé, variation de RS | `Figure`, `Delta` |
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

- 120 ms pour un changement d'onglet, 220 ms pour un écran ou l'axe du graphique. Aucun rebond.
- Le compteur de RS ne défile qu'après un match ajouté, jamais à l'ouverture.
- Le réglage Android « supprimer les animations » est respecté par Compose.

## Graphiques

- L'axe Y se cale toujours sur les matchs visibles et reste fixe pendant le défilement horizontal.
- Graduations : seuils de rang dès que deux sont visibles, sinon valeurs rondes de RS.
- Historique : trait ou bougie. Prédiction : or, pointillés, zone claire, après une ligne « estimation ». Objectif : ligne blanche tiretée et étiquetée.
- Lire `scroll.value` et les valeurs animées **dans le dessin**, jamais en composition : c'est ce qui garde le défilement fluide.

## Vérifier une modification

```
./gradlew assembleDebug testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -S -n com.example.finalsranktracker.debug/com.example.finalsranktracker.DemoActivity --es scenario full
```

À regarder à chaque fois : `--ei widthDp 320 --ef fontScale 1.3` (petit écran, grande police), `--ez en true`, et les scénarios `empty`, `few`, `huge`, `extreme`.
