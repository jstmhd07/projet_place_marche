-- ============================================================================
-- Analyse EXPLAIN des requêtes critiques (Section 7)
-- ============================================================================
USE place_marche;

-- 1. Recherche à facettes avec filtres indexés (idx_offre_filtres)
EXPLAIN
SELECT o.id, p.nom, o.prix, o.etat
FROM offre o
JOIN produit p ON o.produit_id = p.id
JOIN boutique b ON o.boutique_id = b.id
WHERE o.active = TRUE
  AND b.statut = 'VALIDEE'
  AND o.etat = 'NEUF'
  AND o.prix BETWEEN 5000 AND 100000
ORDER BY o.prix ASC
LIMIT 20 OFFSET 0;

-- 2. Recherche plein texte utilisant l'index FULLTEXT idx_produit_fulltext
EXPLAIN
SELECT p.id, p.nom, p.marque
FROM produit p
WHERE MATCH(p.nom, p.description) AGAINST('Ordinateur' IN NATURAL LANGUAGE MODE)
LIMIT 20;

-- 3. Comparaison pagination LIMIT/OFFSET vs pagination par curseur (keyset)
EXPLAIN
SELECT o.id, o.prix
FROM offre o
JOIN boutique b ON o.boutique_id = b.id
WHERE o.active = TRUE AND b.statut = 'VALIDEE'
ORDER BY o.id ASC
LIMIT 50 OFFSET 40000;

EXPLAIN
SELECT o.id, o.prix
FROM offre o
JOIN boutique b ON o.boutique_id = b.id
WHERE o.active = TRUE AND b.statut = 'VALIDEE' AND o.id > 40000
ORDER BY o.id ASC
LIMIT 50;
