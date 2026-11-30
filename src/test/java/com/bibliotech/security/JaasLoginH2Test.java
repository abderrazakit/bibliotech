package com.bibliotech.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bibliotech.model.Etudiant;
import com.bibliotech.model.Role;
import com.bibliotech.model.Utilisateur;
import com.bibliotech.support.BaseDeTestH2;
import javax.security.auth.Subject;
import javax.security.auth.login.Configuration;
import javax.security.auth.login.LoginContext;
import javax.security.auth.login.LoginException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Test d'intégration : vrai fichier jaas.conf + vrai LoginContext + base H2. */
class JaasLoginH2Test extends BaseDeTestH2 {

    private Etudiant alice;

    @BeforeAll
    static void chargerJaas() {
        JaasConfig.charger();
    }

    @BeforeEach
    void compte() {
        alice = creerEtudiant("ET123456", "Martin");
        utilisateurRepository.save(
                new Utilisateur("alice", PasswordHasher.hash("secret"), alice, Role.USER));
    }

    @Test
    void la_configuration_jaas_contient_nos_deux_scenarios() {
        Configuration conf = Configuration.getConfiguration();

        assertThat(conf.getAppConfigurationEntry(JaasConfig.LOGIN)).isNotNull();
        assertThat(conf.getAppConfigurationEntry(JaasConfig.TOKEN)).isNotNull();
    }

    @Test
    void login_context_authentifie_alice_et_remplit_le_subject() throws LoginException {
        LoginContext ctx = new LoginContext(JaasConfig.LOGIN, new SimpleCallbackHandler("alice", "secret"));

        ctx.login();
        Subject subject = ctx.getSubject();

        UserPrincipal user = subject.getPrincipals(UserPrincipal.class).iterator().next();
        assertThat(user.getName()).isEqualTo("alice");
        assertThat(user.getEtudiantId()).isEqualTo(alice.getId());
        assertThat(subject.getPrincipals(RolePrincipal.class))
                .extracting(RolePrincipal::getName).containsExactly("USER");
    }

    @Test
    void login_context_refuse_un_mauvais_mot_de_passe() throws LoginException {
        LoginContext ctx = new LoginContext(JaasConfig.LOGIN, new SimpleCallbackHandler("alice", "faux"));

        assertThatThrownBy(ctx::login).isInstanceOf(LoginException.class);
    }
}