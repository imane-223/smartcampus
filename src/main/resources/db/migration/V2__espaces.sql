-- Espaces de l'école, leurs équipements, et la liaison entre les deux.

CREATE TABLE espaces (
    id          bigint GENERATED ALWAYS AS IDENTITY,
    code        varchar(20)  NOT NULL,
    libelle     varchar(120) NOT NULL,
    type        varchar(20)  NOT NULL,
    capacite    integer      NOT NULL,
    batiment    varchar(60)  NOT NULL,
    -- 0 = rez-de-chaussée, valeurs négatives = sous-sol
    etage       integer      NOT NULL DEFAULT 0,
    actif       boolean      NOT NULL DEFAULT true,
    cree_le     timestamptz  NOT NULL DEFAULT now(),
    modifie_le  timestamptz  NOT NULL DEFAULT now(),

    CONSTRAINT pk_espaces PRIMARY KEY (id),
    CONSTRAINT uq_espaces_code UNIQUE (code),
    CONSTRAINT ck_espaces_code_majuscules CHECK (code = UPPER(code) AND code <> ''),
    CONSTRAINT ck_espaces_type CHECK (type IN ('SALLE_COURS', 'SALLE_MACHINES', 'AMPHI', 'SALLE_REUNION')),
    CONSTRAINT ck_espaces_capacite CHECK (capacite > 0)
);

CREATE INDEX ix_espaces_type ON espaces (type);
CREATE INDEX ix_espaces_batiment ON espaces (batiment);

CREATE TABLE equipements (
    id       bigint GENERATED ALWAYS AS IDENTITY,
    code     varchar(40) NOT NULL,
    libelle  varchar(80) NOT NULL,

    CONSTRAINT pk_equipements PRIMARY KEY (id),
    CONSTRAINT uq_equipements_code UNIQUE (code),
    CONSTRAINT ck_equipements_code_majuscules CHECK (code = UPPER(code) AND code <> '')
);

CREATE TABLE espace_equipement (
    espace_id      bigint NOT NULL,
    equipement_id  bigint NOT NULL,

    CONSTRAINT pk_espace_equipement PRIMARY KEY (espace_id, equipement_id),
    CONSTRAINT fk_espace_equipement_espace FOREIGN KEY (espace_id) REFERENCES espaces (id) ON DELETE CASCADE,
    CONSTRAINT fk_espace_equipement_equipement FOREIGN KEY (equipement_id) REFERENCES equipements (id)
);

CREATE INDEX ix_espace_equipement_equipement ON espace_equipement (equipement_id);
