package com.placemarche.dao;

import com.placemarche.modele.Categorie;
import com.placemarche.modele.Produit;

import java.util.List;
import java.util.Optional;

public interface CatalogueDao {
    List<Categorie> listerCategories();
    Categorie creerCategorie(Categorie categorie);
    Optional<Categorie> trouverCategorieParId(Long id);
    Produit creerProduit(Produit produit);
    Optional<Produit> trouverProduitParId(Long id);
    List<Produit> listerProduits(String motCle, Long categorieId, int limite, int offset);
}
