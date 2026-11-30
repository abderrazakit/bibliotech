package com.bibliotech.service;

import com.bibliotech.model.AccesRefuseException;
import com.bibliotech.model.Emprunt;
import com.bibliotech.model.Etudiant;
import com.bibliotech.model.Livre;
import com.bibliotech.model.LivreIndisponibleException;
import com.bibliotech.model.PenaliteCalculator;
import com.bibliotech.model.RessourceIntrouvableException;
import com.bibliotech.persistence.Tx;
import com.bibliotech.repository.EmpruntRepository;
import com.bibliotech.security.UtilisateurCourant;
import jakarta.persistence.LockModeType;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Opérations métier sur les emprunts : c'est ICI que s'ouvrent les transactions,
 * et ICI que l'on vérifie "qui a le droit de faire quoi" sur un emprunt.
 */
public class EmpruntService {

    private final EmpruntRepository empruntRepository;

    /** Bonus 1 du TP1 : pause entre la vérification et la mise à jour (0 en production, réglée par les tests). */
    int pauseApresVerificationMs = 0;

    public EmpruntService() {
        this(new EmpruntRepository());
    }

    public EmpruntService(EmpruntRepository empruntRepository) {
        this.empruntRepository = empruntRepository;
    }

    // ===================== Lecture =====================

    /** ADMIN : tous les emprunts. USER : seulement les siens. */
    public List<Emprunt> listerPour(UtilisateurCourant courant) {
        if (courant.admin()) {
            return empruntRepository.findAll();
        }
        if (courant.etudiantId() == null) {
            return List.of();
        }
        return empruntRepository.findPourEtudiant(courant.etudiantId());
    }

    /** Un emprunt, visible seulement par son propriétaire ou un ADMIN. */
    public Optional<Emprunt> chercher(Long id, UtilisateurCourant courant) {
        Optional<Emprunt> emprunt = empruntRepository.findByIdAvecDetails(id);
        emprunt.ifPresent(e -> {
            if (!courant.peutAgirPour(e.getEtudiant().getId())) {
                throw new AccesRefuseException("Cet emprunt appartient à un autre étudiant.");
            }
        });
        return emprunt;
    }

    /** Tous les emprunts, sans contrôle (usage interne et tests). */
    public List<Emprunt> listerTous() {
        return empruntRepository.findAll();
    }

    public List<Emprunt> listerEnCours() {
        return empruntRepository.findEnCours();
    }

    public List<Emprunt> listerEnRetard() {
        return empruntRepository.findEnRetard();
    }

    /** Pénalité d'un emprunt : on réutilise le PenaliteCalculator du TP 1. */
    public double penalite(Emprunt emprunt) {
        return PenaliteCalculator.calculerPenalite(emprunt.statutMetier());
    }

    // ===================== Écriture (transactions + autorisation) =====================

    /**
     * Enregistre un emprunt.
     * Règle : un USER n'emprunte QUE pour lui-même ; un ADMIN pour n'importe qui.
     * Ensuite, dans UNE transaction : verrou sur le livre, vérification du stock, décrément, création.
     */
    public Long enregistrerEmprunt(Long livreId, Long etudiantId, int dureeJours, UtilisateurCourant courant) {
        if (!courant.peutAgirPour(etudiantId)) {
            throw new AccesRefuseException("Vous ne pouvez emprunter que pour vous-même.");
        }
        if (dureeJours <= 0) {
            throw new IllegalArgumentException("La durée d'emprunt doit être positive.");
        }
        return Tx.inTransaction(em -> {
            // PESSIMISTIC_WRITE = SELECT ... FOR UPDATE : un 2e emprunt simultané du même livre attend
            Livre livre = em.find(Livre.class, livreId, LockModeType.PESSIMISTIC_WRITE);
            Etudiant etudiant = em.find(Etudiant.class, etudiantId);

            if (livre == null) {
                throw new RessourceIntrouvableException("Livre introuvable : id=" + livreId);
            }
            if (etudiant == null) {
                throw new RessourceIntrouvableException("Étudiant introuvable : id=" + etudiantId);
            }
            if (livre.getExemplairesDisponibles() <= 0) {
                throw new LivreIndisponibleException(livreId);                        // → 409
            }
            pauseDeTest();

            livre.setExemplairesDisponibles(livre.getExemplairesDisponibles() - 1);   // → UPDATE livre

            LocalDate aujourdhui = LocalDate.now();
            Emprunt emprunt = new Emprunt(livre, etudiant, aujourdhui, aujourdhui.plusDays(dureeJours));
            Validateur.valider(emprunt);
            em.persist(emprunt);                                                      // → INSERT emprunt
            em.flush();
            return emprunt.getId();
        });
    }

    /**
     * Enregistre le retour d'un livre et renvoie l'emprunt mis à jour.
     * Règles : un USER ne rend QUE ses emprunts ; un emprunt déjà rendu → 409.
     * Le livre est protégé par @Version : deux retours simultanés du même livre → 409
     * au lieu d'un stock faux (voir question 6.2).
     */
    public Emprunt enregistrerRetour(Long empruntId, UtilisateurCourant courant) {
        Tx.inTransaction(em -> {
            Emprunt emprunt = em.find(Emprunt.class, empruntId, LockModeType.PESSIMISTIC_WRITE);
            if (emprunt == null) {
                throw new RessourceIntrouvableException("Emprunt introuvable : id=" + empruntId);
            }
            if (!courant.peutAgirPour(emprunt.getEtudiant().getId())) {
                throw new AccesRefuseException("Vous ne pouvez rendre que vos propres emprunts.");
            }
            if (emprunt.getDateRetourEffective() != null) {
                throw new IllegalStateException("Ce livre a déjà été rendu.");        // → 409
            }
            emprunt.setDateRetourEffective(LocalDate.now());
            emprunt.setStatut(Emprunt.Statut.RENDU);

            Livre livre = emprunt.getLivre();      // chargement LAZY : OK, on est dans la transaction
            livre.setExemplairesDisponibles(livre.getExemplairesDisponibles() + 1);
        });
        // Relecture APRÈS le commit, avec livre et étudiant chargés, pour l'API
        return empruntRepository.findByIdAvecDetails(empruntId).orElseThrow();
    }

    private void pauseDeTest() {
        if (pauseApresVerificationMs > 0) {
            try {
                Thread.sleep(pauseApresVerificationMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}