package com.bibliotech.security;

import javax.security.auth.callback.Callback;
import javax.security.auth.callback.CallbackHandler;
import javax.security.auth.callback.NameCallback;
import javax.security.auth.callback.PasswordCallback;
import javax.security.auth.callback.UnsupportedCallbackException;

/**
 * Répond aux questions du LoginModule : "quel est le login ?", "quel est le mot de passe ?".
 * Le mot de passe est gardé en char[] (et non en String) pour pouvoir être effacé après usage.
 */
public class SimpleCallbackHandler implements CallbackHandler {

    private final String login;
    private final char[] motDePasse;

    public SimpleCallbackHandler(String login, String motDePasse) {
        this.login = login;
        this.motDePasse = motDePasse == null ? new char[0] : motDePasse.toCharArray();
    }

    @Override
    public void handle(Callback[] callbacks) throws UnsupportedCallbackException {
        for (Callback callback : callbacks) {
            if (callback instanceof NameCallback nom) {
                nom.setName(login);
            } else if (callback instanceof PasswordCallback mdp) {
                mdp.setPassword(motDePasse);
            } else {
                throw new UnsupportedCallbackException(callback);
            }
        }
    }
}