package com.bibliotech.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.bibliotech.model.Role;
import com.bibliotech.model.Utilisateur;
import com.bibliotech.repository.UtilisateurRepository;
import java.util.Map;
import java.util.Optional;
import javax.security.auth.Subject;
import javax.security.auth.login.AccountLockedException;
import javax.security.auth.login.FailedLoginException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Tests UNITAIRES du DbLoginModule : repository simulé, aucune base de données. */
@ExtendWith(MockitoExtension.class)
class DbLoginModuleTest {

    /** Calculée une seule fois (BCrypt est lent exprès). */
    private static String empreinteSecret;

    @Mock UtilisateurRepository repository;

    @BeforeAll
    static void calculerEmpreinte() {
        empreinteSecret = PasswordHasher.hash("secret");
    }

    /** Prépare un module comme le ferait JAAS, avec les identifiants donnés. */
    private DbLoginModule module(Subject subject, String login, String motDePasse) {
        DbLoginModule module = new DbLoginModule(repository);
        module.initialize(subject, new SimpleCallbackHandler(login, motDePasse), Map.of(), Map.of());
        return module;
    }

    @Test
    void bon_mot_de_passe_le_subject_recoit_l_utilisateur_et_ses_roles() throws Exception {
        when(repository.findByLogin("alice"))
                .thenReturn(Optional.of(new Utilisateur("alice", empreinteSecret, null, Role.USER)));
        Subject subject = new Subject();
        DbLoginModule module = module(subject, "alice", "secret");

        assertThat(module.login()).isTrue();
        assertThat(subject.getPrincipals()).isEmpty();          // rien n'est posé avant commit()

        module.commit();

        assertThat(subject.getPrincipals(UserPrincipal.class))
                .extracting(UserPrincipal::getName).containsExactly("alice");
        assertThat(subject.getPrincipals(RolePrincipal.class))
                .extracting(RolePrincipal::getName).containsExactly("USER");
    }

    @Test
    void mauvais_mot_de_passe_est_refuse() {
        when(repository.findByLogin("alice"))
                .thenReturn(Optional.of(new Utilisateur("alice", empreinteSecret, null, Role.USER)));

        assertThatThrownBy(() -> module(new Subject(), "alice", "faux").login())
                .isInstanceOf(FailedLoginException.class);
    }

    @Test
    void login_inconnu_est_refuse() {
        when(repository.findByLogin("mallory")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> module(new Subject(), "mallory", "secret").login())
                .isInstanceOf(FailedLoginException.class);
    }

    @Test
    void compte_desactive_est_refuse_meme_avec_le_bon_mot_de_passe() {
        Utilisateur bloque = new Utilisateur("bob", empreinteSecret, null, Role.USER);
        bloque.setActif(false);
        when(repository.findByLogin("bob")).thenReturn(Optional.of(bloque));

        assertThatThrownBy(() -> module(new Subject(), "bob", "secret").login())
                .isInstanceOf(AccountLockedException.class);
    }
}