CREATE TABLE categories_espaces (
    id bigint GENERATED ALWAYS AS IDENTITY,
    code varchar(40) NOT NULL,
    nom varchar(100) NOT NULL,
    CONSTRAINT pk_categories_espaces PRIMARY KEY (id),
    CONSTRAINT uq_categories_espaces_code UNIQUE (code),
    CONSTRAINT ck_categories_espaces_code CHECK (code ~ '^[A-Z0-9][A-Z0-9_-]*$')
);

CREATE UNIQUE INDEX uq_categories_espaces_nom ON categories_espaces (lower(nom));

INSERT INTO categories_espaces (code, nom) VALUES
    ('SALLE_COURS', 'Salle de cours'),
    ('SALLE_MACHINES', 'Salle machines'),
    ('AMPHI', 'Amphithéâtre'),
    ('SALLE_REUNION', 'Salle de réunion'),
    ('BIBLIOTHEQUE', 'Bibliothèque'),
    ('TERRAIN', 'Terrain'),
    ('BUVETTE', 'Buvette');

CREATE TABLE batiments (
    id bigint GENERATED ALWAYS AS IDENTITY,
    nom varchar(60) NOT NULL,
    CONSTRAINT pk_batiments PRIMARY KEY (id)
);

CREATE UNIQUE INDEX uq_batiments_nom ON batiments (lower(nom));

INSERT INTO batiments (nom)
SELECT DISTINCT ON (lower(btrim(batiment))) btrim(batiment)
FROM espaces
ORDER BY lower(btrim(batiment)), batiment;

ALTER TABLE espaces
    ADD categorie_id bigint REFERENCES categories_espaces (id),
    ADD batiment_id bigint REFERENCES batiments (id),
    ADD statut varchar(20) NOT NULL DEFAULT 'ACTIF',
    ADD CONSTRAINT ck_espaces_statut CHECK (statut IN ('ACTIF', 'MAINTENANCE', 'ARCHIVE'));

UPDATE espaces e
SET categorie_id = c.id, batiment_id = b.id,
    statut = CASE WHEN e.actif THEN 'ACTIF' ELSE 'ARCHIVE' END
FROM categories_espaces c, batiments b
WHERE c.code = e.type AND lower(b.nom) = lower(btrim(e.batiment));

ALTER TABLE espaces
    ALTER COLUMN categorie_id SET NOT NULL,
    ALTER COLUMN batiment_id SET NOT NULL,
    DROP COLUMN type,
    DROP COLUMN batiment,
    DROP COLUMN actif;

CREATE INDEX ix_espaces_categorie ON espaces (categorie_id);
CREATE INDEX ix_espaces_batiment ON espaces (batiment_id);
