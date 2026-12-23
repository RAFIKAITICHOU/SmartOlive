# Guide Utilisateur — Application Mobile Olive Diagnostic (OLV-2)

L'application **Olive Diagnostic** propose une interface adaptée aux **3 profils utilisateurs** de la plateforme.

---

## 1. Profil Agriculteur (`ROLE_FARMER`)
1. **Inscription & Connexion** : créez un compte depuis l'écran d'accueil (*« Créer un compte agriculteur »*), puis connectez-vous.
2. **Parcelles & Capture photo (onglet *Capture*)** :
   - Créez ou sélectionnez une parcelle (nom, région, variété d'olivier).
   - Indiquez l'organe photographié (**Feuille**, **Fruit** ou **Arbre**).
   - Prenez une photo avec la **Caméra** ou importez-la depuis la **Galerie**, puis lancez **« Contrôler & Lancer le diagnostic IA »**.
   - Si l'image est floue, mal exposée ou trop petite, l'application affiche la raison exacte du rejet (`INVALID_IMAGE`) et des conseils de reprise.
3. **Suivi des diagnostics (onglet *Diagnostics*)** :
   - Consultez le statut (`PENDING`, `PROCESSING`, `COMPLETED`, `ABSTAINED`, `CONFIRMED`).
   - Appuyez sur un diagnostic pour voir la maladie suggérée, le score de confiance, la version du modèle, le nombre de lésions repérées et l'avertissement sur le caractère provisoire avant validation agronomique.
4. **Alertes & Notifications (onglets *Alertes* et *Notifs*)** :
   - Les alertes phytosanitaires n'apparaissent qu'après confirmation d'un agronome (`RG03`).
   - Vous pouvez accuser réception d'une alerte et marquer vos notifications comme lues.

---

## 2. Profil Agronome (`ROLE_AGRONOMIST`)
> Les comptes agronomes ne sont pas en auto-inscription : ils sont créés et habilités par l'administrateur (`EF01`).

1. **File de validation (onglet *À valider*)** :
   - Liste tous les diagnostics en attente de validation humaine, avec les dossiers **incertains (`ABSTAINED`) mis en priorité**.
2. **Décision experte** :
   - Appuyez sur **Valider** pour ouvrir le formulaire de décision :
     - **Confirmer** : confirme la maladie proposée par l'IA, enregistre la gravité (`LOW`–`CRITICAL`), la surface affectée (%) et vos recommandations → génère l'alerte phytosanitaire et notifie l'agriculteur.
     - **Corriger** : sélectionne la bonne maladie parmi les 7 classes de l'olivier → génère l'alerte et enregistre automatiquement la correction dans `dataset-service` pour les futurs entraînements.
     - **Rejeter** : rejette la prédiction (ex. ombre ou mauvaise prise de vue) → notifie l'agriculteur sans créer d'alerte d'intervention.

---

## 3. Profil Administrateur (`ROLE_ADMIN`)
- Compte initial (développement) : `admin@olive-platform.ma` / `Admin@2026!`.
- **Gestion des comptes (onglet *Utilisateurs*)** :
  - Appuyez sur **« Nouvel expert »** pour créer et habiliter un compte **Agronome** (`ROLE_AGRONOMIST`) ou **Administrateur**.
  - Activez ou désactivez n'importe quel compte à tout moment via l'interrupteur dédié (la désactivation révoque immédiatement les refresh tokens).
