package com.bibliotech.security;

import com.bibliotech.model.Utilisateur;
import com.bibliotech.repository.UtilisateurRepository;

import javax.security.auth.Subject;
import javax.security.auth.callback.Callback;
import javax.security.auth.callback.CallbackHandler;
import javax.security.auth.callback.NameCallback;
import javax.security.auth.callback.PasswordCallback;
import javax.security.auth.callback.UnsupportedCallbackException;
import javax.security.auth.login.AccountLockedException;
import javax.security.auth.login.FailedLoginException;
import javax.security.auth.login.LoginException;
import javax.security.auth.spi.LoginModule;
import java.io.IOException;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * LoginModule JAAS "login + mot de passe" (scénario BiblioTechLogin de jaas.conf).
 * JAAS appelle : initialize() → login() → commit() si tout va bien, abort() sinon.
 */
public class DbLoginModule implements LoginModule {

    /**
     * Empreinte factice : vérifiée quand le login est inconnu, pour que la réponse prenne
     * le même temps qu'avec un vrai compte (sinon le chronomètre révèle quels logins existent).
     */
    private static final String EMPREINTE_FACTICE = PasswordHasher.hash("empreinte-factice-anti-timing");

    private final UtilisateurRepository repository;

    private Subject subject;
    private CallbackHandler handler;
    private UserPrincipal user;
    private final Set<RolePrincipal> roles = new HashSet<>();
    private boolean reussi;

    /** Constructeur utilisé par JAAS (obligatoire : sans argument). */
    public DbLoginModule() {
        this(new UtilisateurRepository());
    }

    /** Constructeur utilisé par les tests unitaires (repository simulé avec Mockito). */
    DbLoginModule(UtilisateurRepository repository) {
        this.repository = repository;
    }

    @Override
    public void initialize(Subject subject, CallbackHandler handler,
                           Map<String, ?> sharedState, Map<String, ?> options) {
        this.subject = subject;
        this.handler = handler;
    }

    /** Étape 1 : vérifier l'identité. Ne touche PAS encore au Subject. */
    @Override
    public boolean login() throws LoginException {
        NameCallback nomCb = new NameCallback("login");
        PasswordCallback mdpCb = new PasswordCallback("password", false);
        try {
            handler.handle(new Callback[]{nomCb, mdpCb});
        } catch (IOException | UnsupportedCallbackException e) {
            throw new LoginException("Impossible de lire les identifiants : " + e.getMessage());
        }

        String login = nomCb.getName();
        char[] mdp = mdpCb.getPassword();
        mdpCb.clearPassword();                       // on efface le mot de passe dès qu'il est lu
        if (login == null || login.isBlank() || mdp == null) {
            throw new FailedLoginException("identifiants manquants");
        }
        String motDePasse = new String(mdp);

        Optional<Utilisateur> trouve = repository.findByLogin(login);
        if (trouve.isEmpty()) {
            PasswordHasher.verify(motDePasse, EMPREINTE_FACTICE);   // même durée qu'un vrai test
            throw new FailedLoginException("utilisateur inconnu");
        }
        Utilisateur compte = trouve.get();

        if (!PasswordHasher.verify(motDePasse, compte.getPassword())) {
            throw new FailedLoginException("mot de passe incorrect");
        }
        // Vérifié APRÈS le mot de passe : sans le bon mot de passe, on n'apprend rien sur le compte
        if (!compte.isActif()) {
            throw new AccountLockedException("compte désactivé");
        }

        Long etudiantId = compte.getEtudiant() != null ? compte.getEtudiant().getId() : null;
        user = new UserPrincipal(compte.getLogin(), compte.getId(), etudiantId);
        roles.clear();
        compte.getRoles().forEach(r -> roles.add(new RolePrincipal(r.name())));
        reussi = true;
        return true;
    }

    /** Étape 2 (seulement si login() a réussi) : on pose les étiquettes sur le Subject. */
    @Override
    public boolean commit() {
        if (!reussi) {
            return false;
        }
        subject.getPrincipals().add(user);
        subject.getPrincipals().addAll(roles);
        return true;
    }

    /** La connexion globale a échoué : on oublie tout. */
    @Override
    public boolean abort() {
        if (!reussi) {
            return false;
        }
        effacer();
        return true;
    }

    @Override
    public boolean logout() {
        subject.getPrincipals().remove(user);
        subject.getPrincipals().removeAll(roles);
        effacer();
        return true;
    }

    private void effacer() {
        user = null;
        roles.clear();
        reussi = false;
    }
}