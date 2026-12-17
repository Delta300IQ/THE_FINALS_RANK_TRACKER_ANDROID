# Prédiction du RS : étude et conception

Mis à jour le 17/12/2026. Statut : codé (`Prediction.kt`, tests `PredictionTest.kt`), testé sur téléphone et jusqu'à 100 matchs, non publié.
Scripts d'analyse : `docs/prediction-research/` (les données des joueurs ne sont pas versionnées).

## 1. Ce que l'on sait du système de RS

- Embark ne publie pas de formule : le gain ou la perte dépend du classement final, du rang des
  coéquipiers et des adversaires, et du résultat
  ([Embark – Rank Score](https://id.embark.games/the-finals/support/faq/117-ranked-cashout-rank-score-rs)).
- Les guides de joueurs décrivent un système à « seed » : plus le RS est haut, plus on est la meilleure
  tête de série du lobby, donc moins de gains
  ([thefinalsloadout](https://thefinalsloadout.com/ranked), [thefinalsboosting](https://www.thefinalsboosting.com/the-finals-ranking-system-explained)).
  Non confirmé par Embark, d'où les mesures ci-dessous.

## 2. Mesure sur 80 joueurs du Top 10 000 (saison 12)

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

## 4. Le modèle retenu

Simulation de Monte-Carlo, 2 000 suites de matchs :

1. **Taux de victoire** : celui de tes matchs récents (demi-vie de 20 matchs), ramené vers 50 % quand il y
   en a peu (+5 victoires / +5 défaites fictives).
2. **Taille des gains/pertes** : tirée parmi tes vrais gains/pertes récents.
3. **Effet du rang** : chaque gain tiré est multiplié par `G(RS simulé) / G(RS où il a été obtenu)`,
   chaque perte par `P(RS simulé) / P(RS où elle a été obtenue)`, avec G et P la courbe mesurée (§ 2).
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

### Code
- `Prediction.kt` : courbe, simulation, percentiles, probabilité d'objectif (sans interface, testable).
- `SharedUI.kt` : dessin dans `InteractiveRankChart` + interrupteur ; `TabHome.kt` : carte Objectif.
- `Reminders.kt` : lecture de `rsCurve` dans `season.json` ; `season.json` : ajout de la courbe.
- Tests unitaires : calibration ≈ 80 % sur données simulées ; courbe monotone ; RS ≥ 0.

## 6. Pistes

- Élargir l'échantillon au-dessus de 45k (Diamant 1 → Ruby) pour fiabiliser le haut de la courbe.
- Refaire la mesure à chaque saison (scripts prêts) et publier la courbe dans `season.json`.
