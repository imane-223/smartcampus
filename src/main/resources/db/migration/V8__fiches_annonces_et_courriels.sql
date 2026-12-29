CREATE TABLE annonce_fiches (
    annonce_id bigint PRIMARY KEY REFERENCES annonces (id) ON DELETE CASCADE,
    nom varchar(160) NOT NULL,
    fichier bytea NOT NULL CHECK (octet_length(fichier) BETWEEN 8 AND 5242880)
);

ALTER TABLE notifications
    ADD courriel_a_envoyer_le timestamptz,
    ADD courriel_tentatives smallint NOT NULL DEFAULT 0,
    ADD courriel_envoye_le timestamptz,
    ADD courriel_demo boolean NOT NULL DEFAULT false;

CREATE INDEX ix_notifications_courriels ON notifications (courriel_demo, courriel_a_envoyer_le, id)
    WHERE courriel_a_envoyer_le IS NOT NULL;

CREATE TABLE chargements_demo (
    cle varchar(50) PRIMARY KEY,
    administrateur_id bigint NOT NULL REFERENCES utilisateurs (id) ON DELETE CASCADE
);
