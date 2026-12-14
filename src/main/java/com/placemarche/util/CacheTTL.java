package com.placemarche.util;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Cache en mémoire avec durée de vie (TTL) basé sur ConcurrentHashMap (Section 7).
 */
public class CacheTTL<K, V> {
    private static class Entree<V> {
        final V valeur;
        final long expirationMs;

        Entree(V valeur, long expirationMs) {
            this.valeur = valeur;
            this.expirationMs = expirationMs;
        }

        boolean estExpiree() {
            return System.currentTimeMillis() > expirationMs;
        }
    }

    private final Map<K, Entree<V>> stockage = new ConcurrentHashMap<>();
    private final long dureeVieMs;

    public CacheTTL(long dureeVieMs) {
        this.dureeVieMs = dureeVieMs;
    }

    public V obtenirOuCalculer(K cle, Supplier<V> fournisseur) {
        Entree<V> entree = stockage.get(cle);
        if (entree != null && !entree.estExpiree()) {
            return entree.valeur;
        }
        V valeur = fournisseur.get();
        stockage.put(cle, new Entree<>(valeur, System.currentTimeMillis() + dureeVieMs));
        return valeur;
    }

    public Optional<V> obtenir(K cle) {
        Entree<V> entree = stockage.get(cle);
        if (entree == null || entree.estExpiree()) {
            stockage.remove(cle);
            return Optional.empty();
        }
        return Optional.ofNullable(entree.valeur);
    }

    public void invalider(K cle) {
        stockage.remove(cle);
    }

    public void invaliderTout() {
        stockage.clear();
    }
}
