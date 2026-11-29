# GS Compta PulseLock — prototype Nova Pulse

Il s'agit d'un prototype HTML pour Android, installable en PWA, qui fonctionne hors ligne et garde toutes les données sur l'appareil. Il est chiffré et couvre les modules suivants : ventes, journal, stocks au coût moyen pondéré, créances et acomptes, dettes fournisseurs, trésorerie et statistiques. C'est une lignée séparée : le dossier `pulse/` ne modifie pas la visionneuse située à la racine du dépôt.

## Lancer

- **En ligne (GitHub Pages)** : ouvrir `…/pulse/` dans Chrome Android, puis menu ⋮ → *Installer l'application*.
- **En local** : depuis la racine du dépôt, lancer `python3 -m http.server 8765`, puis ouvrir `http://localhost:8765/pulse/`.
- **Premier écran** : choisir *Découvrir avec le jeu d'essai* (données fictives sur 45 jours), puis créer un code de 6 à 8 chiffres.

## Recette

```bash
node --test pulse/tests/*.test.mjs                          # 20 tests du moteur métier
python3 -m http.server 8765 &                               # puis :
node pulse/tests/e2e.cjs http://localhost:8765 /tmp/captures # 14 étapes dans Chromium, gabarit Android 393×873
```

Les captures produites par la recette se trouvent dans `docs/captures/`.

## Architecture

| Fichier | Rôle |
|---|---|
| `core.js` | Moteur métier pur, sans DOM. Montants en centimes entiers. Chaque commande s'exécute sur une copie et n'est validée que si **tous les invariants** tiennent (fonction `run` → `integrity`). |
| `vault.js` | Coffre local : PBKDF2-SHA-256 avec 600 000 itérations, puis AES-256-GCM (WebCrypto natif). Comprend aussi la sauvegarde chiffrée exportable et le blocage progressif après 5 codes erronés. |
| `app.js` | Interface Nova Pulse : navigation basse Accueil · Journal · Ajouter · Stocks · Stats ; tiroir pour les rubriques complémentaires ; Paramètres et Verrouiller toujours accessibles en haut. |
| `demo.js` | Jeu d'essai déterministe et fictif. |
| `sw.js` | Cache hors ligne limité au dossier `./pulse/`. |

Il n'y a aucune dépendance externe. La CSP interdit tout appel réseau sortant (`connect-src 'self'`).

## Cahier des charges consolidé : règles et décisions

### Ventes et règlements
1. **Fait générateur = livraison.** Une commande *en attente* crée une sortie prévue (le stock est réservé). Le CA, le coût des ventes et la créance naissent à la livraison.
2. **Prix final** saisi en €, modifiable sur la commande uniquement. Le catalogue propose des couples quantité/prix suggérés. Les quantités se saisissent en g/kg, mL/L ou à l'unité.
3. **Règlement** immédiat, partiel ou différé. Une *vente anonyme* doit être réglée intégralement, car une créance anonyme ne peut pas être rattachée à un client.
4. **Acompte** = encaissement non affecté. L'utiliser exige une confirmation explicite. Une **affectation ne crée aucun encaissement** (ce point est testé).
5. **Annulation de règlement** : motif obligatoire. Le règlement reste visible, barré, et ses affectations sont levées. L'annulation est refusée si l'acompte a déjà été remboursé.
6. **Retour client** : le CA et le montant facturé diminuent. Le produit est remis en stock au coût de sortie d'origine, ou compté en perte. Un trop-perçu redevient un acompte remboursable.
7. **Corbeille** réversible. Une restauration est refusée si elle rendrait un acompte négatif ou le stock insuffisant.

### Stocks
8. **Grandeurs suivies** : stock physique, réservé (commandes en attente), disponible (physique − réservé), entrées prévues (réassorts non reçus) et prévisionnel (disponible + entrées prévues).
9. **Réassort** : saisie du prix total ou du coût unitaire, avec conversion automatique. L'entrée en stock et la dette fournisseur n'interviennent **qu'à la réception confirmée**.
10. **Coût moyen pondéré** perpétuel, rejoué dans l'ordre chronologique. **Prix de vente moyen pondéré** calculé sur les ventes réelles, nettes des retours.
11. **Ajustements** (inventaire, casse, perte) valorisés au coût moyen. Les pertes figurent dans les dépenses. Le stock initial est saisi avec son coût d'achat.
12. Stock négatif refusé par défaut (paramétrable). La valeur du stock n'est **jamais** ajoutée à la trésorerie.

### Finance et statistiques
13. **Solde disponible** = espèces. **Trésorerie totale** = espèces + comptes, affichée seulement si elle diffère du solde disponible.
14. **Dépenses** = charges + pertes de stock. Un achat de marchandises n'est pas une dépense immédiate : il devient un coût à la vente.
15. **Bénéfice** = CA − coût d'achat des ventes − dépenses. Deux taux sont affichés sans ambiguïté : **taux de marque** (marge / CA) et **taux de marge** (marge / coût).
16. **Journée** : quatre indicateurs (CA, Dépenses, Bénéfice, Solde de fin de journée), plus le rapprochement *solde début + entrées − sorties = solde fin*.
17. **Clients** : un *nouveau client* est un client dont la 1re commande livrée tombe dans la période. Un *client récurrent* était déjà client avant la période. Un *client fidèle* a passé au moins 2 commandes dans la période. La *fréquence* vaut commandes ÷ clients distincts. Les clients anonymes sont exclus des indicateurs clients mais comptés dans le CA.
18. **Dédoublonnage** : à la création d'une fiche, détection par téléphone normalisé (+33 → 0) ou par nom normalisé (sans accents ni casse). La fusion des fiches rattache commandes et règlements à la fiche conservée.
19. **Vues** Jour, Semaine, Mois et Année. Trois interactions : toucher un point, comparer à la période précédente, ouvrir la période détaillée.

## Limites (honnêtes)
- Il n'existe pas d'APK natif, et l'application n'a pas été testée sur un Redmi physique. La recette tourne dans Chromium avec un gabarit Android.
- Le chiffrement repose sur WebCrypto natif et n'a pas été audité de façon indépendante. Un code court reste attaquable hors ligne si l'appareil est compromis.
- La TVA n'est pas gérée (option à spécifier).
- Les données du jeu d'essai sont fictives.
