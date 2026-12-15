# Rapport technique — Place de marché multi-vendeurs

**Projet de développement en binôme**  
ISEP Amadou Trawaré, département Informatique  
Année universitaire 2026–2027  
Technologies : Java 17, Swing, JDBC, MySQL 8, Maven, JUnit 5

> Ce document décrit la conception et l’implémentation observées dans le code source du projet. Les mesures de performance n’ayant pas été fournies, elles ne sont pas inventées : la section correspondante précise le protocole à exécuter et les résultats à consigner.

## Résumé

Le projet réalise une application de bureau de place de marché dans laquelle plusieurs vendeurs peuvent proposer des offres sur un catalogue commun. Un client peut regrouper dans son panier des offres de boutiques différentes, créer une commande unique et effectuer un paiement en mode test. La commande est alors répartie en sous-commandes par boutique. Le système gère également les stocks, les commissions, les expéditions, le suivi et les avis.

L’application est développée en Java standard avec Swing et JDBC, sans framework applicatif ni ORM. Le code est organisé en couches séparant le modèle, la persistance, les règles métier, l’interface et les utilitaires. Les tests JUnit utilisent des dépôts en mémoire pour valider les règles principales sans nécessiter de serveur MySQL.

## 1. Contexte et objectifs

Les petits commerçants et artisans ont besoin d’une vitrine commune pour publier leurs produits et traiter des commandes en ligne. Une place de marché mutualisée permet à plusieurs boutiques de partager un catalogue tout en conservant leurs offres, stocks, commandes et reversements distincts.

Le principal enjeu métier est l’achat multi-vendeurs. Le client règle une commande globale en une seule fois, tandis que chaque vendeur prépare et expédie la partie qui le concerne. Le système doit donc préserver la cohérence des stocks, figer le prix vendu, calculer les commissions et synchroniser les statuts entre commande, sous-commandes et expéditions.

Les objectifs techniques sont les suivants :

- modéliser les comptes, boutiques, catégories, produits, offres, paniers, commandes et livraisons ;
- séparer l’interface, les services métier et les accès JDBC ;
- protéger les règles métier contre les erreurs de saisie et les accès non autorisés ;
- gérer les réservations de stock et les transitions de statut ;
- fournir une recherche filtrée, des écrans Swing et des aperçus de documents imprimables ;
- mesurer les performances et appliquer des optimisations adaptées à MySQL.

## 2. Périmètre fonctionnel

### 2.1 Acteurs

Le système distingue quatre rôles humains et deux systèmes externes :

| Acteur | Responsabilités principales |
|---|---|
| Visiteur | Parcourir et rechercher les offres sans compte. |
| Client | Gérer ses adresses et son panier, commander, payer, annuler selon les règles, suivre ses colis et déposer un avis. |
| Vendeur | Ouvrir une boutique, gérer ses offres et ses stocks, traiter ses sous-commandes, expédier et consulter son relevé. |
| Administrateur | Valider ou suspendre les boutiques, gérer les catégories et les taux de commission. |
| Passerelle de paiement | Simuler l’acceptation ou le refus d’un paiement et le remboursement. |
| Transporteur | Simuler les étapes et événements de suivi d’une expédition. |

Le diagramme des cas d’utilisation source est disponible dans [cas_utilisation.puml](uml/cas_utilisation.puml). Il montre 18 cas et les relations entre le client, le vendeur, l’administrateur et les systèmes externes.

### 2.2 Scénario de commande multi-vendeurs

Le client sélectionne une adresse de livraison et valide son panier. Le service de commande vérifie les offres et la disponibilité, réserve le stock, fige les prix dans les lignes de commande et regroupe ces lignes par boutique. Il crée une commande principale et une sous-commande par vendeur. Les sous-commandes conservent leur propre cycle de préparation et d’expédition.

Le paiement est traité par une interface commune à la passerelle simulée et à l’implémentation HTTP. Lorsque le paiement réussit, le service met à jour les statuts et transforme les quantités réservées en sorties définitives de stock. En cas d’expiration ou d’annulation admissible, les réservations sont libérées et, si nécessaire, le paiement est remboursé.

### 2.3 Modules couverts

| Module | Fonctionnalités présentes dans le projet |
|---|---|
| Comptes et boutiques | Inscription, connexion, rôles, adresses, demande d’ouverture et modération des boutiques. |
| Catalogue | Catégories hiérarchiques, fiches produit, offres vendeur, prix, état et stock. |
| Recherche | Critères de recherche et de tri, filtres, comptages de facettes et pagination. |
| Stocks | Ajustements historisés, réservation, libération, décrément définitif et seuil d’alerte. |
| Panier et commandes | Gestion du panier, commande globale et découpage en sous-commandes. |
| Paiement | Simulateur, confirmation idempotente, commissions, annulation et remboursement. |
| Livraison | Création d’expédition, événements de suivi, transition des statuts et avis après livraison. |
| Interface et impression | Interfaces Swing par rôle, tableaux de bord et aperçus de documents imprimables. |

## 3. Conception logicielle

### 3.1 Architecture en couches

Le projet suit une architecture en couches, avec les packages principaux `com.placemarche.modele`, `dao`, `service`, `ui` et `util`.

1. **Modèle** : objets métier et énumérations. Les montants utilisent `BigDecimal` et les dates reposent sur les types de `java.time`. Le modèle ne dépend pas de JDBC.
2. **DAO** : interfaces par domaine et implémentations JDBC dans `dao.jdbc`. Les requêtes utilisent `PreparedStatement`, les résultats sont mappés manuellement et les ressources sont gérées avec `try-with-resources`.
3. **Services** : règles de gestion, autorisations, validations et orchestration de transactions. Les services appellent les DAO au lieu de laisser l’interface manipuler directement la base.
4. **Interface Swing** : fenêtre principale, vues selon le rôle et documents d’impression. Les opérations de recherche et de commande les plus longues sont exécutées via `SwingWorker` afin de ne pas bloquer le thread graphique.
5. **Utilitaires** : chargement de configuration, pool de connexions, cache TTL, journalisation, formatage, hachage des mots de passe et gestion de session.

La passerelle de paiement et le transporteur sont isolés derrière des interfaces Java. Cette séparation permet d’utiliser un simulateur pendant la démonstration et les tests, sans dépendre d’un service réel.

### 3.2 Modèle métier

Le diagramme de classes source se trouve dans [diagramme_classes.puml](uml/diagramme_classes.puml). Il représente notamment `Utilisateur`, `Adresse`, `Boutique`, `Categorie`, `Produit`, `Offre`, `MouvementStock`, `PanierItem`, `Commande`, `SousCommande`, `LigneCommande`, `Paiement`, `Expedition`, `EvenementSuivi` et `Avis`.

L’offre relie un produit à une boutique et porte les informations propres au vendeur : prix, état, stock physique, stock réservé, seuil d’alerte et numéro de version. Cette structure permet à plusieurs boutiques de vendre le même produit à des conditions distinctes.

La commande regroupe des sous-commandes par vendeur. Les lignes de commande conservent le prix unitaire au moment de l’achat, le taux de commission appliqué, le montant de commission et le montant net vendeur. Les états de boutique, commande, sous-commande, paiement, expédition et mouvement de stock sont représentés par des énumérations.

Les compositions et les choix de modélisation objet-relationnel sont décrits dans [conception.md](conception.md). Le script relationnel complet est [schema.sql](../sql/schema.sql).

### 3.3 Persistance MySQL

Le schéma utilise des clés primaires auto-incrémentées, des clés étrangères et des contraintes d’unicité. Les montants sont stockés en `DECIMAL(12,2)`. La colonne `version` de l’offre permet le verrouillage optimiste. Des contraintes SQL empêchent notamment les stocks réservés ou physiques de devenir négatifs et imposent une note d’avis comprise entre 1 et 5.

Les tables couvrent les utilisateurs et adresses, boutiques, catégories, produits, offres, mouvements de stock, panier, commandes, sous-commandes, lignes, paiements, expéditions, événements de suivi et avis. Les scripts d’initialisation sont [schema.sql](../sql/schema.sql) et [data.sql](../sql/data.sql).

### 3.4 Transactions et concurrence

`JdbcTransactionRunner` encadre les opérations atomiques avec désactivation de l’auto-commit, validation par `commit` et annulation par `rollback` en cas d’échec. Pour réserver un stock, le DAO met à jour l’offre si sa version correspond encore à la version lue et si la quantité demeure disponible. Une mise à jour qui n’affecte aucune ligne signale une concurrence ou une insuffisance de stock ; le service interrompt alors la commande.

Ce mécanisme évite que deux transactions valident simultanément la dernière unité d’une offre. Le test de concurrence utilise plusieurs tâches synchronisées et vérifie qu’une seule des deux commandes réussit.

## 4. Réalisation

### 4.1 Comptes, sécurité et rôles

`AuthService` gère l’inscription, la connexion, la déconnexion, les adresses et l’utilisateur présent dans la session. L’adresse électronique est normalisée avant recherche et création. L’inscription directe avec le rôle administrateur est refusée.

Les mots de passe sont hachés au moyen de PBKDF2 avec un sel. Les services vérifient le rôle et la propriété des ressources avant les actions protégées. Par exemple, un vendeur ne peut consulter ou modifier les offres d’une autre boutique.

### 4.2 Catalogue, filtres et pagination

`CatalogueService` orchestre les recherches et s’appuie sur `OffreDaoJdbc` pour construire la requête SQL et ses filtres. Les critères prennent en charge mot-clé, catégorie, prix minimum et maximum, boutique, marque, état, attribut, disponibilité et note minimale. Le tri proposé inclut pertinence, prix croissant, prix décroissant et nouveauté. La taille de page est bornée à 50 éléments.

Les résultats comprennent des comptages pour les catégories, marques, boutiques et états. Une pagination keyset est également disponible pour parcourir les offres par identifiant. Les scripts SQL comprennent des index composites et un index FULLTEXT. La recherche par mot-clé du DAO utilise `MATCH(p.nom, p.description) AGAINST (... IN NATURAL LANGUAGE MODE)` pour interroger cet index ; le tri par pertinence utilise également le score de cette recherche.

### 4.3 Stock et commandes

Le stock disponible est défini par la différence entre le stock physique et le stock réservé. Lorsqu’une commande est créée, les quantités sont réservées et un mouvement est enregistré. Le paiement réussi transforme la réservation en sortie définitive. L’expiration d’une commande non payée libère les quantités réservées. Les services refusent les opérations qui dépassent le stock disponible.

Le prix unitaire et les données financières nécessaires sont figés dans les lignes de commande. La commission est déterminée selon la priorité configurée : taux vendeur, puis taux de catégorie, puis taux par défaut de 10 %. Les calculs utilisent `BigDecimal`.

### 4.4 Paiement, annulation et livraison

L’interface `PasserellePaiement` définit les opérations utilisées par les services. Le simulateur fournit le chemin de démonstration ; `HttpPasserellePaiement` illustre l’intégration HTTP avec `java.net.http.HttpClient`. La confirmation de paiement est idempotente par référence de transaction.

L’annulation est contrôlée par le service : elle est refusée si une sous-commande a déjà été expédiée ou livrée. Pour une commande payée, un remboursement est demandé à la passerelle et les stocks sont rétablis selon les règles implémentées.

Le transporteur simulé fournit des événements horodatés. Les transitions de sous-commande suivent le cycle prévu, de l’attente au paiement, à la préparation, à l’expédition puis à la livraison. Un client ne peut laisser un avis qu’après livraison et une contrainte d’unicité empêche un second avis sur la même ligne de commande.

### 4.5 Interface et documents

`MainFrame` présente le catalogue, les filtres, le panier et les espaces client, vendeur et administrateur. Les recherches et le passage de commande utilisent `SwingWorker`. Les montants et les dates sont formatés par les utilitaires du projet. La capture d’écran de démonstration peut être insérée ici par l’équipe.

`DocumentImpression` implémente `Printable` et prépare les documents suivants : facture client, bon de préparation, étiquette d’expédition et relevé vendeur. Une fenêtre d’aperçu permet de lancer l’impression ou d’utiliser une imprimante virtuelle PDF installée sur le système.

## 5. Tests et validation

### 5.1 Stratégie

Les tests unitaires sont écrits avec JUnit 5 dans `src/test/java`. `ReglesGestionTest` assemble les services avec `InMemoryRepositories`, ce qui rend les règles métier testables sans démarrer MySQL. Les tests couvrent la validation des boutiques, l’unicité des offres, la disponibilité du stock, le prix figé, l’expiration, la concurrence, les commissions, le paiement idempotent, le remboursement, les transitions de statut, les avis, la recherche, le panier et les contrôles d’accès.

La commande de lancement est :

```powershell
mvn test
```

Le dernier rapport Surefire présent dans le dossier de travail indique 12 tests exécutés, sans échec ni erreur. Cette valeur décrit le rapport disponible au moment de la rédaction ; il faut la confirmer avec une exécution propre de `mvn test` avant la remise finale. Les rapports sont produits dans `target/surefire-reports/`.

### 5.2 Matrice de couverture synthétique

| Règles | Vérification dans la suite de tests |
|---|---|
| RG-01 à RG-04 | Boutique validée, désactivation d’offres, unicité, stock disponible et refus de quantité excessive. |
| RG-05 à RG-07 | Prix figé, expiration avec libération de stock, concurrence sur la dernière unité. |
| RG-08 et RG-09 | Priorité des taux de commission et calculs monétaires avec `BigDecimal`. |
| RG-10 et RG-11 | Confirmation idempotente, annulation, remboursement et refus après expédition. |
| RG-12 à RG-14 | Livraison, transitions, état final de commande et avis unique après livraison. |
| RG-15 | Vérification du hachage et refus d’accès aux ressources d’un autre vendeur. |

Cette matrice regroupe certaines règles dans un même scénario de test. Elle montre la couverture fonctionnelle visée par la suite, mais ne remplace pas une vérification détaillée de chaque branche du code.

### 5.3 Commandes de vérification technique

Les commandes Maven utilisées pour compiler, tester et produire l’application sont :

```powershell
mvn clean compile
mvn test
mvn package
```

Le JAR empaqueté peut ensuite être démarré avec :

```powershell
java -jar target/place-marche-desktop-1.0.0-SNAPSHOT.jar
```

Pour tester le mode MySQL, il faut démarrer MySQL 8, exécuter `sql/schema.sql` puis `sql/data.sql`, et contrôler les paramètres de `src/main/resources/config.properties`. Si la base n’est pas joignable, l’application peut démarrer dans son mode de démonstration hors ligne ; cette démonstration ne valide pas les DAO MySQL.

## 6. Performance et optimisations

### 6.1 Optimisations présentes dans le code

- **Index SQL** : index FULLTEXT produit, index composites sur les offres et index sur les relations fréquemment filtrées. Les requêtes d’exemple sont dans [explain_optimisations.sql](../sql/explain_optimisations.sql).
- **Pagination** : listes limitées à 50 éléments au maximum, avec pagination SQL `LIMIT/OFFSET` et une méthode keyset sur l’identifiant de l’offre.
- **Réduction de N+1** : le DAO des commandes charge le détail avec des jointures plutôt qu’une requête séparée pour chaque élément.
- **Pool de connexions** : `ConnectionPool` réutilise les connexions au moyen d’une file bloquante dont la taille est configurable.
- **Cache** : `CatalogueService` met en cache les catégories, les fiches produit et les résultats de facettes à l’aide de `CacheTTL`. Les écritures concernées invalident les entrées.
- **Écritures par lots** : `PeuplementBase` utilise `addBatch()` et `executeBatch()` pour charger le jeu de données prévu.

### 6.2 Protocole de mesure prévu

`PeuplementBase` est prévu pour générer au minimum 50 vendeurs, 20 000 produits, 50 000 offres et 10 000 commandes. `InjecteurCharge` prend en paramètres le nombre de threads et la durée en secondes. Sa valeur par défaut est 100 threads pendant 300 secondes. Les tâches simulent 70 % de recherches à facettes, 20 % de consultations de produit et 10 % de passages de commande. Le programme mesure les durées avec `System.nanoTime()` et calcule les p95 des recherches et des consultations, ainsi que le taux d’erreur.

Le protocole demandé nécessite deux campagnes sur un environnement et un jeu de données comparables : une première avant activation des optimisations évaluées, puis une seconde après. Les plans `EXPLAIN` des requêtes critiques doivent être enregistrés et commentés. Aucun résultat de ces campagnes n’étant présent dans le dossier consulté, le tableau ci-dessous doit être renseigné à partir des sorties réellement obtenues.

| Indicateur | Cible après optimisation | Avant optimisation | Après optimisation |
|---|---:|---:|---:|
| p95 recherche à facettes | < 500 ms | À mesurer | À mesurer |
| p95 fiche produit | < 200 ms | À mesurer | À mesurer |
| Taux d’erreur | < 1 % | À mesurer | À mesurer |
| Cas de survente | 0 | À mesurer | À mesurer |

Les mesures dépendent du matériel, de la configuration MySQL, du jeu de données et de la charge réellement exécutée. Il faut noter ces paramètres avec les résultats pour rendre la comparaison interprétable.

## 7. Installation et exécution

### 7.1 Prérequis

- JDK 17 ou supérieur ;
- Maven 3.8 ou supérieur ;
- MySQL 8 pour la persistance réelle ;
- configuration d’accès à la base dans `src/main/resources/config.properties`.

### 7.2 Initialisation de la base

Depuis un client MySQL, créer le schéma puis les données de démonstration :

```sql
SOURCE sql/schema.sql;
SOURCE sql/data.sql;
```

### 7.3 Compilation, tests et lancement

À la racine du projet :

```powershell
mvn clean compile
mvn test
mvn package
mvn exec:java
```

Le JAR exécutable est produit sous `target/`. En mode hors ligne, l’interface signale le mode démo et utilise les données de démonstration en mémoire. Pour valider la persistance, il faut démarrer l’application avec une base MySQL accessible et vérifier les opérations d’écriture et de lecture.

## 8. Limites techniques et suites possibles

Les éléments ci-dessous sont des vérifications ou améliorations techniques identifiées dans le dépôt :

1. **Vérification de la recherche plein texte** : vérifier sur MySQL 8 que `MATCH ... AGAINST` fonctionne avec les données du projet et examiner le plan avec `EXPLAIN`.
2. **Campagnes de performance** : exécuter les mesures avant et après optimisation, puis consigner l’environnement, les sorties, le p95, le taux d’erreur et les plans d’exécution.
3. **Validation MySQL** : exécuter les parcours essentiels contre MySQL 8 en complément des tests en mémoire, notamment les transactions concurrentes et les contraintes SQL.
4. **Validation de bout en bout** : vérifier dans l’interface le parcours complet client, vendeur et administrateur, de la commande à la livraison.
5. **Sécurité de configuration** : conserver les secrets de base de données en dehors du dépôt et utiliser un compte MySQL limité aux opérations nécessaires.

## 9. Conclusion

Le code met en place le socle fonctionnel d’une place de marché multi-vendeurs en Java : séparation en couches, accès JDBC, rôles, gestion des stocks, commandes multi-vendeurs, paiement simulé, commissions, livraisons et interface Swing. Les tests en mémoire couvrent les règles métier principales, dont une situation de concurrence sur la dernière unité.

La compilation, les tests et l’empaquetage Maven permettent de vérifier la construction logicielle. Pour confirmer le fonctionnement de la persistance et des performances, il reste nécessaire d’exécuter l’application avec MySQL, de lancer les campagnes de charge et de consigner leurs résultats. La recherche par mot-clé doit également être alignée avec l’exigence de plein texte ou documentée comme une limite.

## Références internes au projet

- [README et commandes de lancement](../README.md)
- [Dossier de conception](conception.md)
- [Diagramme des cas d’utilisation](uml/cas_utilisation.puml)
- [Diagramme de classes](uml/diagramme_classes.puml)
- [Schéma SQL](../sql/schema.sql)
- [Jeu de données SQL](../sql/data.sql)
- [Requêtes d’analyse EXPLAIN](../sql/explain_optimisations.sql)
- [Tests des règles métier](../src/test/java/com/placemarche/service/ReglesGestionTest.java)
