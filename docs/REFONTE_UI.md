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

> **Révisé après les avis de Victor (20/12/2026)** : le fond uni faisait générique. Retour au dégradé et aux cartes sombres du jeu,
> voir « Avis de Victor ». Le contraste est garanti autrement : aucun texte fin n'est posé directement sur le dégradé.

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

## Avis de Victor (20/12/2026)

29 changements jugés : 17 gardés tels quels, 8 à retoucher, 4 refusés. Le tableau ci-dessus décrit la première version ; voici ce qui prime.

| Sujet | Décision appliquée |
|---|---|
| Fond | dégradé ardoise du jeu et cartes sombres, comme en 2.1.4 |
| 20 derniers matchs | carte retirée de l'accueil |
| Progression | ancienne liste dans un cadre sombre : jour, semaine, mois, saison |
| Calendrier d'activité | ancienne présentation : mois encadrés, jours vides gris, vert ou rouge selon le RS, détail dessous |
| Graphique | bougies toujours pleines |
| Rang | nom, score et jauge à la couleur du rang ; jauge en 4 parts conservée |
| Paramètres | rouge du jeu, avec la nouvelle disposition et les icônes |
| Bilan | barre rouge pleine ; gains et pertes au lieu de victoires et défaites, dans toute l'app |
| Heures | 24 h en français et en anglais |
| Jour et heure | barres arrondies |
| Estimation | « Dans environ N matchs » au lieu du numéro du match |
| Objectif Ruby | RS du 500e joueur lu dans le classement, au lieu de 55 000 fixe |
| Transitions | glissement entre les onglets, les saisons, les pages et les articles |
| Nouvelle saison | plus d'avertissement « saison terminée » quand on ajoute un match à une saison à venir |

### Seuil Ruby

- Source : `GET …/api/vaiiya/leaderboard/` sur davg25.com, le site déjà utilisé par l'import. Trié par place, saison dans l'en-tête `X-SeasonId`.
- Le 20/12/2026 : 500e joueur à 53 709 RS, 501e à 53 688 RS (Diamant I). L'ancienne valeur fixe surestimait l'objectif de 1 291 RS.
- Lecture arrêtée au 500e, au plus une fois par heure, et seulement si elle sert : choix d'un objectif, objectif Ruby, ou joueur à 45 000 RS et plus.
- Hors ligne ou si le format change : dernier seuil connu, sinon « environ 55 000 RS ».
- Un objectif Ruby reste enregistré avec 55 000 : les sauvegardes restent lisibles par les anciennes versions, et inversement.
- ~~Être Ruby demande toujours une place dans les 500 premiers~~ : remplacé le 21/12/2026, voir « Seconds avis ».

## Seconds avis de Victor (21/12/2026)

| Demande | Appliqué |
|---|---|
| Retirer l'objectif du graphique des statistiques | ligne et étiquette retirées ; l'objectif reste sur l'accueil |
| Progression juste avant Bilan | ordre : graphique, Progression, Bilan, tags, moments, activité, comparaison |
| Un score de Ruby au-dessus du top 500 restait Diamant I | un score au moins égal à celui du 500e donne Ruby (la place n'est plus exigée) ; Diamant I montre ce qui manque avant Ruby |
| Petite fumée blanche dans le fond gris | deux nappes très légères qui dérivent lentement |
| Nom du rang, score et jauge « en vraie matière » | métal brossé (Bronze, Argent, Or), chrome (Platine), cristal à facettes (Diamant), rubis taillé ; reflet qui passe toutes les 8 s ; jauge creusée dans la carte |
| Le carré blanc glisse entre Accueil, Statistiques et Historique | il suit la page en 300 ms, icône et libellé foncent quand il passe dessous |

Règle de rang modifiée à la demande de Victor : `rankNameFor` ne regarde plus que le RS, comparé au score du 500e lu sur le classement
(53 846 RS le 21/12/2026), ou 55 000 tant que le classement n'a jamais été lu. Le grand chiffre d'un joueur Ruby reste sa place mondiale
si le profil importé la donne dans les 500, sinon son RS. Pour une saison passée, c'est le seuil du moment qui sert, faute de mieux.

## Troisièmes avis de Victor (21/12/2026)

« Pas assez réaliste, surtout pour le ruby et le diamant. » Le dégradé posé sur un texte plat ne pouvait pas faire mieux : les lettres sont
maintenant **taillées** (`ui/Carve.kt`). Biseau calculé à partir de la distance au bord de chaque lettre, éclairage, et pour les pierres une face
prise dans le logo du jeu. Même traitement pour les métaux et pour la jauge. Quatre pistes ont été comparées sur PC avant le portage (rayures, facettes
procédurales, texture du logo, taille éclairée) ; la taille avec la face du logo a été retenue.

- Vérifié sur le téléphone : les six ligues, le reflet qui passe toujours, l'ajout d'un match (texte simple pendant le défilement, taille 0,1 s après),
  l'image relue du cache identique au calcul (écart 0 sur le rubis, 3 niveaux sur 255 sur l'or).
- Fluidité des glissements d'onglet, version minifiée : médiane 14,5 et 14,6 ms contre 14,1 ms juste avant (même séance).

## Jauge Ruby (21/12/2026)

Demande : « une grande barre de progression au lieu de 4 pour le rang Ruby, qui montre où tu en es dans le top 500 par rapport au top 1 ».

- Une seule jauge, du 500e à gauche au n°1 à droite ; dessous, « X RS avant le n°1 » (« Tu es n°1 » en tête) et « #place sur 500 ».
- La place est celle du profil importé si elle est dans les 500 (le grand chiffre de l'accueil), sinon celle que donne le score parmi les
  500 premiers. Ces 500 scores viennent de la même lecture que le seuil Ruby (aucune requête en plus) et sont gardés avec lui (`ruby_board`).
  Une app qui vient d'une version sans eux relit le classement à la première occasion.
- Saison en cours seulement : pour une saison passée, le classement lu ne correspond plus.
- Vérifié sur le téléphone : place estimée (54 500 RS → #455, 16 075 RS avant le n°1 ce jour-là), place du profil (#240), n°1, anglais.
  Tests : 21 sur 21, dont 2 pour la jauge.

## Objectifs de place (21/12/2026)

Demande : « un objectif de rang pour les joueurs Ruby, en mode position dans le classement (top 100, 50, 1),
avec une estimation qui tient compte de la progression des autres joueurs ».

- Un joueur Ruby choisit Top 250, 100, 50, 10 ou N°1 (seulement les places encore devant lui). Chaque choix montre
  le score actuel de la place et sa montée par jour.
- La carte Objectif donne les RS qui manquent aujourd'hui, l'estimation (matchs, chances avant la fin de saison)
  et la montée de la place, comptée dans l'estimation (docs/PREDICTION.md, § 7). Notification de fin de saison :
  « Encore X RS avant Top 100 ».
- Vérifié sur le téléphone (démo 58 000 RS) : liste des 5 places, objectif Top 100 (26 % de chances), N°1 en anglais
  (hors de portée). Tests : 25 sur 25, dont 4 pour les objectifs de place.

## Retouches accueil, objectif et graphique (21/12/2026)

- Accueil : plus de libellé « Rang actuel » / « Rang final » ; nom du rang plus grand (36 sp, réduit s'il ne tient pas
  à côté du logo) ; « RS » taillé dans la matière du rang comme le score.
- Carte Objectif : une seule estimation, en jaune, « ~N matchs, soit ~X jours » (jours au rythme de jeu de la saison) ;
  plus de fourchette ni de « peut-être bien plus » ; pourcentage de chances en blanc.
- Graphique (Statistiques, saison en cours) : Top 250, 100, 50, 10 et N°1 sur l'axe vertical, au score actuel de ces
  places, avec les rangs. Deux graduations trop proches gardent leur ligne mais une seule étiquette.
- Vérifié sur le téléphone : démo Ruby 63 000 RS (accueil, objectif Top 50, graphique), Platinum I en anglais. Tests 25/25.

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

`Prediction.kt`, `Stats.kt`, `PatchNotes.kt`, `NewsMedia.kt`, le manifeste et les dépendances : aucune ligne modifiée.
Le seuil Ruby a demandé un ajout dans `DavG25Import.kt` (lecture du classement), `Storage.kt` (une clé de préférence) et `Reminders.kt` (objectif et vocabulaire des notifications) ; l'import, les sauvegardes et les horaires des rappels n'ont pas bougé.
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

### Après les avis de Victor (20/12/2026)

- Tests unitaires : 18 réussis sur 18, dont 4 nouveaux sur le seuil Ruby. `assembleRelease` réussi, signature et identifiant inchangés, banc d'essai absent.
- Regardé sur le téléphone : accueil, statistiques, estimation, historique, paramètres, actus, objectif Ruby (53 709 RS lus en direct), saison 13 sans avertissement, saisie, démarrage.
- Anglais, et 320 dp avec police × 1,3 : quatre débordements trouvés et corrigés (choix de période, en-têtes des tags, valeurs des barres, phrase du bilan).
- Données importées dans l'app de test : sauvegardées avant les essais, remises après, fichier identique (93 + 40 matchs).

Fluidité, version minifiée :

| Geste | Images en retard | Médiane | 95e centile |
|---|---|---|---|
| Historique, 1 200 matchs | 0 sur 937 | 5 ms | 7 ms |
| Statistiques, 1 200 matchs | 0 sur 271 | 6 ms | 7 ms |
| Glissement d'onglet, 64 matchs | 33 sur 443 | 13 ms | 24 ms |
| Glissement des Paramètres | 18 sur 223 | 14 ms | 19 ms |

Le retard des glissements se concentre sur la première image, quand l'écran suivant se construit : 60 à 150 ms juste après l'installation,
40 à 110 ms une fois l'app optimisée par Android. Le glissement lui-même reste à 60 images par seconde.

## Audit final contradictoire

Rendu relu comme celui d'un autre. Défauts trouvés à cette étape **et corrigés** :

- historique saccadé : emblèmes de 1 024 px décodés à chaque ligne (57 ms par image en compilation de test) ;
- feuilles pleine hauteur sous la barre d'état ; dialogues collés aux bords à 320 dp ; « Chandeliers » coupé en deux ;
- contenu étiré sur grand écran ; un appui sur l'en-tête d'un écran superposé pouvait atteindre l'écran du dessous ;
- « Hors de portée » affiché à côté de « 36 % de chances » ;
- jours à venir présentés comme « Aucun match » ; axe Y trop large en vue dézoomée.

Notes sur 10 de la première version, avant les avis de Victor (non refaites depuis). 9 = rien à reprendre ; 10 n'est pas attribué sans essai par d'autres joueurs.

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

### Après les seconds avis (21/12/2026)

- Tests unitaires : 19 réussis sur 19, dont 2 nouveaux sur Ruby (score au seuil, progression de Diamant I). `assembleRelease` réussi, signature, identifiant et version inchangés, banc d'essai absent.
- Regardé sur le téléphone : les six ligues (`--es scenario rs:<score>`, nouveau dans le banc d'essai), Ruby par le score et par la place, reflet sur l'or et le platine, carré blanc en plein glissement, statistiques sans objectif, fumée et sa dérive, 320 dp avec police × 1,3, anglais.
- Données importées dans l'app de test : sauvegardées avant les essais, remises après, fichier identique (93 + 40 matchs).

Fluidité, version minifiée, même séance, avec et sans fumée en alternance (images des glissements seules) :

| Geste | Avec fumée | Sans fumée |
|---|---|---|
| Glissement d'onglet, médiane | 13,9 et 14,3 ms | 14,4 et 14,6 ms |
| Images au-delà de 16,7 ms | 6 et 18 sur environ 180 | 23 et 31 sur environ 230 |
| Aller-retour Paramètres, médiane / 95e centile | 15 / 24 à 25 ms | 15 / 21 à 22 ms |

Historique (1 200 matchs) : 0 image en retard sur 925, médiane 5 ms. Statistiques : 3 sur 366, médiane 6 ms.
Au repos sur l'accueil, la fumée et le reflet font environ 19 images par seconde (contre 0 avant) : c'est le prix de l'animation.
Premières versions écartées après mesure : fumée en pleine résolution, 16 à 21 ms par image de glissement.

Non regardé après la dernière retouche (téléphone verrouillé) : Paramètres et Actus avec le fond `screen()` simplifié. Les planches de `docs/refonte/` datent d'avant ces changements.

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
- [x] Avis de Victor appliqués
- [x] Seconds avis de Victor appliqués (21/12/2026)
- [x] Taille des rangs (troisièmes avis, 21/12/2026)
- [ ] Numéro de version, notes de version, captures du README, publication : **attendre l'accord de Victor**
