package com.bibliotech.security;

import at.favre.lib.crypto.bcrypt.BCrypt;

/**
 * Empreintes BCrypt des mots de passe. On ne stocke JAMAIS un mot de passe en clair :
 * seulement son empreinte, impossible à "décoder". Pour vérifier, BCrypt recalcule et compare.
 */
public final class PasswordHasher {

    /** Coût BCrypt : 2^12 itérations. Plus c'est haut, plus une attaque par force brute est lente. */
    private static final int COUT = 12;

    private PasswordHasher() {}

    /** Calcule l'empreinte d'un mot de passe (avec un sel aléatoire : jamais deux fois la même). */
    public static String hash(String motDePasse) {
        return BCrypt.withDefaults().hashToString(COUT, motDePasse.toCharArray());
    }

    /** Vrai si le mot de passe correspond à l'empreinte enregistrée en base. */
    public static boolean verify(String motDePasse, String empreinte) {
        if (motDePasse == null || empreinte == null) {
            return false;
        }
        return BCrypt.verifyer().verify(motDePasse.toCharArray(), empreinte).verified;
    }

    /**
     * Petit outil pour générer les empreintes des comptes de démo (à coller dans sql/schema.sql).
     * Dans Eclipse : clic droit sur cette classe > Run As > Java Application.
     */
    public static void main(String[] args) {
        String[] comptes = {"admin", "alice", "bob"};
        String motDePasseDemo = "secret";
        for (String login : comptes) {
            System.out.println(login + " (" + motDePasseDemo + ") -> " + hash(motDePasseDemo));
        }
    }
}