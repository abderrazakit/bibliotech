package com.bibliotech.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bibliotech.model.Livre;
import com.bibliotech.support.BaseDeTestH2;
import jakarta.persistence.EntityManager;
import jakarta.persistence.OptimisticLockException;
import org.junit.jupiter.api.Test;

/**
 * Exercice 6, question 6.2 : la "mise à jour perdue" (lost update), et comment @Version l'empêche.
 * T1 et T2 lisent le même livre (5 disponibles), chacune retire 1 exemplaire.
 * Sans @Version : les deux écrivent 4 → un exemplaire "disparaît" (on devrait avoir 3).
 * Avec @Version : T2 est refusée (OptimisticLockException) au lieu d'écraser T1.
 */
class VersionOptimisteH2Test extends BaseDeTestH2 {

    @Test
    void la_seconde_transaction_est_refusee_au_lieu_d_ecraser_la_premiere() {
        Long id = creerLivre("Clean Code", "Martin", 5).getId();

        EntityManager em1 = JpaUtil.newEntityManager();
        EntityManager em2 = JpaUtil.newEntityManager();
        try {
            em1.getTransaction().begin();
            em2.getTransaction().begin();

            // T1 et T2 lisent le même livre : 5 disponibles, version 0
            Livre vuParT1 = em1.find(Livre.class, id);
            Livre vuParT2 = em2.find(Livre.class, id);
            assertThat(vuParT1.getVersion()).isEqualTo(vuParT2.getVersion());

            // T1 retire un exemplaire et valide : 4 disponibles, version 1
            vuParT1.setExemplairesDisponibles(vuParT1.getExemplairesDisponibles() - 1);
            em1.getTransaction().commit();

            // T2 retire un exemplaire à partir de SA lecture (5) → voudrait écrire 4
            vuParT2.setExemplairesDisponibles(vuParT2.getExemplairesDisponibles() - 1);
            // UPDATE ... WHERE id=? AND version=0 → 0 ligne touchée → refus
            assertThatThrownBy(() -> em2.getTransaction().commit())
                    .satisfies(e -> assertThat(contientOptimisticLock(e)).isTrue());
        } finally {
            if (em2.getTransaction().isActive()) {
                em2.getTransaction().rollback();
            }
            em1.close();
            em2.close();
        }

        Livre apres = livreRepository.findById(id).orElseThrow();
        assertThat(apres.getExemplairesDisponibles()).isEqualTo(4);   // seule T1 a été appliquée
        assertThat(apres.getVersion()).isEqualTo(1L);                 // une seule mise à jour réussie
    }

    private static boolean contientOptimisticLock(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof OptimisticLockException) {
                return true;
            }
        }
        return false;
    }
}