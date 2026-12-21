# Prédiction du RS : étude et conception

Mis à jour le 20/12/2026. Statut : codé (`Prediction.kt`, tests `PredictionTest.kt`), courbe mesurée sur 56 340 matchs, testé sur téléphone et jusqu'à 100 matchs, publié dans la version 2.1.4.
Scripts d'analyse : `docs/prediction-research/` (les données des joueurs ne sont pas versionnées).

## 1. Ce que l'on sait du système de RS

- Embark ne publie pas de formule : le gain ou la perte dépend du classement final, du rang des
  coéquipiers et des adversaires, et du résultat
  ([Embark – Rank Score](https://id.embark.games/the-finals/support/faq/117-ranked-cashout-rank-score-rs)).
- Les guides de joueurs décrivent un système à « seed » : plus le RS est haut, plus on est la meilleure
  tête de série du lobby, donc moins de gains
  ([thefinalsloadout](https://thefinalsloadout.com/ranked), [thefinalsboosting](https://www.thefinalsboosting.com/the-finals-ranking-system-explained)).
  Non confirmé par Embark, d'où les mesures ci-dessous.

## 2. Première mesure : 80 joueurs du Top 10 000 (saison 12)

Remplacée par la mesure élargie (§ 3 bis), gardée pour l'historique.

Source : classement officiel (api.the-finals-leaderboard.com) pour choisir 80 joueurs répartis sur tout le
Top 10 000, puis leur historique public sur davg25 (un relevé du score toutes les ~30 min sur 6 mois).
Une variation entre deux relevés ≈ un match. 5 744 variations retenues (≤ 35 min, ≤ 1 600 RS).

| RS | Variations | Gain moyen | Perte moyenne |
|---|---|---|---|
| 30 – 35k (Platine) | 343 | +669 | −493 |
| 35 – 40k | 2 217 | +574 | −513 |
| 40 – 45k (Diamant) | 1 496 | +461 | −515 |
| 45 – 50k | 640 | +313 | −339 |
| 50 – 55k (Ruby) | 402 | +206 | −228 |
| 55 – 60k | 231 | +120 | −145 |
| 60 – 65k | 93 | +64 | −70 |
| 65 – 70k | 299 | +20 | −20 |

- **Gains : −8,7 % par +1 000 RS** (± 0,3 %), en moyenne sur toute la plage. **Pertes : −7,4 %** (± 0,7 %).
- L'effet n'est pas régulier : faible en Or/Platine (gains −30 % de 30k à 45k, pertes stables),
  très fort au-dessus de 45k (tout se resserre ; au sommet de Ruby, ±20 RS par match).
- Tes données saison 11 (22 – 36k : gains ~+700, pertes ~−480) collent à la population sur la même plage.
- Biais connus : joueurs du Top 10 000 seulement (meilleurs que la moyenne : ~60 % de variations positives) ;
  quelques relevés contiennent 2 matchs. On n'utilise donc **que la taille** des gains/pertes selon le RS,
  pas leur taux de victoire.

## 3. Tests des modèles (backtests)

On prédit 10 ou 20 matchs à partir des seuls matchs passés et on compare au vrai RS.
Une zone « 80 % » bien réglée contient le vrai RS environ 80 % du temps.

| Données | Modèle | H = 20 : dans la zone | H = 20 : erreur médiane |
|---|---|---|---|
| 41 joueurs < 45k (643 tests) | sans effet du rang | 80 % | 1 912 RS |
| | effet −3 %/1 000 RS | 79 % | **1 734 RS** |
| | courbe mesurée | 77 % | 1 772 RS |
| Toi, saison 11 (première étude, 51 tests) | sans effet du rang | 92 % | 1 757 RS |
| | effet −3 %/1 000 RS | 82 % | 1 892 RS |
| | ligne de tendance | – | 2 041 RS |

- La simulation est bien réglée (≈ 80 %) et bat la ligne de tendance.
- Sur 20 matchs, l'effet du rang améliore un peu la précision (−9 % d'erreur), sans plus : tes résultats
  récents reflètent déjà ton niveau actuel.
- L'effet du rang devient **essentiel sur les longues durées** (objectif à 100+ matchs) et quand on
  monte dans une zone jamais atteinte (ex. Platine → Diamant), où les gains se réduisent nettement.
- Au-dessus de 45k, une seule trajectoire complète dans l'échantillon : à confirmer avec plus de joueurs.

### Test sur longue durée (17/12/2026, `backtest_long.js`, 42 trajectoires de joueurs)

Zone 10–90 % : part des tests où le vrai RS tombe dedans.

| Horizon | Niveau fixe (1re version) | Niveau ± son incertitude (retenu) |
|---|---|---|
| 20 matchs | 75 % | **84 %** |
| 50 matchs | 66 % | **83 %** |
| 100 matchs | 47 % | **80 %** |

Avec un niveau fixe, la zone devient beaucoup trop étroite sur la durée : il faut tirer, pour chaque suite
simulée, un taux de victoire autour du taux récent (écart-type √(p(1−p)/n), n = matchs pondérés + 10).
Multiplier cet écart par 1,5 ou 2 donne une zone trop large (90–97 %).

Probabilité d'atteindre un objectif (+2 500, +5 000 ou +10 000 RS en 20, 50 ou 100 matchs) : 2 526 cas.

| Probabilité annoncée | Cas | Annoncée en moyenne | Réalité |
|---|---|---|---|
| 0 – 20 % | 1 517 | 3 % | 3 % |
| 20 – 40 % | 357 | 31 % | 34 % |
| 40 – 60 % | 343 | 49 % | 56 % |
| 60 – 80 % | 225 | 69 % | 66 % |
| 80 – 100 % | 84 | 89 % | 74 % |

- Score de Brier 0,109 contre 0,175 sans modèle : prévisions 38 % meilleures que « toujours le taux moyen ».
- Fiable jusqu'à ~80 % ; au-dessus, trop confiant (annonce 89 %, réalité 74 %, sur 84 cas seulement).

## 3 bis. Mesure élargie : 518 joueurs, 56 340 matchs (17/12/2026)

440 joueurs de plus (170 au-dessus de 45k, 170 en dessous, répartis sur le classement), mêmes règles :
variation ≤ 35 min et ≤ 1 600 RS. Script : `an3.js` (courbe), `backtest_long.js` (tests).

Deux façons de mesurer par tranche de 2 500 RS :
- **brute** : moyenne de tous les matchs de la tranche ;
- **intra-joueur** (retenue) : chaque joueur est comparé à lui-même d'une tranche à l'autre (effets fixes
  joueur + tranche). On mesure ainsi l'effet du rang seul, sans le mélanger avec le niveau des joueurs
  présents dans chaque tranche. C'est exactement ce dont la simulation a besoin (rapport G(RS)/G(RS d'origine)).

| Tranche | Matchs | Gain brut | Gain intra-joueur | Perte brute | Perte intra-joueur |
|---|---|---|---|---|---|
| 32,5 – 35k | 1 384 | 623 | 658 | 506 | 529 |
| 35 – 37,5k | 4 335 | 605 | 629 | 527 | 523 |
| 37,5 – 40k | 7 766 | 578 | 576 | 518 | 524 |
| 40 – 42,5k | 7 485 | 513 | 495 | 516 | 514 |
| 42,5 – 45k | 6 808 | 426 | 400 | 459 | 451 |
| 45 – 47,5k | 7 246 | 348 | 332 | 400 | 383 |
| 47,5 – 50k | 6 169 | 278 | 275 | 343 | 324 |
| 50 – 52,5k | 4 754 | 221 | 229 | 270 | 272 |
| 52,5 – 55k | 3 444 | 175 | 184 | 216 | 233 |
| 55 – 57,5k | 2 246 | 137 | 146 | 166 | 184 |
| 57,5 – 60k | 1 674 | 102 | 108 | 119 | 140 |
| 60 – 62,5k | 1 301 | 75 | 79 | 95 | 111 |
| 62,5 – 65k | 575 | 52 | 55 | 50 | 66 |
| 65 – 67,5k | 427 | 31 | 33 | 36 | 49 |
| 67,5 – 70k | 368 | 18 | 18 | 18 | 27 |

- Gains quasi stables jusqu'à ~37k, puis baisse continue ; pertes stables (~520) jusqu'à 42,5k, puis baisse.
- Les deux dernières tranches reposent sur 3 à 5 joueurs seulement.
- Sous 33 750 RS : courbe plate (pas assez de données du Top 10 000 si bas).

### Test final (371 trajectoires, 4 292 tests de zone, 28 704 tests d'objectif)

| | Sans effet du rang | Ancienne courbe (80 joueurs) | Nouvelle courbe (retenue) |
|---|---|---|---|
| Zone, 20 matchs | 87 % | 81 % | 81 % |
| Zone, 50 matchs | 87 % | 80 % | 80 % |
| Zone, 100 matchs | 86 % | 80 % | 79 % |
| Erreur moyenne, 100 matchs | 5 510 RS | 3 741 RS | **3 726 RS** |
| Score de Brier (objectif) | 0,137 | 0,113 | **0,113** (0,196 sans modèle) |

Probabilité d'atteindre l'objectif, nouvelle courbe :

| Annoncée | Cas | Annoncée en moyenne | Réalité |
|---|---|---|---|
| 0 – 20 % | 16 960 | 3 % | 5 % |
| 20 – 40 % | 3 979 | 30 % | 39 % |
| 40 – 60 % | 3 625 | 50 % | 59 % |
| 60 – 80 % | 2 684 | 69 % | 73 % |
| 80 – 100 % | 1 456 | 89 % | 85 % |

- L'effet du rang réduit l'erreur à 100 matchs d'un tiers ; sans lui, le modèle est trop optimiste en haut de classement.
- Zone bien réglée (79 – 81 %) ; le « trop confiant au-dessus de 80 % » de la petite étude disparaît (89 → 85 %).
- Reste un léger biais prudent : les vrais RS finissent plus souvent au-dessus de la zone (12 – 16 %) qu'en dessous
  (5 – 7 %), et les chances moyennes sont sous-estimées de ~8 points. Cause probable : les joueurs ont été choisis
  parce qu'ils sont dans le Top 10 000 aujourd'hui, donc ils ont forcément progressé. Le biais persiste en partant
  de 45k+ (où la sélection pèse moins), donc il est peut-être en partie réel ; non corrigé faute de pouvoir
  le séparer de la sélection (presque pas de trajectoires de saisons passées chez davg25).

## 3 ter. Poids des matchs récents dans le taux de victoire (20/12/2026)

Problème constaté : avec une demi-vie de 20 matchs, 8 victoires sur les 10 derniers matchs après un mauvais
début de saison donnaient une prédiction presque plate. Parts testées : 45 % pour les 5 derniers matchs, 35 % pour
les 5 d'avant, 20 % pour tous les plus anciens, avec ou sans estompage (la forme du moment revient vers le niveau
global au fil des matchs simulés). Scripts : `winrate_weights.js`, `backtest_weights.js` (variables `PARTS`, `FADE`).

| | Ancien (demi-vie 20) | 45/35/20 sans estompage | 45/35/20, estompage 10 | **45/35/20, estompage 20 (retenu)** | 45/35/20, estompage 40 |
|---|---|---|---|---|---|
| Zone, 20 / 50 / 100 matchs | 81 / 80 / 79 % | 79 / 78 / 76 % | 82 / 84 / 85 % | 81 / 84 / 85 % | 80 / 82 / 83 % |
| Erreur moyenne, 20 matchs | 1 524 | 1 660 | 1 549 | 1 584 | 1 615 |
| Erreur moyenne, 100 matchs | 3 726 | 4 538 | 3 589 | 3 642 | 3 785 |
| Brier (objectif) | 0,113 | 0,122 | 0,112 | 0,114 | 0,116 |
| Bonne série* : annoncé (réel +1 573) | +504 | +1 424 | +839 | +1 071 | +1 234 |
| Série noire** : annoncé (réel +1 385) | +331 | −854 | −21 | −350 | −573 |

\* 5 derniers ≥ 80 %, global ≤ 50 % : 86 cas. ** 5 derniers ≤ 20 %, global ≥ 50 % : 491 cas. Variation de RS sur 20 matchs.

- En moyenne sur la population, un match récent ne prédit guère mieux qu'un match ancien (régression : poids par
  match 0,013 pour les 10 derniers, 0,010 au-delà de 20). Sans estompage, surpondérer dégrade donc le long terme.
- L'estompage rend la précision globale équivalente à l'ancien calcul tout en suivant la forme du moment.
- Limite : après une série noire, la prédiction est trop pessimiste (les joueurs de l'échantillon rebondissent).
- Le choix a été fait sur les mêmes données que le test : pas de validation sur des joueurs mis de côté.

## 4. Le modèle retenu

Simulation de Monte-Carlo, 2 000 suites de matchs :

1. **Taux de victoire** : 45 % pour les 5 derniers matchs, 35 % pour les 5 d'avant, 20 % pour les plus anciens,
   ramené vers 50 % (+5 victoires / +5 défaites fictives). Il revient ensuite vers le niveau global
   (moitié du chemin tous les 20 matchs simulés).
2. **Taille des gains/pertes** : tirée parmi tes vrais gains/pertes récents (demi-vie de 20 matchs).
3. **Effet du rang** : chaque gain tiré est multiplié par `G(RS simulé) / G(RS où il a été obtenu)`,
   chaque perte par `P(RS simulé) / P(RS où elle a été obtenue)`, avec G et P la courbe intra-joueur mesurée (§ 3 bis).
   Sous 30k (pas de données population) : courbe plate, conforme à tes données.
4. **Paramètres à distance** : la courbe est dans `season.json` sur GitHub (`"rsCurve"`), mise à jour chaque
   saison sans nouvelle version de l'app ; une courbe par défaut est intégrée si le fichier est inaccessible.
5. **Garde-fous** : RS jamais négatif ; variations > 2 500 RS ignorées ; au moins 10 matchs (complétés par la
   saison précédente en début de saison) ; graine fixe pour un affichage stable.

Sortie : pour chaque match futur, médiane, 10e et 90e percentiles ; pour l'objectif, la probabilité de
l'atteindre avant la fin de saison. 40 000 tirages : quelques millisecondes, hors du thread principal.

## 5. Intégration dans l'app

### Graphique (onglet Statistiques)
- Après le dernier match : zone dorée transparente (10e – 90e percentile) et médiane en pointillés,
  sur 20 matchs ; mention « Estimation ».
- Interrupteur « Prédiction » à côté de 7 jours / 30 jours / Saison, mémorisé ; vue « Saison » uniquement.
- L'axe vertical inclut la zone ; toucher la zone affiche « Dans 20 matchs : entre X et Y RS
  (8 chances sur 10), le plus probable Z » ; TalkBack lit la même phrase.

### Carte Objectif (Dashboard)
- « Atteint en 70 à 130 matchs » et « 35 % de chances avant la fin de saison », avec ton rythme réel
  (matchs par jour) et la date de fin de `season.json`. C'est là que la courbe compte le plus.
- Objectif de place (joueur Ruby : top 250, 100, 50, 10, n°1) : l'objectif monte pendant qu'on joue (§ 7).

### Code
- `Prediction.kt` : courbe, simulation, percentiles, probabilité d'objectif (sans interface, testable).
- `SharedUI.kt` : dessin dans `InteractiveRankChart` + interrupteur ; `TabHome.kt` : carte Objectif.
- `Reminders.kt` : lecture de `rsCurve` dans `season.json` ; `season.json` : ajout de la courbe.
- Tests unitaires : calibration ≈ 80 % sur données simulées ; courbe monotone ; RS ≥ 0.

## 7. Objectifs de place : le classement monte pendant qu'on joue (21/12/2026)

Un joueur Ruby n'a plus de rang au-dessus : ses objectifs sont des places (top 250, 100, 50, 10, n°1).
Le score à atteindre est celui de cette place, qui **monte tous les jours** : viser le score d'aujourd'hui
sous-estime l'effort.

### Mesure (`fetch_top.js`, `place_backtest.py`)
Historiques davg25 des 350 premiers du classement (relevés toutes les ~30 min) ; à chaque instant, le score
de la place P est le P-ième score de ces joueurs. Contrôle : on retombe exactement sur le classement actuel
aux 5 places. Il manque les joueurs sortis des 350 premiers : le passé du 250e est un peu sous-estimé
(pente 177 RS/j avec 350 joueurs, 209 avec 300) ; places 1 à 100 identiques avec 300 ou 350 joueurs.

| Place | 250 | 100 | 50 | 10 | 1 |
|---|---|---|---|---|---|
| Score le 21/12 | 58 495 | 62 209 | 63 390 | 67 227 | 70 584 |
| Il y a 28 jours | 52 646 | 57 972 | 60 339 | 64 468 | 68 337 |
| Montée sur les 7 derniers jours (RS/jour) | 177 | 76 | 63 | 103 | 91 |
| Moyenne entre il y a 8 et 6 semaines (RS/jour) | 453 | 494 | 528 | 642 | 469 |

La montée ralentit au fil de la saison : une valeur fixe vieillit vite, d'où la mesure faite par l'app.

### Backtest : prévoir le score d'une place 7 ou 14 jours plus tard
Erreur moyenne en RS (36 et 29 points de départ sur 8 semaines), places 250 / 100 / 50 / 10 / 1 :

| Méthode | à 7 jours | à 14 jours |
|---|---|---|
| Montée ignorée (score d'aujourd'hui) | 1 723 / 1 346 / 1 082 / 828 / 877 | 3 351 / 2 640 / 2 077 / 1 577 / 1 617 |
| Pente sur 3 jours | 489 / 428 / 418 / 548 / 470 | 1 073 / 974 / 1 037 / 1 210 / 1 230 |
| **Pente sur 7 jours (retenue)** | 500 / 403 / 442 / 522 / 519 | 1 244 / 1 074 / 1 312 / 1 238 / 1 485 |
| Pente sur 14 jours | 533 / 564 / 677 / 800 / 675 | 1 533 / 1 508 / 1 937 / 1 882 / 1 804 |

Tenir compte de la montée divise l'erreur par 2 à 3. 3 et 7 jours se valent ; 7 jours lisse mieux les
creux de la semaine.

### Dans l'app
- À chaque lecture du classement (celle du seuil Ruby, au plus une par heure ; une par jour en arrière-plan
  si l'objectif est une place), l'app garde les scores des 5 places : un relevé toutes les 2 h au plus,
  7 jours (`ruby_track`). Montée = pente des relevés des 7 derniers jours, s'ils couvrent au moins 2 jours ;
  sinon la valeur type mesurée ci-dessus. Jamais négative.
- Simulation : la montée par jour est ramenée à un match avec le rythme du joueur (matchs par jour) ;
  le match k doit dépasser « score de la place aujourd'hui + montée × k ». Montée nulle = calcul d'avant.
- Objectif enregistré en négatif avec les objectifs de rang (`rank_goals_v1`, -100 = top 100) :
  les anciennes sauvegardes se lisent sans changement.

## 6. Pistes

- Élargir l'échantillon au-dessus de 45k (Diamant 1 → Ruby) pour fiabiliser le haut de la courbe.
- Refaire la mesure à chaque saison (scripts prêts) et publier la courbe dans `season.json`.
