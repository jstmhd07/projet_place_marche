# Dossier de Conception (Jalon J1) — Place de marché multi-vendeurs

## 1. Architecture en couches et packages

L'application respecte une architecture stricte en 5 packages où chaque couche n'appelle que la couche immédiatement inférieure :

1. `com.placemarche.modele` : entités métier (POJO) et énumérations (`BigDecimal` pour les montants, `java.time.LocalDateTime` pour les dates). Aucune dépendance vers `java.sql`.
2. `com.placemarche.dao` & `com.placemarche.dao.jdbc` : interfaces DAO par entité et implémentations JDBC manuelles (`PreparedStatement`, `try-with-resources`, mapping explicite `ResultSet` → objet).
3. `com.placemarche.service` & `com.placemarche.service.exception` : règles de gestion (RG-01 à RG-15), vérification des rôles, transactions JDBC explicites (`setAutoCommit(false)`, `commit`, `rollback`) et exceptions métier dédiées.
4. `com.placemarche.ui` : interface graphique Java Swing, aperçu avant impression, appels longs exécutés hors de l'EDT via `SwingWorker`. Aucune requête SQL ni règle métier dans cette couche.
5. `com.placemarche.util` : chargement de `config.properties`, pool de connexions manuel (`BlockingQueue<Connection>`), hachage PBKDF2 (`javax.crypto`), gestion de session et cache mémoire.

---

## 2. Cas d'utilisation et descriptions détaillées

Le diagramme de cas d'utilisation source se trouve dans [cas_utilisation.puml](uml/cas_utilisation.puml) (6 acteurs : Visiteur, Client, Vendeur, Administrateur, Passerelle de paiement, Transporteur ; 18 cas).

### Cas d'utilisation détaillé : « Passer une commande »
- **Acteur principal** : Client (hérite de Visiteur).
- **Préconditions** :
  - Le client est authentifié (`Role.CLIENT`).
  - Son panier contient au moins un article (`PanierItem`) rattaché à une offre active d'une boutique au statut `VALIDEE`.
  - Le client dispose d'au moins une adresse de livraison sélectionnée.
- **Scénario nominal** :
  1. Le client valide son panier et sélectionne son adresse de livraison.
  2. Le système démarre une transaction JDBC (`setAutoCommit(false)`).
  3. Pour chaque article du panier, le système verrouille l'offre (verrouillage optimiste via colonne `version`, RG-07), vérifie `stockDisponible >= quantite` (RG-03, RG-04) et réserve la quantité (`stock_reserve += quantite`).
  4. Le système fige le prix unitaire de l'offre (RG-05) et calcule la commission de chaque ligne selon la priorité vendeur > catégorie > défaut 10 % (RG-08, RG-09) en `BigDecimal`.
  5. Le système regroupe les lignes par `boutiqueId` et crée une `Commande` (statut `EN_ATTENTE`, expiration = création + 15 min selon RG-06) découpée en `SousCommande`, une par vendeur (EF-17).
  6. Le système enregistre les `MouvementStock` (`RESERVATION`), vide le panier du client, valide la transaction (`commit`) et lance le cas inclus « Payer la commande ».
- **Scénarios alternatifs** :
  - **Stock insuffisant / accès concurrent (RG-04, RG-07)** : `StockInsuffisantException` ou `ConcurrenceException` levée, `rollback` de la transaction, message clair affiché au client.
  - **Boutique suspendue entre-temps (RG-01)** : l'offre est inactive, `MetierException` levée, `rollback`.

### Cas d'utilisation détaillé : « Payer la commande »
- **Acteur principal** : Client. **Acteur secondaire** : Passerelle de paiement (système externe).
- **Préconditions** :
  - Une `Commande` au statut `EN_ATTENTE` existe et n'est pas expirée (`maintenant <= dateExpiration`).
- **Scénario nominal** :
  1. Le système appelle l'interface `PasserellePaiement` (mode test / simulateur) avec la référence et le montant total.
  2. La passerelle retourne un statut `SUCCES` et une `referenceTransaction` unique.
  3. Le système vérifie l'idempotence (RG-10) : si `referenceTransaction` existe déjà, aucun second traitement n'est effectué.
  4. Dans une transaction JDBC, le système enregistre le `Paiement` (`SUCCES`), passe la `Commande` et ses `SousCommande` au statut `PAYEE` (RG-13), décrémente définitivement `stock_physique` et `stock_reserve` sur chaque offre, historise `MouvementStock` (`SORTIE`) et journalise une alerte si `stock_physique <= seuil_alerte` (EF-15).
  5. La transaction est validée (`commit`).
- **Scénarios alternatifs** :
  - **Paiement refusé / échec passerelle** : le `Paiement` est enregistré en `ECHEC`, la commande reste `EN_ATTENTE` jusqu'à expiration (RG-06).
  - **Commande expirée (> 15 min)** : le paiement est refusé, la commande passe à `EXPIREE` et son stock réservé est libéré (`LIBERATION`).

---

## 3. Diagramme de classes et justification des relations

Source : [diagramme_classes.puml](uml/diagramme_classes.puml).

### Justification des compositions (`*--`)
- `Utilisateur *-- Adresse` : une adresse de livraison appartient exclusivement à un utilisateur ; sa suppression entraîne celle de ses adresses.
- `Boutique *-- Offre` : une offre commerciale n'a d'existence que portée par une boutique vendeuse.
- `Offre *-- MouvementStock` : l'historique des mouvements de stock est indissociable du cycle de vie de l'offre.
- `Commande *-- SousCommande` et `SousCommande *-- LigneCommande` : le découpage multi-vendeurs et les lignes de commande constituent la structure interne de la commande et n'existent pas indépendamment.
- `Expedition *-- EvenementSuivi` : les événements de suivi sont propres à une expédition donnée.

### Correspondance Classes ↔ Exigences (EF-xx) et Règles (RG-xx)

| Classe | Exigences (EF) | Règles de gestion (RG) |
|---|---|---|
| `Utilisateur`, `Adresse` | EF-01, EF-04, EF-29 | RG-15 (PBKDF2, contrôle rôle) |
| `Boutique` | EF-02, EF-03, EF-23, EF-31 | RG-01 (validation/suspension), RG-08 (taux vendeur) |
| `Categorie`, `Produit` | EF-05, EF-06, EF-09, EF-10, EF-11, EF-12 | RG-08 (taux catégorie) |
| `Offre`, `MouvementStock` | EF-07, EF-08, EF-13, EF-14, EF-15 | RG-01, RG-02, RG-03, RG-04, RG-07 |
| `PanierItem` | EF-16 | RG-04 |
| `Commande`, `SousCommande`, `LigneCommande` | EF-17, EF-18, EF-19 | RG-05, RG-06, RG-08, RG-09, RG-11, RG-12, RG-13 |
| `Paiement` | EF-20, EF-21, EF-22, EF-24 | RG-10 (idempotence), RG-11 (remboursement) |
| `Expedition`, `EvenementSuivi` | EF-25, EF-26, EF-27 | RG-13 |
| `Avis` | EF-28 | RG-14 |
| `ReleveVendeur` (DTO calculé) | EF-23, EF-32 | Agrège les montants des sous-commandes de la boutique sur une période |

---

## 4. Passage Objet → Relationnel MySQL

Le script complet se trouve dans [schema.sql](../../sql/schema.sql).

- **Énumérations** : mappées vers des colonnes `ENUM(...) NOT NULL` (ou `VARCHAR`) dans MySQL pour garantir l'intégrité des valeurs au niveau SGBD tout en les représentant par des `enum` Java dans `modele`.
- **Auto-association (`Categorie`)** : clé étrangère nullable `parent_id REFERENCES categorie(id)` modélisant l'arbre de catégories (EF-05).
- **Association plusieurs-à-plusieurs (`Produit` ↔ `Boutique`)** : matérialisée par la table porteuse d'attributs `offre` (`prix`, `etat`, `stock_physique`, `stock_reserve`, `version`) avec contrainte d'unicité `UNIQUE (produit_id, boutique_id, etat)` garantissant la règle **RG-02**.
- **Verrouillage optimiste (RG-07)** : colonne `version INT NOT NULL DEFAULT 0` sur la table `offre`.
- **Montants financiers (RG-09)** : type `DECIMAL(12,2)` sur tous les prix, commissions et totaux, manipulé avec `java.math.BigDecimal`.
- **Indexation (Section 7)** :
  - `FULLTEXT INDEX idx_produit_fulltext (nom, description)` pour la recherche plein texte (EF-09).
  - Index composites sur `offre(active, etat, prix)` et `offre(boutique_id, active)` pour la recherche à facettes et le filtrage vendeur.
