-- Réservations d'espaces et blocages de maintenance.

-- Nécessaire pour combiner, dans une même contrainte d'exclusion, une égalité sur un bigint
-- (espace_id) et un recouvrement d'intervalles (tstzrange).
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE reservations (
    id              bigint GENERATED ALWAYS AS IDENTITY,
    espace_id       bigint       NOT NULL,
    utilisateur_id  bigint       NOT NULL,
    debut           timestamptz  NOT NULL,
    fin             timestamptz  NOT NULL,
    motif           varchar(200) NOT NULL,
    statut          varchar(20)  NOT NULL DEFAULT 'CONFIRMEE',
    cree_le         timestamptz  NOT NULL DEFAULT now(),
    annulee_le      timestamptz,
    annulee_par     bigint,

    CONSTRAINT pk_reservations PRIMARY KEY (id),
    CONSTRAINT fk_reservations_espace FOREIGN KEY (espace_id) REFERENCES espaces (id),
    CONSTRAINT fk_reservations_utilisateur FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs (id),
    CONSTRAINT fk_reservations_annulee_par FOREIGN KEY (annulee_par) REFERENCES utilisateurs (id),
    -- Deux statuts persistés seulement. « Terminée » se déduit de la date de fin à la lecture :
    -- une réservation passée reste CONFIRMEE, donc couverte par la contrainte d'exclusion ci-dessous.
    CONSTRAINT ck_reservations_statut CHECK (statut IN ('CONFIRMEE', 'ANNULEE')),
    CONSTRAINT ck_reservations_creneau CHECK (fin > debut),
    -- Les deux colonnes d'annulation sont renseignées si et seulement si la réservation est annulée.
    CONSTRAINT ck_reservations_annulation CHECK (
        (statut = 'ANNULEE') = (annulee_le IS NOT NULL)
        AND (statut = 'ANNULEE') = (annulee_par IS NOT NULL)
    ),

    -- LA RÈGLE CENTRALE : deux réservations confirmées ne se chevauchent jamais sur un même espace.
    -- tstzrange(debut, fin) est semi-ouvert [debut, fin) : une réservation qui finit à 10 h
    -- n'entre pas en conflit avec celle qui commence à 10 h.
    -- La base est le juge final : même deux transactions simultanées ne peuvent pas créer un double.
    CONSTRAINT ex_reservations_chevauchement
        EXCLUDE USING gist (espace_id WITH =, tstzrange(debut, fin) WITH &&)
        WHERE (statut = 'CONFIRMEE')
);

CREATE INDEX ix_reservations_utilisateur_debut ON reservations (utilisateur_id, debut);
CREATE INDEX ix_reservations_espace_debut ON reservations (espace_id, debut);

-- Blocage posé par un administrateur : aucune nouvelle réservation sur ce créneau.
-- Il n'annule pas les réservations déjà confirmées ; elles sont signalées à l'administrateur.
CREATE TABLE blocages (
    id         bigint GENERATED ALWAYS AS IDENTITY,
    espace_id  bigint       NOT NULL,
    debut      timestamptz  NOT NULL,
    fin        timestamptz  NOT NULL,
    motif      varchar(200) NOT NULL,
    cree_par   bigint       NOT NULL,
    cree_le    timestamptz  NOT NULL DEFAULT now(),

    CONSTRAINT pk_blocages PRIMARY KEY (id),
    CONSTRAINT fk_blocages_espace FOREIGN KEY (espace_id) REFERENCES espaces (id),
    CONSTRAINT fk_blocages_cree_par FOREIGN KEY (cree_par) REFERENCES utilisateurs (id),
    CONSTRAINT ck_blocages_creneau CHECK (fin > debut)
);

CREATE INDEX ix_blocages_espace_debut ON blocages (espace_id, debut);
