# yolo11n_olive.pt

YOLO11n affiné pour détecter 7 maladies et ravageurs de l'olivier sur des **photos rapprochées**.

| | |
|---|---|
| Entrée | image RGB, 960 px |
| Classes | `0 peacock_spot`, `1 aculus`, `2 anthracnose`, `3 black_scale`, `4 psyllid`, `5 tuberculosis`, `6 olive_fly` |
| Origine | `runs/ft/ft_far_exact/weights/best.pt` (mode exact, graine 42) |
| Taille | 5,6 Mo, 2,6 M de paramètres |
| Seuil de détection | 0.25 |
| Seuil d'abstention | 0.45 |
| Température | 1.0 (voir plus bas) |

L'ordre des classes est celui du fichier. `OLIVE_DISEASE_CLASSES` a un autre ordre : toujours lire le nom avec `results[0].names`, jamais avec l'indice.

## Résultats (test, 234 images à vraies boîtes)

mAP@0.5 : 0.518. F1 macro au seuil 0.25 : 0.518.

| Classe | Précision | Rappel |
|---|---|---|
| peacock_spot | 0.66 | 0.59 |
| anthracnose | 0.72 | 0.72 |
| black_scale | 0.50 | 0.59 |
| psyllid | 0.43 | 0.32 |
| tuberculosis | 0.46 | 0.55 |
| olive_fly | 0.25 | 0.65 |

`aculus` n'a pas de vraies boîtes : ses scores portent seulement sur des feuilles entières.

**Au niveau de l'image** : avec le seuil d'abstention 0.45, le modèle répond sur 83 % de ces images et la maladie principale est bien présente dans 91 % des réponses. Sur 38 feuilles saines photographiées sur fond uni, aucune n'a reçu de maladie.

**Température** : sur le test, l'erreur de calibration est de 0.021 avec T = 1.0 et de 0.036 avec T = 1.15. La valeur 1.0 est donc préférable. `calibration_validated` reste à `false`.

## Limites

- Trois alertes `olive_fly` sur quatre sont fausses et deux `psyllid` sur trois sont manqués : ces deux classes doivent passer par l'agronome.
- Une feuille saine donne `ABSTAINED` (aucune lésion trouvée), pas un statut « sain » : le contrat gRPC n'en prévoit pas.
- Pas adapté à la vidéo ni aux vues lointaines : pour cela, utiliser le modèle « vue lointaine » (`yolo11n_loin`).
- Images de test issues du web, pas de validation en verger. Aide au diagnostic seulement.
- Ultralytics est distribué sous licence AGPL-3.0 : à vérifier avant toute diffusion commerciale.

Code d'entraînement et d'évaluation : https://github.com/LayhiRayan/OLV-Smart
