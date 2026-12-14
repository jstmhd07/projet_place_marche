package com.placemarche.util;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;

/**
 * Hachage sécurisé des mots de passe avec sel aléatoire via PBKDF2 (RG-15).
 */
public final class PasswordHasher {
    private static final String ALGORITHME = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 65536;
    private static final int LONGUEUR_CLE = 256;
    private static final int TAILLE_SEL = 16;

    private PasswordHasher() {}

    public static String hash(String motDePasse) {
        if (motDePasse == null || motDePasse.isBlank()) {
            throw new IllegalArgumentException("Le mot de passe ne peut pas être vide.");
        }
        byte[] sel = new byte[TAILLE_SEL];
        new SecureRandom().nextBytes(sel);
        byte[] derive = pbkdf2(motDePasse.toCharArray(), sel);
        return Base64.getEncoder().encodeToString(sel) + ":" + Base64.getEncoder().encodeToString(derive);
    }

    public static boolean verifier(String motDePasse, String hashStocke) {
        if (motDePasse == null || hashStocke == null || !hashStocke.contains(":")) {
            return false;
        }
        String[] parts = hashStocke.split(":", 2);
        byte[] sel = Base64.getDecoder().decode(parts[0]);
        byte[] attendu = Base64.getDecoder().decode(parts[1]);
        byte[] calcule = pbkdf2(motDePasse.toCharArray(), sel);
        return MessageDigest.isEqual(attendu, calcule);
    }

    private static byte[] pbkdf2(char[] motDePasse, byte[] sel) {
        try {
            PBEKeySpec spec = new PBEKeySpec(motDePasse, sel, ITERATIONS, LONGUEUR_CLE);
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHME);
            return factory.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("Erreur de hachage PBKDF2", e);
        }
    }
}
