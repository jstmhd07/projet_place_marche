package com.placemarche.dao;

import com.placemarche.modele.Boutique;
import com.placemarche.modele.StatutBoutique;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public interface BoutiqueDao {
    Boutique creer(Boutique boutique);
    Optional<Boutique> trouverParId(Long id);
    Optional<Boutique> trouverParVendeurId(Long vendeurId);
    List<Boutique> listerToutes(int limite, int offset);
    void mettreAJourStatut(Connection conn, Long boutiqueId, StatutBoutique statut);
}
