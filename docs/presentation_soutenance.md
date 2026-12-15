# Plan de Soutenance (15 min présentation + 10 min démonstration)

## Support de présentation (12 diapositives)
1. **Titre & contexte** : Place de marché multi-vendeurs (Java 17, Swing, JDBC, MySQL 8, Maven).
2. **Problématique & objectifs** : offrir une vitrine mutualisée et gérer l'achat multi-vendeurs en paiement unique.
3. **Acteurs et cas d'utilisation** : 6 acteurs, 18 cas (`docs/uml/cas_utilisation.puml`).
4. **Architecture en 5 couches** : `modele`, `dao`, `service`, `ui`, `util` sans framework.
5. **Modèle de données** : diagramme de classes (`docs/uml/diagramme_classes.puml`) et schéma relationnel (`sql/schema.sql`).
6. **Règles critiques** : découpage multi-vendeurs (`EF-17`), commissions `BigDecimal` (`RG-08`/`RG-09`), cycle de vie sous-commandes (`RG-13`).
7. **Concurrence et transactions** : verrouillage optimiste (`RG-07`) et `setAutoCommit(false)` / `commit` / `rollback`.
8. **Sécurité** : PBKDF2 avec sel (`RG-15`), `PreparedStatement`, vérification des rôles dans `service`.
9. **Interface & impression** : recherche à facettes (`EF-30`) et aperçu avant impression (`java.awt.print`, `EF-32`).
10. **Tests automatisés** : 11 tests JUnit 5 couvrant `RG-01` à `RG-15` + rapport JaCoCo.
11. **Performances & optimisations** : pool `BlockingQueue`, cache TTL `ConcurrentHashMap`, pagination keyset, index `EXPLAIN`, peuplement batch et injecteur 100 threads.
12. **Bilan & perspectives** : difficultés rencontrées, répartition du travail et évolutions possibles.

---

## Script de démonstration live (10 minutes)
1. **Lancement** : `java -jar target/place-marche-desktop-1.0.0-SNAPSHOT.jar`
2. **Visiteur** : recherche par mot-clé/catégorie/prix et observation des comptages de facettes.
3. **Vendeur** (`vendeur1@placemarche.sn` / `Passer123!`) : consultation du tableau de bord, création/activation d'une offre.
4. **Admin** (`admin@placemarche.sn` / `Passer123!`) : validation/modération des boutiques et visualisation des commissions perçues.
5. **Client** (`client@placemarche.sn` / `Passer123!`) : ajout au panier d'articles de 2 vendeurs, validation de commande (découpage en 2 sous-commandes), paiement mode test, aperçu de la facture PDF.
6. **Expédition & avis** : expédition côté vendeur, bon de préparation / étiquette, simulation de livraison, suivi et avis côté client, relevé vendeur imprimable.
