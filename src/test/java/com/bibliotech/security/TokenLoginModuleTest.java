package com.bibliotech.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.bibliotech.model.Role;
import com.bibliotech.model.Utilisateur;
import com.bibliotech.repository.UtilisateurRepository;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import javax.security.auth.Subject;
import javax.security.auth.login.FailedLoginException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Tests UNITAIRES du TokenLoginModule : token valide, invalide, expiré. */
@ExtendWith(MockitoExtension.class)
class TokenLoginModuleTest {

    @Mock UtilisateurRepository repository;

    private TokenLoginModule module(Subject subject, String token) {
        TokenLoginModule module = new TokenLoginModule(repository);
        module.initialize(subject, new TokenCallbackHandler(token), Map.of(), Map.of());
        return module;
    }

    @Test
    void token_valide_le_subject_recoit_l_utilisateur_et_ses_roles() throws Exception {
        String token = TokenStore.issue(7L, Instant.now().plusSeconds(3600));
        when(repository.findById(7L))
                .thenReturn(Optional.of(new Utilisateur("admin", "empreinte", null, Role.ADMIN, Role.USER)));
        Subject subject = new Subject();
        TokenLoginModule module = module(subject, token);

        assertThat(module.login()).isTrue();
        module.commit();

        assertThat(subject.getPrincipals(UserPrincipal.class))
                .extracting(UserPrincipal::getName).containsExactly("admin");
        assertThat(subject.getPrincipals(RolePrincipal.class))
                .extracting(RolePrincipal::getName).containsExactlyInAnyOrder("ADMIN", "USER");
    }

    @Test
    void token_invente_est_refuse() {
        assertThatThrownBy(() -> module(new Subject(), "token-invente").login())
                .isInstanceOf(FailedLoginException.class);
    }

    @Test
    void token_expire_est_refuse() {
        String token = TokenStore.issue(7L, Instant.now().minusSeconds(1));

        assertThatThrownBy(() -> module(new Subject(), token).login())
                .isInstanceOf(FailedLoginException.class);
    }
}