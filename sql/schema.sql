-- =====================================================================
--  BiblioTech — schéma PostgreSQL + données de démonstration
--  Exécution : base "bibliotech", en tant que rôle "bibliotech_app"
-- =====================================================================

-- Suppression dans l'ordre inverse des dépendances (script rejouable)
DROP TABLE IF EXISTS utilisateur_role;
DROP TABLE IF EXISTS utilisateur;
DROP TABLE IF EXISTS emprunt;
DROP TABLE IF EXISTS etudiant;
DROP TABLE IF EXISTS livre;

-- ---------------------------------------------------------------------
--  LIVRE
-- ---------------------------------------------------------------------
CREATE TABLE livre (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    titre                   VARCHAR(255) NOT NULL,
    auteur                  VARCHAR(255) NOT NULL,
    annee_publication       INTEGER      NOT NULL,
    exemplaires_total       INTEGER      NOT NULL,
    exemplaires_disponibles INTEGER      NOT NULL,
    version                 BIGINT       NOT NULL DEFAULT 0,   -- TP3 : verrouillage optimiste (@Version)
    CONSTRAINT ck_livre_total_positif CHECK (exemplaires_total >= 0),
    CONSTRAINT ck_livre_dispo_max     CHECK (exemplaires_disponibles <= exemplaires_total)
    -- NB : la contrainte "exemplaires_disponibles >= 0" est volontairement
    --      absente : elle fait l'objet du Bonus 1 du TP 1 (race condition).
);

-- ---------------------------------------------------------------------
--  ETUDIANT
-- ---------------------------------------------------------------------
CREATE TABLE etudiant (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    numero_etudiant  VARCHAR(8)   NOT NULL UNIQUE,
    nom              VARCHAR(100) NOT NULL,
    prenom           VARCHAR(100) NOT NULL,
    email            VARCHAR(255) NOT NULL,
    CONSTRAINT ck_etudiant_numero CHECK (numero_etudiant ~ '^[A-Z]{2}[0-9]{6}$')
);

-- ---------------------------------------------------------------------
--  EMPRUNT
-- ---------------------------------------------------------------------
CREATE TABLE emprunt (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    livre_id              BIGINT      NOT NULL REFERENCES livre(id),
    etudiant_id           BIGINT      NOT NULL REFERENCES etudiant(id),
    date_emprunt          DATE        NOT NULL,
    date_retour_prevue    DATE        NOT NULL,
    date_retour_effective DATE,                       -- NULL tant que non rendu
    statut                VARCHAR(20) NOT NULL,
    CONSTRAINT ck_emprunt_statut CHECK (statut IN ('EN_COURS', 'RENDU')),
    CONSTRAINT ck_emprunt_dates  CHECK (date_retour_prevue >= date_emprunt)
);

CREATE INDEX idx_emprunt_livre    ON emprunt(livre_id);
CREATE INDEX idx_emprunt_etudiant ON emprunt(etudiant_id);

-- ---------------------------------------------------------------------
--  UTILISATEUR (TP3) : le compte qui se connecte, séparé de l'étudiant
-- ---------------------------------------------------------------------
CREATE TABLE utilisateur (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    login        VARCHAR(64)  NOT NULL UNIQUE,
    password     VARCHAR(255) NOT NULL,                     -- empreinte BCrypt, jamais en clair
    etudiant_id  BIGINT UNIQUE REFERENCES etudiant(id),     -- NULL pour un bibliothécaire
    actif        BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE utilisateur_role (
    utilisateur_id BIGINT      NOT NULL REFERENCES utilisateur(id) ON DELETE CASCADE,
    role           VARCHAR(20) NOT NULL,
    PRIMARY KEY (utilisateur_id, role),
    CONSTRAINT ck_utilisateur_role CHECK (role IN ('USER', 'ADMIN'))
);

-- =====================================================================
--  DONNÉES DE DÉMONSTRATION
-- =====================================================================

-- 5 livres
INSERT INTO livre (titre, auteur, annee_publication, exemplaires_total, exemplaires_disponibles) VALUES
    ('Effective Java',  'Joshua Bloch',              2018, 3, 3),
    ('Clean Code',      'Robert C. Martin',          2008, 2, 1),
    ('Design Patterns', 'Erich Gamma',               1994, 2, 2),
    ('Le Petit Prince', 'Antoine de Saint-Exupéry',  1943, 4, 4),
    ('Les Misérables',  'Victor Hugo',               1862, 1, 0);

-- 3 étudiants
INSERT INTO etudiant (numero_etudiant, nom, prenom, email) VALUES
    ('ET123456', 'Martin',  'Alice', 'alice.martin@univ.fr'),
    ('ET234567', 'Durand',  'Bob',   'bob.durand@univ.fr'),
    ('ET345678', 'Bernard', 'Chloé', 'chloe.bernard@univ.fr');

-- 3 emprunts, cohérents avec les exemplaires disponibles ci-dessus
INSERT INTO emprunt (livre_id, etudiant_id, date_emprunt, date_retour_prevue, date_retour_effective, statut) VALUES
    -- Clean Code (1 dispo / 2) : emprunt EN COURS par Alice, à rendre dans 7 jours
    ((SELECT id FROM livre WHERE titre = 'Clean Code'),
     (SELECT id FROM etudiant WHERE numero_etudiant = 'ET123456'),
     CURRENT_DATE - 7, CURRENT_DATE + 7, NULL, 'EN_COURS'),

    -- Les Misérables (0 dispo / 1) : emprunt EN RETARD de 5 jours par Bob
    ((SELECT id FROM livre WHERE titre = 'Les Misérables'),
     (SELECT id FROM etudiant WHERE numero_etudiant = 'ET234567'),
     CURRENT_DATE - 19, CURRENT_DATE - 5, NULL, 'EN_COURS'),

    -- Effective Java : emprunt RENDU avec 3 jours de retard par Chloé
    ((SELECT id FROM livre WHERE titre = 'Effective Java'),
     (SELECT id FROM etudiant WHERE numero_etudiant = 'ET345678'),
     CURRENT_DATE - 30, CURRENT_DATE - 16, CURRENT_DATE - 13, 'RENDU');

-- 3 comptes (mot de passe de démo : "secret", empreintes générées par PasswordHasher.main)
--   admin : bibliothécaire, pas étudiant      → rôles ADMIN + USER
--   alice : liée à l'étudiante ET123456       → rôle USER
--   bob   : lié à l'étudiant ET234567         → rôle USER
INSERT INTO utilisateur (login, password, etudiant_id) VALUES
    ('admin', '$2a$12$LmPxxviq28gSbMukVmkxZe710FBapgs4VHllZGRYNIm0YlC74MX42', NULL),
    ('alice', '$2a$12$BLSA4Qz9iI.jv1eC42ZzUuQXlkNo0oHbdQB7fe1P/Y7sZOyP9/pVu', (SELECT id FROM etudiant WHERE numero_etudiant = 'ET123456')),
    ('bob',   '$2a$12$pYXCzJrLW3JuKJgZBrDgUurzdj8JFkEm/JZ5APhq8Wzx4G6z.FPu6',   (SELECT id FROM etudiant WHERE numero_etudiant = 'ET234567'));

INSERT INTO utilisateur_role (utilisateur_id, role) VALUES
    ((SELECT id FROM utilisateur WHERE login = 'admin'), 'ADMIN'),
    ((SELECT id FROM utilisateur WHERE login = 'admin'), 'USER'),
    ((SELECT id FROM utilisateur WHERE login = 'alice'), 'USER'),
    ((SELECT id FROM utilisateur WHERE login = 'bob'),   'USER');