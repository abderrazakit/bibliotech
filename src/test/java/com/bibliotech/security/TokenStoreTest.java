package com.bibliotech.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Tests unitaires du stockage des tokens (bonus : token valide / invalide / expiré). */
class TokenStoreTest {

    @Test
    void un_token_emis_est_valide_et_donne_l_id_de_l_utilisateur() {
        String token = TokenStore.issue(42L, Instant.now().plusSeconds(3600));

        assertThat(TokenStore.valider(token)).contains(42L);
    }

    @Test
    void un_token_inconnu_est_refuse() {
        assertThat(TokenStore.valider("token-invente")).isEmpty();
        assertThat(TokenStore.valider(null)).isEmpty();
    }

    @Test
    void un_token_expire_est_refuse() {
        String token = TokenStore.issue(42L, Instant.now().minusSeconds(1));

        assertThat(TokenStore.valider(token)).isEmpty();
    }

    @Test
    void un_token_revoque_est_refuse() {
        String token = TokenStore.issue(42L, Instant.now().plusSeconds(3600));

        TokenStore.revoquer(token);

        assertThat(TokenStore.valider(token)).isEmpty();
    }

    @Test
    void deux_tokens_ne_sont_jamais_identiques() {
        Instant fin = Instant.now().plusSeconds(3600);
        assertThat(TokenStore.issue(1L, fin)).isNotEqualTo(TokenStore.issue(1L, fin));
    }
}