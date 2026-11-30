package com.bibliotech.security;

import jakarta.ws.rs.core.SecurityContext;

import javax.security.auth.Subject;
import java.security.Principal;

/**
 * Pont JAAS → JAX-RS : le SecurityContext (standard JAX-RS) répond à partir du Subject (standard JAAS).
 * @RolesAllowed et les ressources (sec.isUserInRole, sec.getUserPrincipal) l'utilisent.
 */
public class JaasSecurityContext implements SecurityContext {

    private final Subject subject;
    private final boolean secure;

    public JaasSecurityContext(Subject subject, boolean secure) {
        this.subject = subject;
        this.secure = secure;
    }

    /** L'utilisateur connecté (notre UserPrincipal). */
    @Override
    public Principal getUserPrincipal() {
        return subject.getPrincipals(UserPrincipal.class).stream().findFirst().orElse(null);
    }

    /** Vrai si le Subject porte un RolePrincipal avec ce nom. */
    @Override
    public boolean isUserInRole(String role) {
        return subject.getPrincipals(RolePrincipal.class).stream()
                .anyMatch(r -> r.getName().equals(role));
    }

    @Override
    public boolean isSecure() {
        return secure;
    }

    @Override
    public String getAuthenticationScheme() {
        return "Bearer";
    }

    public Subject getSubject() {
        return subject;
    }
}