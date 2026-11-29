CREATE TABLE niveaux (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nom varchar(80) NOT NULL UNIQUE
);

INSERT INTO niveaux (nom) VALUES
    ('À renseigner'), ('1re année API'), ('2e année API'),
    ('1re année du cycle ingénieur'), ('2e année du cycle ingénieur'),
    ('3e année du cycle ingénieur');

ALTER TABLE utilisateurs
    DROP CONSTRAINT ck_utilisateurs_domaine,
    DROP CONSTRAINT ck_utilisateurs_numero_etudiant,
    DROP CONSTRAINT ck_utilisateurs_filiere,
    DROP CONSTRAINT ck_utilisateurs_departement,
    ADD niveau_id bigint REFERENCES niveaux (id),
    ADD code_massar varchar(32),
    ADD code_enseignant varchar(32),
    ADD grade varchar(80),
    ADD specialite varchar(80),
    ADD version_session bigint NOT NULL DEFAULT 0;

ALTER TABLE utilisateurs RENAME COLUMN numero_etudiant TO numero;

-- On garde les identifiants des comptes. Si le courriel canonique est pris, on attribue
-- un alias unique que l'administrateur peut ensuite corriger dans la fiche du compte.
DO $$
DECLARE
    compte record;
    partie_locale text;
    cible text;
    suffixe int;
BEGIN
    FOR compte IN SELECT id, courriel FROM utilisateurs WHERE courriel NOT LIKE '%@usms.ma' ORDER BY id LOOP
        partie_locale := left(split_part(compte.courriel, '@', 1), 210);
        cible := partie_locale || '@usms.ma';
        suffixe := 0;
        WHILE EXISTS (SELECT 1 FROM utilisateurs WHERE courriel = cible AND id <> compte.id) LOOP
            suffixe := suffixe + 1;
            cible := partie_locale || '+historique-' || compte.id || '-' || suffixe || '@usms.ma';
        END LOOP;
        UPDATE utilisateurs SET courriel = cible, version_session = version_session + 1 WHERE id = compte.id;
    END LOOP;
END $$;

UPDATE utilisateurs SET niveau_id = (SELECT id FROM niveaux WHERE nom = 'À renseigner') WHERE role = 'ETUDIANT';
UPDATE utilisateurs SET specialite = departement WHERE role = 'ENSEIGNANT';
ALTER TABLE utilisateurs DROP COLUMN departement;
DROP INDEX uq_utilisateurs_numero_etudiant;

ALTER TABLE utilisateurs
    ADD CONSTRAINT ck_utilisateurs_domaine CHECK (courriel ~ '^[^@[:space:]]+@usms[.]ma$'),
    ADD CONSTRAINT ck_utilisateurs_profil CHECK (
        ((role = 'ETUDIANT') = (niveau_id IS NOT NULL))
        AND (role <> 'ETUDIANT' OR numero IS NOT NULL)
        AND (role = 'ETUDIANT' OR (code_massar IS NULL AND filiere IS NULL))
        AND (role = 'ENSEIGNANT' OR (code_enseignant IS NULL AND grade IS NULL AND specialite IS NULL))
        AND (role <> 'ADMINISTRATEUR' OR numero IS NULL)
    );

CREATE UNIQUE INDEX uq_utilisateurs_role_numero ON utilisateurs (role, lower(numero)) WHERE numero IS NOT NULL;
CREATE UNIQUE INDEX uq_utilisateurs_massar ON utilisateurs (lower(code_massar)) WHERE code_massar IS NOT NULL;
CREATE UNIQUE INDEX uq_utilisateurs_code_enseignant ON utilisateurs (lower(code_enseignant))
    WHERE code_enseignant IS NOT NULL;
