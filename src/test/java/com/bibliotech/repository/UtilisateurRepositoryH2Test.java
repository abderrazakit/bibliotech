package com.bibliotech.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.bibliotech.model.Etudiant;
import com.bibliotech.model.Role;
import com.bibliotech.model.Utilisateur;
import com.bibliotech.security.PasswordHasher;
import com.bibliotech.support.BaseDeTestH2;
import org.junit.jupiter.api.Test;

class UtilisateurRepositoryH2Test extends BaseDeTestH2 {

    @Test
    void un_compte_etudiant_est_retrouve_avec_son_etudiant_et_ses_roles() {
        Etudiant alice = creerEtudiant("ET123456", "Martin");
        utilisateurRepository.save(
                new Utilisateur("alice", PasswordHasher.hash("secret"), alice, Role.USER));

        Utilisateur trouve = utilisateurRepository.findByLogin("alice").orElseThrow();

        // Lu APRÈS la fermeture de l'EntityManager : possible grâce au LEFT JOIN FETCH
        assertThat(trouve.getEtudiant().getId()).isEqualTo(alice.getId());
        assertThat(trouve.getRoles()).containsExactly(Role.USER);
        assertThat(trouve.isActif()).isTrue();
        assertThat(PasswordHasher.verify("secret", trouve.getPassword())).isTrue();
    }

    @Test
    void un_bibliothecaire_n_a_pas_d_etudiant_et_a_le_role_admin() {
        utilisateurRepository.save(
                new Utilisateur("admin", PasswordHasher.hash("secret"), null, Role.ADMIN, Role.USER));

        Utilisateur admin = utilisateurRepository.findByLogin("admin").orElseThrow();

        assertThat(admin.getEtudiant()).isNull();
        assertThat(admin.getRoles()).containsExactlyInAnyOrder(Role.ADMIN, Role.USER);
    }

    @Test
    void un_login_inconnu_ne_renvoie_rien() {
        assertThat(utilisateurRepository.findByLogin("inconnu")).isEmpty();
    }
}