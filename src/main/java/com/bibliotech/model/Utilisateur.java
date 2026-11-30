package com.bibliotech.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

/**
 * Le COMPTE qui se connecte (login, empreinte du mot de passe, rôles).
 * Séparé d'Etudiant : l'étudiant est la personne qui emprunte (métier),
 * l'utilisateur porte l'authentification (sécurité). Un bibliothécaire a un compte
 * sans être étudiant : etudiant = null.
 */
@Entity
@Table(name = "utilisateur")
public class Utilisateur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 64)
    @Column(nullable = false, unique = true, length = 64)
    private String login;

    /** Empreinte BCrypt, jamais le mot de passe en clair. */
    @NotBlank
    @Column(name = "password", nullable = false, length = 255)
    private String password;

    /** Lien facultatif vers l'étudiant (null pour un bibliothécaire). */
    @OneToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "etudiant_id", unique = true)
    private Etudiant etudiant;

    @Column(nullable = false)
    private boolean actif = true;

    /**
     * Rôles stockés dans la table utilisateur_role (pas une entité : juste une liste de valeurs).
     * EAGER : on a TOUJOURS besoin des rôles quand on charge un compte (connexion, contrôle d'accès).
     */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "utilisateur_role",
                     joinColumns = @JoinColumn(name = "utilisateur_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private Set<Role> roles = EnumSet.noneOf(Role.class);

    protected Utilisateur() {}

    public Utilisateur(String login, String empreinteMotDePasse, Etudiant etudiant, Role... roles) {
        this.login = login;
        this.password = empreinteMotDePasse;
        this.etudiant = etudiant;
        this.roles.addAll(Arrays.asList(roles));
    }

    public boolean aLeRole(Role role) {
        return roles.contains(role);
    }

    public Long getId() { return id; }

    public String getLogin() { return login; }

    public String getPassword() { return password; }
    public void setPassword(String empreinteMotDePasse) { this.password = empreinteMotDePasse; }

    public Etudiant getEtudiant() { return etudiant; }

    public boolean isActif() { return actif; }
    public void setActif(boolean actif) { this.actif = actif; }

    public Set<Role> getRoles() { return roles; }
}