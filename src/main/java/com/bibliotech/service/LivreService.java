package com.bibliotech.service;

import com.bibliotech.model.AccesRefuseException;
import com.bibliotech.model.Livre;
import com.bibliotech.model.LivreAvecEmprunts;
import com.bibliotech.model.RessourceIntrouvableException;
import com.bibliotech.persistence.Tx;
import com.bibliotech.repository.EmpruntRepository;
import com.bibliotech.repository.LivreRepository;
import com.bibliotech.security.UtilisateurCourant;

import java.util.List;
import java.util.Optional;

/** Règles métier sur les livres. Les ressources REST ne parlent qu'à ce service. */
public class LivreService {

    /** Taille de page maximale autorisée (protège la base contre size=1000000). */
    public static final int TAILLE_PAGE_MAX = 100;

    private final LivreRepository livreRepository;
    private final EmpruntRepository empruntRepository;

    public LivreService() {
        this(new LivreRepository(), new EmpruntRepository());
    }

    /** Constructeur utilisé par les tests (on y passe des mocks Mockito). */
    public LivreService(LivreRepository livreRepository, EmpruntRepository empruntRepository) {
        this.livreRepository = livreRepository;
        this.empruntRepository = empruntRepository;
    }

    // ===================== Lecture (tout utilisateur connecté) =====================

    public List<Livre> lister() {
        return livreRepository.findAll();
    }

    /** Une page du catalogue. */
    public List<Livre> lister(int page, int size) {
        return livreRepository.findAll(pageValide(page), tailleValide(size));
    }

    public List<Livre> rechercher(String motCle) {
        if (motCle == null || motCle.isBlank()) {
            return lister();
        }
        return livreRepository.rechercher(motCle.strip());
    }

    /** Une page de résultats de recherche (titre ou auteur). */
    public List<Livre> rechercher(String motCle, int page, int size) {
        if (motCle == null || motCle.isBlank()) {
            return lister(page, size);
        }
        return livreRepository.rechercher(motCle.strip(), pageValide(page), tailleValide(size));
    }

    /** TP2 exercice 7.2 : catalogue + nombre d'emprunts en cours de chaque livre, en 1 seule requête. */
    public List<LivreAvecEmprunts> listerAvecEmpruntsEnCours(String motCle) {
        return livreRepository.findAllAvecEmpruntsEnCours(motCle);
    }

    public Optional<Livre> chercher(Long id) {
        return livreRepository.findById(id);
    }

    /** TP2 exercice 7.1 : livre avec ses emprunts déjà chargés (JOIN FETCH). */
    public Optional<Livre> chercherAvecEmprunts(Long id) {
        return livreRepository.findByIdAvecEmprunts(id);
    }

    // ===================== Écriture (ADMIN uniquement) =====================

    /** Création : règle métier, un nouveau livre a tous ses exemplaires disponibles. */
    public Livre creer(Livre livre, UtilisateurCourant courant) {
        exigerAdmin(courant);
        livre.setExemplairesDisponibles(livre.getExemplairesTotal());
        Validateur.valider(livre);
        return livreRepository.save(livre);          // save() ouvre sa propre transaction
    }

    /**
     * Modification : le livre est chargé PUIS modifié dans la même transaction.
     * Pas besoin d'appeler save() : Hibernate détecte les changements (dirty checking).
     */
    public Livre modifier(Long id, Livre nouvellesValeurs, UtilisateurCourant courant) {
        exigerAdmin(courant);
        return Tx.inTransaction(em -> {
            Livre livre = em.find(Livre.class, id);
            if (livre == null) {
                throw new RessourceIntrouvableException("Livre introuvable : id=" + id);
            }
            livre.setTitre(nouvellesValeurs.getTitre());
            livre.setAuteur(nouvellesValeurs.getAuteur());
            livre.setAnneePublication(nouvellesValeurs.getAnneePublication());
            livre.setExemplairesTotal(nouvellesValeurs.getExemplairesTotal());
            livre.setExemplairesDisponibles(nouvellesValeurs.getExemplairesDisponibles());
            Validateur.valider(livre);               // si invalide : exception → rollback
            return livre;
        });
    }

    /**
     * Suppression :
     *  - pas ADMIN                  → 403 (AccesRefuseException)
     *  - livre inexistant           → 404 (RessourceIntrouvableException)
     *  - livre avec des emprunts    → 409 (IllegalStateException), l'historique est conservé
     */
    public void supprimer(Long id, UtilisateurCourant courant) {
        exigerAdmin(courant);
        if (livreRepository.findById(id).isEmpty()) {
            throw new RessourceIntrouvableException("Livre introuvable : id=" + id);
        }
        if (empruntRepository.compterPourLivre(id) > 0) {
            throw new IllegalStateException("Impossible de supprimer ce livre : il fait l'objet d'emprunts.");
        }
        livreRepository.deleteById(id);
    }

    /** Valide sans enregistrer. */
    public void verifier(Livre livre) {
        Validateur.valider(livre);
    }

    // ===================== Outils =====================

    /**
     * Défense en profondeur : @RolesAllowed("ADMIN") protège déjà la ressource REST,
     * mais le service vérifie AUSSI. Si une ressource oublie l'annotation, ou si le service
     * est appelé d'ailleurs (batch, autre API), la règle reste appliquée.
     */
    private static void exigerAdmin(UtilisateurCourant courant) {
        if (courant == null || !courant.admin()) {
            throw new AccesRefuseException("Seul un bibliothécaire (ADMIN) peut modifier le catalogue.");
        }
    }

    private static int pageValide(int page) {
        return Math.max(page, 0);
    }

    private static int tailleValide(int size) {
        return Math.min(Math.max(size, 1), TAILLE_PAGE_MAX);
    }
}