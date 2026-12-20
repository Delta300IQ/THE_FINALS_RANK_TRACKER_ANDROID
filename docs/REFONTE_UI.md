# Refonte UI/UX — suivi

Fichier de reprise : à lire en premier après une interruption.
Branche locale : `refonte-ui` (partie de `v2.0.2`, commit fde83d4 = version 2.1.4). **Aucun push ni release sans l'accord de Victor.**

## Objectif

Une interface plus lisible, plus dense et plus prévisible, sans changer ce que l'app calcule, stocke ou télécharge.

Interdits : toucher aux calculs statistiques, à la prédiction (`Prediction.kt`), aux seuils de rang, au format JSON,
aux clés de préférences, au réseau, aux notifications, à l'`applicationId` publié ; ajouter une dépendance, de la pub ou du suivi.

## Audit de l'existant (2.1.4)

Sources : lecture de tout le code de `app/src/main`, captures sur le Redmi Note 11 Pro, calcul des contrastes (WCAG 2.2).

| # | Gravité | Problème constaté | Preuve |
|---|---|---|---|
| 1 | Critique | Textes posés sur le dégradé bleu-gris illisibles | gris 1,54:1, titre or 1,57:1, rouge (places perdues) 1,73:1 ; minimum 4,5:1 (3:1 en grand) |
| 2 | Critique | Le bouton + flottant masque du contenu | couvre la croix de l'objectif, des RS de l'historique, des valeurs de stats |
| 3 | Critique | Import depuis l'accueil vide : le bouton renvoie vers Historique, où il faut retrouver l'import | `onNavigateToHistory` |
| 4 | Critique | Après plus de 3 500 RS d'écart, l'enregistrement est impossible | message d'erreur sans issue, alors que le cas est réel si on n'a pas noté ses matchs |
| 5 | Majeur | Rouge des pertes sous le seuil | #FF0033 sur carte : 3,30:1 |
| 6 | Majeur | Gain/perte distingués par la seule couleur dans le graphique et la heatmap | en deutéranopie, 1,31:1 de contraste entre vert et rouge |
| 7 | Majeur | En-tête + sélecteur de saison figés : environ 220 dp sur chaque onglet | le titre répète l'onglet actif |
| 8 | Majeur | Statistiques : une carte unique de plusieurs écrans, 7 lignes libellé/valeur identiques | gains et pertes jamais mis face à face |
| 9 | Majeur | Historique : une carte bordée par match, aucun regroupement | 5 matchs visibles, promotion de rang et record invisibles |
| 10 | Majeur | Tags cachés tant qu'aucun chiffre n'est saisi ; pas de retour après enregistrement ; pas d'annulation | `if (inputValue.isNotEmpty())` |
| 11 | Majeur | « Effacer tout l'historique ? » n'efface que la saison affichée | `onSaveSeason(emptyList())` |
| 12 | Majeur | Erreur d'import : « Presse-papiers invalide » alors qu'on ouvre un fichier | texte hérité |
| 13 | Moyen | Cibles tactiles sous 48 dp | tags 40 dp, « + tag » ≈ 32 dp, FR/EN ≈ 37 dp, confirmer l'import ≈ 28 dp |
| 14 | Moyen | Deux polices mélangées (Barlow et police système) sans règle | dialogues, prédiction, axes du graphique |
| 15 | Moyen | Réglages : un autre univers visuel, tout en rouge, « Désactiver l'écran de démarrage » (négatif) | 9 sections pour 12 lignes |
| 16 | Moyen | Détail d'un point sous le graphique : pousse toute la page | décalage de mise en page |
| 17 | Moyen | Suppression d'un tag perso : appui long, sans indice | non découvrable |
| 18 | Moyen | Synchronisation depuis le classement : ni progression ni résultat | échec muet, même lancée à la main |
| 19 | Moyen | Filtre « Ce mois-ci » = 25 jours ; dates personnalisées décalées de 1 à 2 h (UTC) | `-24`, `DateRangePicker` |
| 20 | Mineur | Écran de démarrage : barre de progression de 4 s coupée à 2,2 s, forts rebonds | fausse progression |
| 21 | Mineur | Position de défilement et onglet perdus en changeant d'onglet | `remember` au lieu d'un état conservé |
| 22 | Mineur | Comparaison : violet et indigo trop sombres | 2,42:1 et 2,22:1 |
| 23 | Majeur | Sur petit écran avec grande police, le RS se coupe sur deux lignes | 320 dp, police × 1,3 |

## Références consultées

- WCAG 2.2, pages « Understanding » : contraste minimum, contraste non textuel, usage de la couleur, taille des cibles.
- Android : zones tactiles de 48 dp, mises en page avec barre de navigation, affichage bord à bord.
- Nielsen : 10 heuristiques (visibilité de l'état, contrôle et liberté, prévention des erreurs, reconnaissance).

## Direction artistique

Trois pistes comparées :

| Piste | Pour | Contre |
|---|---|---|
| A. Dégradé actuel corrigé | familier | le contraste dépend de l'endroit de l'écran : impossible à garantir |
| B. Terminal financier | très dense, parfait pour les stats | froid, sans lien avec le jeu |
| **C. Habillage d'antenne** | THE FINALS est un jeu télévisé : score géant, bandeaux, blocs francs | demande de la retenue |

**Choix : C**, avec la densité de B dans Statistiques et Historique.

- Fond uni ardoise nuit : même teinte bleu-gris que l'ancien dégradé, contraste garanti partout.
- Peu de cartes : la hiérarchie vient de la taille, de l'espace et d'un filet, pas d'un contour.
- Trois signatures conservées : Barlow Condensed italique, bloc blanc pour l'état actif, coin coupé jaune pour l'action principale.
- Le rouge du jeu devient un bandeau de tête dans les Réglages ; les lignes passent sur fond neutre.
- L'emblème du rang porte seul l'effet métal ; le RS est blanc, sans dégradé.

## Système de design

Code : `ui/Design.kt` (jetons), `ui/Components.kt` (composants), `ui/Icons.kt` (icônes). Voir `docs/DESIGN_SYSTEM.md`.

## Ce qui a changé, écran par écran

Planches avant / après (données de démonstration) : `docs/refonte/`.

| Écran | Changement | Problèmes réglés |
|---|---|---|
| Structure | barre du bas à 3 onglets + « Match » ; en-tête réduit à la saison et aux jours restants ; sélecteur de saison en menu | 1, 2, 7, 21 |
| Accueil | rang, RS, jauge de la ligue, chiffres clés, 20 derniers matchs, session, objectif, puis actus | 1, 3, 23 |
| Saisie | une feuille : clavier ouvert, écart et rang en direct, tags visibles, « Enregistrer » toujours à l'écran | 4, 10, 13, 17 |
| Graphique | bougies pleines ou creuses, axe calé sur la vue, estimation en pointillés, boutons − et + | 6, 16 |
| Statistiques | sections : bilan (gains face aux pertes), progression, tags, jour et heure, activité, comparaison repliée | 5, 8, 22 |
| Historique | une ligne par match, jours collants avec bilan, promotions, descentes et record signalés, filtres dans une feuille | 9, 19 |
| Paramètres | 5 groupes, formulations positives, aperçu des styles de graphique, données regroupées | 11, 12, 15, 18 |
| Actus | page de lecture, aperçu d'une ligne sur l'accueil | 14 |
| Démarrage | 1,2 s, un appui le passe, plus de fausse barre de progression | 20 |

## Changements de comportement

Indispensables à la refonte ou corrections de défauts. Aucune fonction retirée.

1. Écart de plus de 3 500 RS : un second appui « Enregistrer quand même » remplace le blocage.
2. « Annuler » pendant 6 s après un ajout, une modification, une suppression, un effacement de saison ou un import de fichier.
3. Synchronisation : progression et résultat affichés ; l'échec n'est expliqué que si elle a été demandée à la main.
4. Import sans réponse : le message parle de la connexion, plus d'un pseudo introuvable.
5. Filtre « 30 jours » : 30 jours entiers au lieu de 25 ; dates choisies converties en jours locaux.
6. Tags masqués par défaut : tout réafficher est maintenant retenu.
7. Historique complet sans bouton « tout afficher » ; gestion des données déplacée dans les Paramètres.
8. Le tag posé par l'import n'est plus proposé à la saisie, sauf s'il est déjà sur le match.
9. « Série en cours » devient « Dernière série » pour une saison terminée.

## Inchangé, vérifié par comparaison avec 2.1.4

`Prediction.kt`, `Stats.kt`, `Storage.kt`, `Reminders.kt`, `DavG25Import.kt`, `PatchNotes.kt`, `NewsMedia.kt`, le manifeste et les dépendances : aucune ligne modifiée.
Mêmes données au même instant dans les deux versions : mêmes moyennes par jour et par moment de la journée.

## Tests

20/12/2026, Redmi Note 11 Pro (1080 × 2400), données de démonstration dans l'app `.debug` : l'app installée et ses données n'ont pas été touchées.

- Tests unitaires : 14 réussis sur 14, dont 4 nouveaux sur le tri, les périodes, le record et les dates de l'historique (4 fuseaux horaires).
- `assembleRelease` : réussi, 5,2 Mo, signature habituelle, Android 7.0 minimum, banc d'essai absent.
- Version minifiée parcourue sur le téléphone : démarrage, trois onglets, saisie, paramètres, actus, retour. Aucun plantage.
- Données : 198 matchs, 197 après suppression, 198 après « Annuler », dernier score identique.
- Scénarios regardés : complet, vide, 4 matchs, 1 200 matchs, Ruby, objectif atteint, série de défaites, valeurs extrêmes, saison terminée.
- Écrans simulés : 320 dp avec police × 1,3 ; 700 dp. Langues : français et anglais.
- Erreurs : pseudo introuvable, score inhabituel.

Fluidité avec 1 200 matchs, après un passage de chauffe, sans autre activité :

| Geste | 2.1.4 : images en retard, médiane, 95e centile | Refonte minifiée |
|---|---|---|
| Historique | 0 sur 365, 6 ms, 7 ms | 0 sur 868, 5 ms, 6 ms |
| Graphique, défilement horizontal | 0 sur 376, 5 ms, 6 ms | 2 sur 350, 5 ms, 6 ms |
| Statistiques | 0 sur 329, 6 ms, 7 ms | 0 sur 335, 5 ms, 5 ms |

La 2.1.4 a été mesurée non minifiée : l'écart de 1 ms n'est pas un gain démontré, seulement l'absence de régression visible.

## Audit final contradictoire

Rendu relu comme celui d'un autre. Défauts trouvés à cette étape **et corrigés** :

- historique saccadé : emblèmes de 1 024 px décodés à chaque ligne (57 ms par image en compilation de test) ;
- feuilles pleine hauteur sous la barre d'état ; dialogues collés aux bords à 320 dp ; « Chandeliers » coupé en deux ;
- contenu étiré sur grand écran ; un appui sur l'en-tête d'un écran superposé pouvait atteindre l'écran du dessous ;
- « Hors de portée » affiché à côté de « 36 % de chances » ;
- jours à venir présentés comme « Aucun match » ; axe Y trop large en vue dézoomée.

Notes sur 10, après corrections. 9 = rien à reprendre ; 10 n'est pas attribué sans essai par d'autres joueurs.

| Écran | Esthétique | Lisibilité | Cohérence | Ergonomie | Accessibilité | Densité | Identité | Interaction | Performance |
|---|---|---|---|---|---|---|---|---|---|
| Accueil | 9 | 9 | 9 | 9 | 8 | 8 | 9 | 8 | 9 |
| Saisie | 8 | 9 | 9 | 9 | 8 | 8 | 8 | 9 | 9 |
| Statistiques et graphique | 8 | 8 | 9 | 8 | 8 | 9 | 8 | 8 | 9 |
| Historique | 8 | 9 | 9 | 9 | 8 | 9 | 7 | 9 | 9 |
| Paramètres | 8 | 9 | 9 | 9 | 8 | 8 | 8 | 8 | 9 |
| Actus | 8 | 8 | 9 | 8 | 7 | 8 | 7 | 8 | 8 |

Pourquoi pas plus :

- Accessibilité à 8 : contrastes mesurés et cibles de 48 dp, mais le parcours avec TalkBack n'a pas été fait sur le téléphone.
- Statistiques : « 7 jours » agit sur le graphique seul, les sections dessous restent sur la saison. Le bouton est collé au graphique, mais on peut s'y tromper.
- Historique et Actus, identité à 7 : choix assumé, la lecture passe avant le décor.
- Actus : les textes du jeu n'existent qu'en anglais, et leurs images arrivent sans description : TalkBack les ignore.

## Non vérifié

- TalkBack et navigation à 3 boutons sur le téléphone après la refonte (il faudrait changer ses réglages). Les marges système sont gérées dans le code.
- Mode avion réel ; Android 7 à 12 ; vraie tablette (seulement une largeur simulée de 700 dp).
- Export et import d'un fichier par le sélecteur Android : code relu, parcours non rejoué.
- L'app reste en portrait, comme avant.

## Pistes suivantes

1. Parcours TalkBack complet, puis essai par deux ou trois joueurs.
2. Faire suivre la période choisie par la section « Bilan ».
3. Widget d'accueil « + Match » pour saisir sans ouvrir l'app.
4. Deux colonnes sur tablette si des joueurs l'utilisent ainsi.

## Avancement

- [x] Audit, palette, direction artistique
- [x] Banc d'essai `src/debug/DemoActivity.kt` (app `.debug` séparée, données inventées)
- [x] Jetons et composants
- [x] Structure, navigation, saisie d'un match
- [x] Accueil, graphique, statistiques, historique
- [x] Paramètres, données, actus, démarrage
- [x] Vérification visuelle et audit final
- [ ] Numéro de version, notes de version, captures du README, publication : **attendre l'accord de Victor**
