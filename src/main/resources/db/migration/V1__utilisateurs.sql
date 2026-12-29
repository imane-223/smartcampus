-- Comptes utilisateurs : une seule table pour les trois profils (héritage SINGLE_TABLE),
-- la colonne role sert de discriminant.

CREATE TABLE utilisateurs (
    id                    bigint GENERATED ALWAYS AS IDENTITY,
    courriel              varchar(254) NOT NULL,
    mot_de_passe_hash     varchar(100) NOT NULL,
    prenom                varchar(80)  NOT NULL,
    nom                   varchar(80)  NOT NULL,
    role                  varchar(20)  NOT NULL,
    actif                 boolean      NOT NULL DEFAULT true,
    tentatives_echouees   integer      NOT NULL DEFAULT 0,
    verrouille_jusqu_a    timestamptz,
    changer_mot_de_passe  boolean      NOT NULL DEFAULT false,
    cree_le               timestamptz  NOT NULL DEFAULT now(),
    modifie_le            timestamptz  NOT NULL DEFAULT now(),

    -- Colonnes propres aux sous-types
    numero_etudiant       varchar(20),
    filiere               varchar(80),
    departement           varchar(80),

    CONSTRAINT pk_utilisateurs PRIMARY KEY (id),
    CONSTRAINT uq_utilisateurs_courriel UNIQUE (courriel),
    CONSTRAINT ck_utilisateurs_courriel_minuscules CHECK (courriel = LOWER(courriel)),
    CONSTRAINT ck_utilisateurs_role CHECK (role IN ('ETUDIANT', 'ENSEIGNANT', 'ADMINISTRATEUR')),

    -- Un domaine de courriel par rôle. Dans un LIKE, « _ » impose au moins un caractère avant le @.
    CONSTRAINT ck_utilisateurs_domaine CHECK (
           (role = 'ETUDIANT'       AND courriel LIKE '%_@usms.ac.ma')
        OR (role = 'ENSEIGNANT'     AND courriel LIKE '%_@usms.ma')
        OR (role = 'ADMINISTRATEUR' AND courriel LIKE '%_@ensakh.ma')
    ),

    CONSTRAINT ck_utilisateurs_tentatives CHECK (tentatives_echouees >= 0),

    -- Les colonnes de sous-type sont renseignées pour leur rôle, et seulement pour lui.
    CONSTRAINT ck_utilisateurs_numero_etudiant CHECK ((role = 'ETUDIANT') = (numero_etudiant IS NOT NULL)),
    CONSTRAINT ck_utilisateurs_filiere CHECK (filiere IS NULL OR role = 'ETUDIANT'),
    CONSTRAINT ck_utilisateurs_departement CHECK ((role = 'ENSEIGNANT') = (departement IS NOT NULL))
);

CREATE UNIQUE INDEX uq_utilisateurs_numero_etudiant
    ON utilisateurs (numero_etudiant)
    WHERE numero_etudiant IS NOT NULL;

CREATE INDEX ix_utilisateurs_role ON utilisateurs (role);
