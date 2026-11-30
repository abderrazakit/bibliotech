package com.bibliotech.service;

import com.bibliotech.persistence.JpaUtil;
import jakarta.persistence.EntityManager;
import org.hibernate.Session;

import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Vérifie que la base de données répond (utilisé par GET /api/health).
 * Portable : aucune requête SQL propre à un SGBD, on interroge le pilote JDBC
 * (fonctionne avec PostgreSQL en production et H2 dans les tests).
 */
public class SanteService {

    private static final Logger LOG = Logger.getLogger(SanteService.class.getName());

    /** Délai maximum (secondes) pour que la base réponde. */
    private static final int DELAI_SECONDES = 2;

    /**
     * Résultat du contrôle.
     * @param ok       vrai si la base répond
     * @param database nom du SGBD ("PostgreSQL", "H2"...), sans version (endpoint public)
     */
    public record Etat(boolean ok, String database) {}

    public Etat verifier() {
        EntityManager em = null;
        try {
            em = JpaUtil.newEntityManager();
            String nom = em.unwrap(Session.class).doReturningWork(connexion -> {
                if (!connexion.isValid(DELAI_SECONDES)) {
                    throw new SQLException("La base ne répond pas en " + DELAI_SECONDES + " s.");
                }
                return connexion.getMetaData().getDatabaseProductName();
            });
            return new Etat(true, nom);
        } catch (RuntimeException e) {
            // Le détail va dans les logs du serveur, jamais dans la réponse HTTP
            LOG.log(Level.WARNING, "Health check : base de données injoignable", e);
            return new Etat(false, null);
        } finally {
            if (em != null && em.isOpen()) {
                em.close();
            }
        }
    }
}