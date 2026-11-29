CREATE TABLE parametres (
    cle varchar(50) PRIMARY KEY,
    valeur text NOT NULL,
    modifie_par bigint NOT NULL REFERENCES utilisateurs (id),
    modifie_le timestamptz NOT NULL
);

CREATE TABLE signalements (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    espace_id bigint NOT NULL REFERENCES espaces (id),
    signale_par bigint NOT NULL REFERENCES utilisateurs (id),
    categorie varchar(20) NOT NULL CHECK (categorie IN ('MATERIEL', 'PROPRETE', 'SECURITE', 'AUTRE')),
    titre varchar(120) NOT NULL,
    description varchar(2000) NOT NULL,
    statut varchar(20) NOT NULL DEFAULT 'OUVERT' CHECK (statut IN ('OUVERT', 'EN_COURS', 'RESOLU', 'FERME')),
    traite_par bigint REFERENCES utilisateurs (id),
    cree_le timestamptz NOT NULL,
    modifie_le timestamptz NOT NULL,
    ferme_le timestamptz,
    CONSTRAINT ck_signalements_fermeture CHECK ((statut = 'FERME') = (ferme_le IS NOT NULL))
);

CREATE INDEX ix_signalements_signale_par ON signalements (signale_par, cree_le DESC);
CREATE INDEX ix_signalements_statut ON signalements (statut);

CREATE TABLE signalement_commentaires (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    signalement_id bigint NOT NULL REFERENCES signalements (id),
    auteur_id bigint NOT NULL REFERENCES utilisateurs (id),
    contenu varchar(1000) NOT NULL,
    cree_le timestamptz NOT NULL
);

CREATE INDEX ix_signalement_commentaires_signalement ON signalement_commentaires (signalement_id, id);

CREATE TABLE annonces (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    auteur_id bigint NOT NULL REFERENCES utilisateurs (id),
    titre varchar(120) NOT NULL,
    contenu varchar(3000) NOT NULL,
    public_type varchar(20) NOT NULL CHECK (public_type IN ('CAMPUS', 'ROLE')),
    public_valeur varchar(20),
    publiee_le timestamptz NOT NULL,
    expire_le timestamptz NOT NULL,
    cree_le timestamptz NOT NULL,
    retiree_le timestamptz,
    CONSTRAINT ck_annonces_public CHECK (
        (public_type = 'CAMPUS' AND public_valeur IS NULL)
        OR (public_type = 'ROLE' AND public_valeur IS NOT NULL AND public_valeur IN ('ETUDIANT', 'ENSEIGNANT'))
    ),
    CONSTRAINT ck_annonces_dates CHECK (expire_le > publiee_le)
);

CREATE INDEX ix_annonces_publiee_le ON annonces (publiee_le DESC) WHERE retiree_le IS NULL;
