package com.bibliotech.security;

import com.bibliotech.model.Utilisateur;
import com.bibliotech.repository.UtilisateurRepository;

import javax.security.auth.Subject;
import javax.security.auth.callback.Callback;
import javax.security.auth.callback.CallbackHandler;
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
 * LoginModule JAAS "par token" (scénario BiblioTechToken de jaas.conf).
 * Appelé à CHAQUE requête protégée par JaasAuthFilter : aucune session HTTP n'est utilisée.
 */
public class TokenLoginModule implements LoginModule {

    private final UtilisateurRepository repository;

    private Subject subject;
    private CallbackHandler handler;
    private UserPrincipal user;
    private final Set<RolePrincipal> roles = new HashSet<>();
    private boolean reussi;

    /** Constructeur utilisé par JAAS (obligatoire : sans argument). */
    public TokenLoginModule() {
        this(new UtilisateurRepository());
    }

    /** Constructeur utilisé par les tests unitaires. */
    TokenLoginModule(UtilisateurRepository repository) {
        this.repository = repository;
    }

    @Override
    public void initialize(Subject subject, CallbackHandler handler,
                           Map<String, ?> sharedState, Map<String, ?> options) {
        this.subject = subject;
        this.handler = handler;
    }

    @Override
    public boolean login() throws LoginException {
        TokenCallback tokenCb = new TokenCallback();
        try {
            handler.handle(new Callback[]{tokenCb});
        } catch (IOException | UnsupportedCallbackException e) {
            throw new LoginException("Impossible de lire le token : " + e.getMessage());
        }

        // 1. Le token existe-t-il, et n'a-t-il pas expiré ?
        Long utilisateurId = TokenStore.valider(tokenCb.getToken())
                .orElseThrow(() -> new FailedLoginException("token invalide ou expiré"));

        // 2. On recharge l'utilisateur : un compte désactivé ou un rôle retiré s'applique tout de suite
        Optional<Utilisateur> trouve = repository.findById(utilisateurId);
        if (trouve.isEmpty()) {
            throw new FailedLoginException("utilisateur du token introuvable");
        }
        Utilisateur compte = trouve.get();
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

    @Override
    public boolean commit() {
        if (!reussi) {
            return false;
        }
        subject.getPrincipals().add(user);
        subject.getPrincipals().addAll(roles);
        return true;
    }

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