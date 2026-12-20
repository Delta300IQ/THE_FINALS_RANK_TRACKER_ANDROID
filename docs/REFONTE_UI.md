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

## Avancement

- [x] Audit, palette, direction artistique
- [x] Banc d'essai `src/debug/DemoActivity.kt` (app `.debug` séparée, données inventées)
- [ ] Jetons et composants
- [ ] Structure, navigation, saisie d'un match
- [ ] Accueil
- [ ] Graphique et Statistiques
- [ ] Historique
- [ ] Réglages, données, Actus, démarrage
- [ ] Vérification visuelle et audit final
