package com.bibliotech.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Tests unitaires des empreintes BCrypt. */
class PasswordHasherTest {

    @Test
    void l_empreinte_ne_contient_pas_le_mot_de_passe_en_clair() {
        String empreinte = PasswordHasher.hash("secret");

        assertThat(empreinte).doesNotContain("secret");
        assertThat(empreinte).startsWith("$2a$12$");      // BCrypt, coût 12
        assertThat(empreinte).hasSize(60);
    }

    @Test
    void le_bon_mot_de_passe_est_accepte_le_mauvais_refuse() {
        String empreinte = PasswordHasher.hash("secret");

        assertThat(PasswordHasher.verify("secret", empreinte)).isTrue();
        assertThat(PasswordHasher.verify("Secret", empreinte)).isFalse();
        assertThat(PasswordHasher.verify("", empreinte)).isFalse();
        assertThat(PasswordHasher.verify(null, empreinte)).isFalse();
    }

    @Test
    void deux_empreintes_du_meme_mot_de_passe_sont_differentes_grace_au_sel() {
        assertThat(PasswordHasher.hash("secret")).isNotEqualTo(PasswordHasher.hash("secret"));
    }
}