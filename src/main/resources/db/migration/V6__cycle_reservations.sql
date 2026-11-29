ALTER TABLE blocages ADD leve_le timestamptz;

-- Réunit les anciens blocages qui se chevauchent en conservant leurs lignes dans l'historique.
WITH ordonnes AS (
    SELECT id, espace_id, debut, fin,
           max(fin) OVER (PARTITION BY espace_id ORDER BY debut, id ROWS BETWEEN UNBOUNDED PRECEDING AND 1 PRECEDING) AS fin_precedente
    FROM blocages
), groupes AS (
    SELECT id, espace_id, debut, fin,
           sum(CASE WHEN fin_precedente IS NULL OR debut >= fin_precedente THEN 1 ELSE 0 END)
               OVER (PARTITION BY espace_id ORDER BY debut, id) AS groupe
    FROM ordonnes
), regroupes AS (
    SELECT id, first_value(id) OVER w AS premier, max(fin) OVER w AS fin_commune
    FROM groupes
    WINDOW w AS (PARTITION BY espace_id, groupe ORDER BY debut, id
                 ROWS BETWEEN UNBOUNDED PRECEDING AND UNBOUNDED FOLLOWING)
)
UPDATE blocages b
SET fin = CASE WHEN r.id = r.premier THEN r.fin_commune ELSE b.fin END,
    leve_le = CASE WHEN r.id = r.premier THEN NULL ELSE now() END
FROM regroupes r
WHERE b.id = r.id AND (b.fin <> r.fin_commune OR r.id <> r.premier);

ALTER TABLE blocages ADD CONSTRAINT ex_blocages_chevauchement
    EXCLUDE USING gist (espace_id WITH =, tstzrange(debut, fin) WITH &&)
    WHERE (leve_le IS NULL);

ALTER TABLE reservations
    DROP CONSTRAINT ck_reservations_statut,
    ALTER COLUMN statut SET DEFAULT 'EN_ATTENTE',
    ADD decide_par bigint REFERENCES utilisateurs (id),
    ADD decide_le timestamptz,
    ADD motif_decision varchar(200),
    ADD motif_annulation varchar(200),
    ADD blocage_id bigint REFERENCES blocages (id),
    ADD modifie_le timestamptz;

UPDATE reservations SET modifie_le = coalesce(annulee_le, cree_le),
    motif_annulation = CASE WHEN statut = 'ANNULEE' THEN 'Annulation enregistrée avant la mise à jour.' END;

ALTER TABLE reservations
    ALTER COLUMN modifie_le SET DEFAULT now(),
    ALTER COLUMN modifie_le SET NOT NULL,
    ADD CONSTRAINT ck_reservations_statut CHECK (statut IN ('EN_ATTENTE', 'CONFIRMEE', 'REFUSEE', 'ANNULEE')),
    ADD CONSTRAINT ck_reservations_decision CHECK (
        (statut <> 'EN_ATTENTE' OR (decide_par IS NULL AND decide_le IS NULL AND motif_decision IS NULL))
        AND (statut <> 'REFUSEE' OR (decide_le IS NOT NULL AND motif_decision IS NOT NULL))
        AND (decide_par IS NULL OR decide_le IS NOT NULL)
        AND (statut <> 'CONFIRMEE' OR decide_par IS NULL OR decide_par <> utilisateur_id)
    ),
    ADD CONSTRAINT ck_reservations_blocage CHECK (blocage_id IS NULL OR statut = 'ANNULEE'),
    ADD CONSTRAINT ck_reservations_motif_annulation CHECK ((statut = 'ANNULEE') = (motif_annulation IS NOT NULL));

CREATE INDEX ix_reservations_blocage ON reservations (blocage_id) WHERE blocage_id IS NOT NULL;
CREATE INDEX ix_reservations_attente ON reservations (espace_id, debut) WHERE statut = 'EN_ATTENTE';

CREATE TABLE notifications (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    utilisateur_id bigint NOT NULL REFERENCES utilisateurs (id),
    message varchar(255) NOT NULL,
    type_objet varchar(30) NOT NULL,
    objet_id bigint NOT NULL,
    lue boolean NOT NULL DEFAULT false,
    cree_le timestamptz NOT NULL
);

CREATE INDEX ix_notifications_utilisateur ON notifications (utilisateur_id, cree_le DESC, id DESC);
