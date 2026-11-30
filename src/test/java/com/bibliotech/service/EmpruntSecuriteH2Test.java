package com.bibliotech.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bibliotech.model.AccesRefuseException;
import com.bibliotech.model.Emprunt;
import com.bibliotech.model.Etudiant;
import com.bibliotech.model.Livre;
import com.bibliotech.security.UtilisateurCourant;
import com.bibliotech.support.BaseDeTestH2;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Exercice 6 : "qui a le droit de faire quoi" sur les emprunts, vérifié dans le SERVICE. */
class EmpruntSecuriteH2Test extends BaseDeTestH2 {

    private final EmpruntService service = new EmpruntService();
    private Livre livre;
    private Etudiant alice;
    private Etudiant bob;
    private UtilisateurCourant aliceConnectee;
    private UtilisateurCourant admin;

    @BeforeEach
    void donnees() {
        livre = creerLivre("Clean Code", "Martin", 3);
        alice = creerEtudiant("ET123456", "Martin");
        bob   = creerEtudiant("ET234567", "Durand");
        aliceConnectee = new UtilisateurCourant("alice", alice.getId(), false);
        admin = new UtilisateurCourant("admin", null, true);
    }

    @Test
    void un_user_peut_emprunter_pour_lui_meme() {
        Long id = service.enregistrerEmprunt(livre.getId(), alice.getId(), 14, aliceConnectee);

        assertThat(id).isNotNull();
        assertThat(stock(livre.getId())).isEqualTo(2);
    }

    @Test
    void un_user_ne_peut_pas_emprunter_pour_un_autre_et_rien_ne_change() {
        assertThatThrownBy(() -> service.enregistrerEmprunt(livre.getId(), bob.getId(), 14, aliceConnectee))
                .isInstanceOf(AccesRefuseException.class);

        assertThat(stock(livre.getId())).isEqualTo(3);
        assertThat(empruntRepository.compterPourLivre(livre.getId())).isZero();
    }

    @Test
    void un_admin_peut_emprunter_pour_n_importe_qui() {
        Long id = service.enregistrerEmprunt(livre.getId(), bob.getId(), 14, admin);

        assertThat(id).isNotNull();
    }

    @Test
    void un_user_ne_peut_pas_rendre_l_emprunt_d_un_autre() {
        Long empruntDeBob = service.enregistrerEmprunt(livre.getId(), bob.getId(), 14, admin);

        assertThatThrownBy(() -> service.enregistrerRetour(empruntDeBob, aliceConnectee))
                .isInstanceOf(AccesRefuseException.class);

        assertThat(empruntRepository.findById(empruntDeBob).orElseThrow().getStatut())
                .isEqualTo(Emprunt.Statut.EN_COURS);                         // toujours pas rendu
        assertThat(stock(livre.getId())).isEqualTo(2);
    }

    @Test
    void un_user_ne_voit_que_ses_propres_emprunts() {
        service.enregistrerEmprunt(livre.getId(), alice.getId(), 14, admin);
        service.enregistrerEmprunt(livre.getId(), bob.getId(), 14, admin);

        assertThat(service.listerPour(aliceConnectee))
                .extracting(e -> e.getEtudiant().getId()).containsOnly(alice.getId());
        assertThat(service.listerPour(admin)).hasSize(2);
    }
}