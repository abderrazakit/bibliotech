package com.bibliotech.security;

import javax.security.auth.callback.Callback;

/** "Callback" JAAS personnalisé : le TokenLoginModule demande le token par ce biais. */
public class TokenCallback implements Callback {

    private String token;

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }
}