# Place de marché multi-vendeurs (Java Swing · JDBC · MySQL 8 · Maven)

Projet complet de développement en binôme — ISEP Amadou Trawaré (Diamniadio).

Couvre l'intégralité des **jalons J1 à J4** :
- **Conception UML & SQL** : cas d'utilisation, diagramme de classes, modèle relationnel, `sql/schema.sql`, `sql/data.sql`
- **Modules A à H** : comptes/boutiques, catalogue multi-vendeurs, recherche à facettes (`EF-09`..`EF-12`), stocks historisés et alertes (`EF-13`..`EF-15`), panier & commandes multi-vendeurs (`EF-16`..`EF-19`), paiement mode test & commissions (`EF-20`..`EF-24`), expéditions/suivi/avis (`EF-25`..`EF-28`), interface Swing & aperçu avant impression PDF (`EF-29`..`EF-33`)
- **Performance & qualité** : pool de connexions manuel (`BlockingQueue<Connection>`), cache TTL (`ConcurrentHashMap`), pagination SQL `LIMIT/OFFSET` + curseur keyset, peuplement `executeBatch()`, injecteur de charge multi-thread (`System.nanoTime()`, p95), tests JUnit 5 couvrant `RG-01` à `RG-15`.

---

## 1. Prérequis

- **Java JDK 17+**
- **Maven 3.8+**
- **MySQL 8** *(optionnel en démonstration : l'application propose un mode démonstration en mémoire si MySQL n'est pas joignable)*

---

## 2. Base de données MySQL

```sql
SOURCE sql/schema.sql;
SOURCE sql/data.sql;
```

Paramétrage dans `src/main/resources/config.properties` (ou fichier `config.properties` externe à côté du JAR) :
```properties
db.url=jdbc:mysql://localhost:3306/place_marche?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&characterEncoding=UTF-8
db.user=root
db.password=
db.pool.size=10
```

---

## 3. Commandes Maven & Lancement

```bash
mvn clean compile
mvn test
mvn package
mvn exec:java
```

Lancement via le JAR exécutable :
```bash
java -jar target/place-marche-desktop-1.0.0-SNAPSHOT.jar
```

Peuplement massif et campagne de charge (Section 7, avec MySQL actif) :
```bash
java -cp target/place-marche-desktop-1.0.0-SNAPSHOT.jar com.placemarche.perf.PeuplementBase
java -cp target/place-marche-desktop-1.0.0-SNAPSHOT.jar com.placemarche.perf.InjecteurCharge 100 300
```

---

## 4. Comptes de démonstration (Mode démo intégré)

Mot de passe commun : `Passer123!`
- **Client** : `client@placemarche.sn`
- **Vendeur 1** : `vendeur1@placemarche.sn` (Dakar Tech Store)
- **Vendeur 2** : `vendeur2@placemarche.sn` (Artisanat Teranga)
- **Administrateur** : `admin@placemarche.sn`
