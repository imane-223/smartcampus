-- Les données d'exemple déjà chargées portaient la mention « [Démo] », visible dans l'interface.
UPDATE reservations SET motif = substr(motif, 8) WHERE motif LIKE '[Démo] _%';
UPDATE signalements SET titre = substr(titre, 8) WHERE titre LIKE '[Démo] _%';
UPDATE annonces SET titre = substr(titre, 8) WHERE titre LIKE '[Démo] _%';
UPDATE notifications SET message = replace(message, '[Démo] ', '') WHERE message LIKE '%[Démo] %';

UPDATE utilisateurs SET code_enseignant = 'ENS-2026-01'
WHERE code_enseignant = 'ENS-DEMO-01'
  AND NOT EXISTS (SELECT 1 FROM utilisateurs a WHERE lower(a.code_enseignant) = 'ens-2026-01');
UPDATE utilisateurs SET code_massar = 'R130000001'
WHERE code_massar = 'DEMO0001'
  AND NOT EXISTS (SELECT 1 FROM utilisateurs a WHERE lower(a.code_massar) = 'r130000001');
UPDATE utilisateurs SET code_massar = 'R130000002'
WHERE code_massar = 'DEMO0002'
  AND NOT EXISTS (SELECT 1 FROM utilisateurs a WHERE lower(a.code_massar) = 'r130000002');
