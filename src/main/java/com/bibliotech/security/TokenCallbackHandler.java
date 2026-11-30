package com.bibliotech.security;

import javax.security.auth.callback.Callback;
import javax.security.auth.callback.CallbackHandler;
import javax.security.auth.callback.UnsupportedCallbackException;

/** Répond au TokenLoginModule avec le token lu dans le header Authorization. */
public class TokenCallbackHandler implements CallbackHandler {

    private final String token;

    public TokenCallbackHandler(String token) {
        this.token = token;
    }

    @Override
    public void handle(Callback[] callbacks) throws UnsupportedCallbackException {
        for (Callback callback : callbacks) {
            if (callback instanceof TokenCallback tokenCb) {
                tokenCb.setToken(token);
            } else {
                throw new UnsupportedCallbackException(callback);
            }
        }
    }
}