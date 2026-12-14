-- ============================================================================
-- Script de création de la base de données MySQL 8
-- Projet : Place de marché multi-vendeurs (ISEP Amadou Trawaré)
-- ============================================================================

CREATE DATABASE IF NOT EXISTS place_marche
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE place_marche;

-- ----------------------------------------------------------------------------
-- Module A : Comptes, adresses et boutiques vendeurs
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS utilisateur (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    nom VARCHAR(120) NOT NULL,
    email VARCHAR(180) NOT NULL UNIQUE,
    mot_de_passe_hash VARCHAR(255) NOT NULL,
    telephone VARCHAR(30),
    role ENUM('CLIENT', 'VENDEUR', 'ADMIN') NOT NULL DEFAULT 'CLIENT',
    date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS adresse (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    utilisateur_id BIGINT NOT NULL,
    libelle VARCHAR(80) NOT NULL,
    rue VARCHAR(255) NOT NULL,
    ville VARCHAR(100) NOT NULL,
    pays VARCHAR(100) NOT NULL DEFAULT 'Sénégal',
    est_par_defaut BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_adresse_utilisateur FOREIGN KEY (utilisateur_id)
        REFERENCES utilisateur(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS boutique (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    vendeur_id BIGINT NOT NULL UNIQUE,
    nom VARCHAR(150) NOT NULL,
    description TEXT,
    coordonnees_reversement VARCHAR(255) NOT NULL,
    taux_commission DECIMAL(5,4) NULL,
    statut ENUM('EN_ATTENTE', 'VALIDEE', 'SUSPENDUE') NOT NULL DEFAULT 'EN_ATTENTE',
    date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_boutique_vendeur FOREIGN KEY (vendeur_id)
        REFERENCES utilisateur(id) ON DELETE RESTRICT
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- Module B & C : Catégories, produits et offres multi-vendeurs
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS categorie (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    parent_id BIGINT NULL,
    nom VARCHAR(120) NOT NULL,
    taux_commission DECIMAL(5,4) NULL,
    CONSTRAINT fk_categorie_parent FOREIGN KEY (parent_id)
        REFERENCES categorie(id) ON DELETE SET NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS produit (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    categorie_id BIGINT NOT NULL,
    nom VARCHAR(200) NOT NULL,
    description TEXT,
    marque VARCHAR(100),
    attributs_json JSON NULL,
    date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_produit_categorie FOREIGN KEY (categorie_id)
        REFERENCES categorie(id) ON DELETE RESTRICT,
    INDEX idx_produit_categorie (categorie_id),
    INDEX idx_produit_marque (marque),
    FULLTEXT INDEX idx_produit_fulltext (nom, description)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS offre (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    produit_id BIGINT NOT NULL,
    boutique_id BIGINT NOT NULL,
    prix DECIMAL(12,2) NOT NULL,
    etat ENUM('NEUF', 'OCCASION') NOT NULL DEFAULT 'NEUF',
    stock_physique INT NOT NULL DEFAULT 0,
    stock_reserve INT NOT NULL DEFAULT 0,
    seuil_alerte INT NOT NULL DEFAULT 5,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    version INT NOT NULL DEFAULT 0,
    date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_offre_produit FOREIGN KEY (produit_id)
        REFERENCES produit(id) ON DELETE CASCADE,
    CONSTRAINT fk_offre_boutique FOREIGN KEY (boutique_id)
        REFERENCES boutique(id) ON DELETE CASCADE,
    -- RG-02 : une seule offre par vendeur, par produit et par état
    CONSTRAINT uq_offre_boutique_produit_etat UNIQUE (boutique_id, produit_id, etat),
    -- RG-03 : le stock physique et disponible ne peuvent être négatifs
    CONSTRAINT chk_stock_valide CHECK (stock_physique >= 0 AND stock_reserve >= 0 AND stock_physique >= stock_reserve),
    CONSTRAINT chk_prix_positif CHECK (prix > 0),
    INDEX idx_offre_filtres (active, etat, prix),
    INDEX idx_offre_boutique (boutique_id, active),
    INDEX idx_offre_produit (produit_id, active)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- Module D : Historique des mouvements de stock
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS mouvement_stock (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    offre_id BIGINT NOT NULL,
    type_mouvement ENUM('ENTREE', 'SORTIE', 'RESERVATION', 'LIBERATION', 'AJUSTEMENT') NOT NULL,
    quantite INT NOT NULL,
    motif VARCHAR(255),
    date_mouvement DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_mvt_offre FOREIGN KEY (offre_id)
        REFERENCES offre(id) ON DELETE CASCADE,
    INDEX idx_mvt_offre_date (offre_id, date_mouvement)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- Module E : Panier, commandes et sous-commandes par vendeur
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS panier_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    client_id BIGINT NOT NULL,
    offre_id BIGINT NOT NULL,
    quantite INT NOT NULL,
    date_ajout DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_panier_client FOREIGN KEY (client_id)
        REFERENCES utilisateur(id) ON DELETE CASCADE,
    CONSTRAINT fk_panier_offre FOREIGN KEY (offre_id)
        REFERENCES offre(id) ON DELETE CASCADE,
    CONSTRAINT uq_panier_client_offre UNIQUE (client_id, offre_id),
    CONSTRAINT chk_panier_qte CHECK (quantite > 0)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS commande (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    client_id BIGINT NOT NULL,
    adresse_livraison_id BIGINT NOT NULL,
    reference VARCHAR(40) NOT NULL UNIQUE,
    montant_total DECIMAL(12,2) NOT NULL,
    statut ENUM('EN_ATTENTE', 'PAYEE', 'EXPIREE', 'ANNULEE', 'EN_PREPARATION', 'EXPEDIEE', 'LIVREE') NOT NULL DEFAULT 'EN_ATTENTE',
    date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_expiration DATETIME NOT NULL,
    CONSTRAINT fk_commande_client FOREIGN KEY (client_id)
        REFERENCES utilisateur(id) ON DELETE RESTRICT,
    CONSTRAINT fk_commande_adresse FOREIGN KEY (adresse_livraison_id)
        REFERENCES adresse(id) ON DELETE RESTRICT,
    INDEX idx_commande_client_date (client_id, date_creation),
    INDEX idx_commande_statut_exp (statut, date_expiration)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS sous_commande (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    commande_id BIGINT NOT NULL,
    boutique_id BIGINT NOT NULL,
    numero VARCHAR(45) NOT NULL UNIQUE,
    sous_total DECIMAL(12,2) NOT NULL,
    total_commission DECIMAL(12,2) NOT NULL,
    net_vendeur DECIMAL(12,2) NOT NULL,
    statut ENUM('EN_ATTENTE', 'PAYEE', 'EN_PREPARATION', 'EXPEDIEE', 'LIVREE', 'ANNULEE') NOT NULL DEFAULT 'EN_ATTENTE',
    date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_sc_commande FOREIGN KEY (commande_id)
        REFERENCES commande(id) ON DELETE CASCADE,
    CONSTRAINT fk_sc_boutique FOREIGN KEY (boutique_id)
        REFERENCES boutique(id) ON DELETE RESTRICT,
    INDEX idx_sc_boutique_statut (boutique_id, statut)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS ligne_commande (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sous_commande_id BIGINT NOT NULL,
    offre_id BIGINT NOT NULL,
    quantite INT NOT NULL,
    prix_unitaire_fige DECIMAL(12,2) NOT NULL,
    taux_commission_applique DECIMAL(5,4) NOT NULL,
    montant_commission DECIMAL(12,2) NOT NULL,
    montant_net_vendeur DECIMAL(12,2) NOT NULL,
    CONSTRAINT fk_lc_sc FOREIGN KEY (sous_commande_id)
        REFERENCES sous_commande(id) ON DELETE CASCADE,
    CONSTRAINT fk_lc_offre FOREIGN KEY (offre_id)
        REFERENCES offre(id) ON DELETE RESTRICT
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- Module F : Paiements
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS paiement (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    commande_id BIGINT NOT NULL,
    reference_transaction VARCHAR(120) NOT NULL UNIQUE,
    fournisseur VARCHAR(60) NOT NULL,
    montant DECIMAL(12,2) NOT NULL,
    statut ENUM('EN_ATTENTE', 'SUCCES', 'ECHEC', 'REMBOURSE') NOT NULL,
    date_paiement DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_paiement_commande FOREIGN KEY (commande_id)
        REFERENCES commande(id) ON DELETE RESTRICT
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- Module G : Expéditions, suivi et avis
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS expedition (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sous_commande_id BIGINT NOT NULL UNIQUE,
    transporteur VARCHAR(80) NOT NULL,
    numero_suivi VARCHAR(100) NOT NULL UNIQUE,
    statut_actuel ENUM('PREPAREE', 'EXPEDIEE', 'EN_TRANSIT', 'LIVREE', 'ECHEC') NOT NULL DEFAULT 'PREPAREE',
    date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_expedition_sc FOREIGN KEY (sous_commande_id)
        REFERENCES sous_commande(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS evenement_suivi (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    expedition_id BIGINT NOT NULL,
    statut ENUM('PREPAREE', 'EXPEDIEE', 'EN_TRANSIT', 'LIVREE', 'ECHEC') NOT NULL,
    lieu VARCHAR(120),
    commentaire VARCHAR(255),
    date_evenement DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_suivi_expedition FOREIGN KEY (expedition_id)
        REFERENCES expedition(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS avis (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    client_id BIGINT NOT NULL,
    offre_id BIGINT NOT NULL,
    ligne_commande_id BIGINT NOT NULL UNIQUE,
    note TINYINT NOT NULL,
    commentaire TEXT,
    date_avis DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_avis_client FOREIGN KEY (client_id)
        REFERENCES utilisateur(id) ON DELETE CASCADE,
    CONSTRAINT fk_avis_offre FOREIGN KEY (offre_id)
        REFERENCES offre(id) ON DELETE CASCADE,
    CONSTRAINT fk_avis_ligne FOREIGN KEY (ligne_commande_id)
        REFERENCES ligne_commande(id) ON DELETE CASCADE,
    CONSTRAINT chk_note_valide CHECK (note BETWEEN 1 AND 5)
) ENGINE=InnoDB;
