-- ============================================================================
-- Jeu de données initiales (à exécuter après schema.sql)
-- Mot de passe en clair des comptes de démonstration : Passer123!
-- ============================================================================

USE place_marche;

INSERT INTO utilisateur (id, nom, email, mot_de_passe_hash, telephone, role) VALUES
(1, 'Administrateur ISEP', 'admin@placemarche.sn', 'TnIHE4G0SGRLaSg6kmnQ4g==:Vl00hxubyGi1+axEcsBsaT3lddgLpPicpr8JBBqekhY=', '770000001', 'ADMIN'),
(2, 'Awa Diop', 'client@placemarche.sn', 'TnIHE4G0SGRLaSg6kmnQ4g==:Vl00hxubyGi1+axEcsBsaT3lddgLpPicpr8JBBqekhY=', '770000002', 'CLIENT'),
(3, 'Moussa Ndiaye', 'vendeur1@placemarche.sn', 'TnIHE4G0SGRLaSg6kmnQ4g==:Vl00hxubyGi1+axEcsBsaT3lddgLpPicpr8JBBqekhY=', '770000003', 'VENDEUR'),
(4, 'Fatou Sarr', 'vendeur2@placemarche.sn', 'TnIHE4G0SGRLaSg6kmnQ4g==:Vl00hxubyGi1+axEcsBsaT3lddgLpPicpr8JBBqekhY=', '770000004', 'VENDEUR');

INSERT INTO adresse (utilisateur_id, libelle, rue, ville, pays, est_par_defaut) VALUES
(2, 'Domicile', 'Cité Keur Gorgui, Lot 14', 'Dakar', 'Sénégal', TRUE);

INSERT INTO boutique (id, vendeur_id, nom, description, coordonnees_reversement, taux_commission, statut) VALUES
(1, 3, 'Dakar Tech Store', 'Matériel informatique et accessoires', 'OM-770000003', 0.0800, 'VALIDEE'),
(2, 4, 'Artisanat Teranga', 'Mode locale et accessoires artisanaux', 'WAVE-770000004', NULL, 'VALIDEE');

INSERT INTO categorie (id, parent_id, nom, taux_commission) VALUES
(1, NULL, 'Informatique', 0.0900),
(2, NULL, 'Mode & Artisanat', 0.1200),
(3, 1, 'Périphériques', NULL);

INSERT INTO produit (id, categorie_id, nom, description, marque, attributs_json) VALUES
(1, 1, 'Ordinateur Portable Pro 15', '16 Go RAM, SSD 512 Go, écran Full HD', 'Lenovo', '{"couleur":"Gris","ram":"16Go"}'),
(2, 3, 'Casque Sans Fil ANC', 'Réduction active de bruit, autonomie 30h', 'Sony', '{"couleur":"Noir"}'),
(3, 2, 'Sac en cuir tressé', 'Fait main par des artisans locaux', 'Teranga', '{"matiere":"Cuir"}');

INSERT INTO offre (produit_id, boutique_id, prix, etat, stock_physique, stock_reserve, seuil_alerte, active) VALUES
(1, 1, 385000.00, 'NEUF', 8, 0, 2, TRUE),
(2, 1, 65000.00, 'NEUF', 15, 0, 3, TRUE),
(3, 2, 24500.00, 'NEUF', 10, 0, 2, TRUE);
