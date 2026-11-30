package com.bibliotech.security;

import javax.security.auth.Subject;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tokens émis après une connexion réussie, gardés EN MÉMOIRE : token → (utilisateurId, expiration).
 * Simple, mais limité à une seule instance de Tomcat (voir la question 5.1 du README).
 */
public final class TokenStore {

    public static final Duration DUREE_DE_VIE = Duration.ofHours(1);

    /** Générateur aléatoire cryptographique : un token impossible à deviner. */
    private static final SecureRandom ALEA = new SecureRandom();

    /** ConcurrentHashMap : plusieurs requêtes (threads) y accèdent en même temps. */
    private static final Map<String, Jeton> JETONS = new ConcurrentHashMap<>();

    record Jeton(Long utilisateurId, Instant expireLe) {
        boolean estExpire(Instant maintenant) {
            return !maintenant.isBefore(expireLe);
        }
    }

    private TokenStore() {}

    /** Émet un token pour l'utilisateur authentifié par JAAS. */
    public static String issue(Subject subject) {
        UserPrincipal user = subject.getPrincipals(UserPrincipal.class).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Subject sans UserPrincipal"));
        return issue(user.getUtilisateurId(), Instant.now().plus(DUREE_DE_VIE));
    }

    /** Version avec expiration choisie (utilisée par les tests, ex. token déjà expiré). */
    static String issue(Long utilisateurId, Instant expireLe) {
        byte[] octets = new byte[32];                                    // 256 bits aléatoires
        ALEA.nextBytes(octets);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
        JETONS.put(token, new Jeton(utilisateurId, expireLe));
        purgerLesExpires();
        return token;
    }

    /** L'id de l'utilisateur si le token existe et n'a pas expiré, vide sinon. */
    public static Optional<Long> valider(String token) {
        if (token == null) {
            return Optional.empty();
        }
        Jeton jeton = JETONS.get(token);
        if (jeton == null) {
            return Optional.empty();
        }
        if (jeton.estExpire(Instant.now())) {
            JETONS.remove(token);
            return Optional.empty();
        }
        return Optional.of(jeton.utilisateurId());
    }

    /** Révoque un token (déconnexion, token compromis). */
    public static void revoquer(String token) {
        if (token != null) {
            JETONS.remove(token);
        }
    }

    /** Évite que la table grossisse sans fin avec des tokens périmés. */
    private static void purgerLesExpires() {
        Instant maintenant = Instant.now();
        JETONS.values().removeIf(j -> j.estExpire(maintenant));
    }
}