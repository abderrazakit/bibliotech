package com.bibliotech.repository;

import com.bibliotech.model.Utilisateur;
import com.bibliotech.persistence.JpaUtil;
import com.bibliotech.persistence.Tx;

import java.util.Optional;

/** Accès aux comptes. Utilisé par les LoginModule JAAS (étapes 5 et 6). */
public class UtilisateurRepository {

    /** Le compte avec ce login, son étudiant (s'il en a un) et ses rôles. */
    public Optional<Utilisateur> findByLogin(String login) {
        try (var em = JpaUtil.newEntityManager()) {
            return em.createQuery("""
                    SELECT u FROM Utilisateur u
                      LEFT JOIN FETCH u.etudiant
                     WHERE u.login = :login
                    """, Utilisateur.class)
                     .setParameter("login", login)
                     .getResultStream()
                     .findFirst();
        }
    }

    /** Le compte avec cet id (utilisé pour recharger l'utilisateur à partir d'un token). */
    public Optional<Utilisateur> findById(Long id) {
        try (var em = JpaUtil.newEntityManager()) {
            return em.createQuery("""
                    SELECT u FROM Utilisateur u
                      LEFT JOIN FETCH u.etudiant
                     WHERE u.id = :id
                    """, Utilisateur.class)
                     .setParameter("id", id)
                     .getResultStream()
                     .findFirst();
        }
    }

    public Utilisateur save(Utilisateur utilisateur) {
        return Tx.inTransaction(em -> {
            if (utilisateur.getId() == null) {
                em.persist(utilisateur);
                return utilisateur;
            }
            return em.merge(utilisateur);
        });
    }
}