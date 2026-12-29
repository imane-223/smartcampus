import { useState, type FormEvent } from 'react'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { ErreurApi, messageDe } from '../api/client'
import { espacesApi, reservationsApi } from '../api/services'
import type { CreneauOccupe, Espace, Regles, Reservation } from '../api/types'
import { StatutEspacePastille } from '../composants/ChampsEspaces'
import { Alerte, Champ, Chargement, Pastille, Succes, TitrePage, useChargement } from '../composants/commun'
import { SaisieCreneau, type Creneau } from '../composants/SaisieCreneau'
import { useConnecte } from '../session/Session'
import { ajouterJours, aujourdHui, creneauEnClair, dateEnClair, depuisCampus, plageEnClair } from '../temps/campus'

export function FicheEspace() {
  const { id } = useParams()
  const espace = useChargement(() => espacesApi.consulter(Number(id)), `espace-${id}`)

  if (espace.erreur) {
    return (
      <>
        <TitrePage>Espace introuvable</TitrePage>
        <Alerte>{espace.erreur}</Alerte>
        <p>
          <Link to="/espaces">Retour aux espaces</Link>
        </p>
      </>
    )
  }
  if (!espace.donnees) {
    return <Chargement />
  }
  return <Fiche espace={espace.donnees} />
}

function Fiche({ espace }: { espace: Espace }) {
  const { regles, utilisateur } = useConnecte()
  const [parametres] = useSearchParams()
  const [creneau, setCreneau] = useState<Creneau>({
    date: parametres.get('date') ?? aujourdHui(regles.decalages),
    debut: parametres.get('debut') ?? '',
    fin: parametres.get('fin') ?? '',
  })
  const [motif, setMotif] = useState('')
  const [erreur, setErreur] = useState<ErreurApi | string>()
  const [envoi, setEnvoi] = useState(false)
  const [creee, setCreee] = useState<Reservation>()

  // Ce qui occupe déjà l'espace le jour choisi, de minuit à minuit en heure du campus.
  const occupes = useChargement(
    () =>
      creneau.date
        ? espacesApi.creneauxOccupes(
            espace.id,
            depuisCampus(creneau.date, '00:00', regles.decalages),
            depuisCampus(ajouterJours(creneau.date, 1), '00:00', regles.decalages),
          )
        : Promise.resolve([]),
    `${espace.id}-${creneau.date}`,
  )

  async function reserver(evenement: FormEvent) {
    evenement.preventDefault()
    setErreur(undefined)
    setCreee(undefined)
    if (!creneau.date || !creneau.debut || !creneau.fin) {
      setErreur('Indiquez la date, le début et la fin du créneau.')
      return
    }
    setEnvoi(true)
    try {
      const reservation = await reservationsApi.creer({
        espaceId: espace.id,
        debut: depuisCampus(creneau.date, creneau.debut, regles.decalages),
        fin: depuisCampus(creneau.date, creneau.fin, regles.decalages),
        motif,
      })
      setCreee(reservation)
      setMotif('')
      setCreneau({ ...creneau, debut: '', fin: '' })
    } catch (e) {
      setErreur(e instanceof ErreurApi ? e : messageDe(e))
    } finally {
      setEnvoi(false)
      occupes.recharger()
    }
  }

  const erreurApi = erreur instanceof ErreurApi ? erreur : undefined
  const messageGlobal = typeof erreur === 'string' ? erreur : erreurApi && erreurApi.champs.length === 0 ? erreurApi.message : undefined

  return (
    <>
      <p>
        <Link to="/espaces">← Tous les espaces</Link>
      </p>
      <div className="en-tete-actions">
        <TitrePage sousTitre={espace.libelle}>{espace.code}</TitrePage>
        {utilisateur.role !== 'ADMINISTRATEUR' && <Link className="bouton secondaire" to={`/signalements?espace=${espace.id}`}>Signaler un problème</Link>}
      </div>

      <div className="deux-colonnes">
        <section aria-labelledby="titre-caracteristiques" className="carte">
          <h2 id="titre-caracteristiques">Caractéristiques</h2>
          <dl className="description">
            <dt>Type</dt>
            <dd>{espace.categorie}</dd>
            <dt>État</dt>
            <dd><StatutEspacePastille statut={espace.statut} /></dd>
            <dt>Capacité</dt>
            <dd>{espace.capacite} places</dd>
            <dt>Emplacement</dt>
            <dd>
              {espace.batiment}, {espace.etage === 0 ? 'rez-de-chaussée' : `étage ${espace.etage}`}
            </dd>
            <dt>Équipements</dt>
            <dd>{espace.equipements.length ? espace.equipements.map((e) => e.libelle).join(', ') : 'Aucun'}</dd>
          </dl>

          <h2 id="titre-occupation">Disponibilités</h2>
          {!espace.reservableParMoi && (
            <Champ libelle="Date" type="date" value={creneau.date}
              onChange={(e) => setCreneau({ ...creneau, date: e.target.value })} />
          )}
          <Alerte>{occupes.erreur}</Alerte>
          {creneau.date && <p className="discret">{dateEnClair(creneau.date)} · heure du campus</p>}
          {occupes.enCours && <Chargement libelle="Chargement du planning…" />}
          {!occupes.enCours && !occupes.erreur && occupes.donnees && creneau.date && (
            <Planning date={creneau.date} occupes={occupes.donnees} espace={espace} regles={regles} />
          )}
        </section>

        <section aria-labelledby="titre-reserver" className="carte">
          <h2 id="titre-reserver">Demander une réservation</h2>
          {!espace.reservableParMoi ? (
            // Le motif vient du serveur : c'est exactement celui qui serait opposé à la création.
            <p className="message message-info">{espace.motifNonReservable}</p>
          ) : (
            <form onSubmit={reserver} noValidate>
              <p className="aide">L’administration doit confirmer la demande pour vous attribuer le créneau.</p>
              {creee && (
                <Succes>
                  Demande envoyée pour le {creneauEnClair(creee.debut, creee.fin, regles.decalages)}.{' '}
                  <Link to="/reservations">Voir mes réservations</Link>
                </Succes>
              )}
              <Alerte>{messageGlobal}</Alerte>
              <SaisieCreneau
                regles={regles}
                valeur={creneau}
                onChange={setCreneau}
                erreurs={{ debut: erreurApi?.champ('debut'), fin: erreurApi?.champ('fin') }}
              />
              <Champ
                libelle="Justification"
                name="motif"
                required
                maxLength={200}
                value={motif}
                onChange={(e) => setMotif(e.target.value)}
                erreur={erreurApi?.champ('motif')}
                aide="Par exemple : révision, réunion de projet, cours de rattrapage."
              />
              <button type="submit" className="bouton principal" disabled={envoi}>
                {envoi ? 'Envoi…' : 'Envoyer la demande'}
              </button>
            </form>
          )}
        </section>
      </div>
    </>
  )
}

const SEMAINE = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'] as const

function Planning({ date, occupes, espace, regles }: {
  date: string; occupes: CreneauOccupe[]; espace: Espace; regles: Regles
}) {
  const jour = SEMAINE[new Date(date + 'T12:00:00Z').getUTCDay()]
  const ouverture = depuisCampus(date, regles.ouverture, regles.decalages)
  const fermeture = depuisCampus(date, regles.fermeture, regles.decalages)
  const debutJour = depuisCampus(date, '00:00', regles.decalages)
  const finJour = depuisCampus(ajouterJours(date, 1), '00:00', regles.decalages)
  const ouvert = espace.reservableParMoi && !!jour && regles.joursOuverts.includes(jour)
  const libres: { debut: string; fin: string }[] = []
  let curseur = Date.parse(ouverture)
  for (const occupe of occupes) {
    const debut = Math.min(Date.parse(occupe.debut), Date.parse(fermeture))
    if (ouvert && debut > curseur) {
      libres.push({ debut: new Date(curseur).toISOString(), fin: new Date(debut).toISOString() })
    }
    curseur = Math.max(curseur, Date.parse(occupe.fin))
  }
  if (ouvert && curseur < Date.parse(fermeture)) {
    libres.push({ debut: new Date(curseur).toISOString(), fin: fermeture })
  }
  const planning = [
    ...libres.map((c) => ({ ...c, etat: 'ACTIF', libelle: 'Libre', detail: null })),
    ...occupes.map((c) => ({
      debut: Date.parse(c.debut) < Date.parse(debutJour) ? debutJour : c.debut,
      fin: Date.parse(c.fin) > Date.parse(finJour) ? finJour : c.fin,
      etat: c.nature === 'BLOCAGE' ? 'MAINTENANCE' : 'TERMINEE',
      libelle: c.nature === 'BLOCAGE' ? 'Bloqué' : 'Occupé',
      detail: c.nature === 'BLOCAGE' ? c.motif : c.aMoi ? 'Votre réservation' : c.auteur,
    })),
  ].sort((a, b) => Date.parse(a.debut) - Date.parse(b.debut))

  return (
    <>
      {!ouvert && <p className="vide">Aucun créneau réservable ce jour.</p>}
      <ul className="creneaux" aria-labelledby="titre-occupation">
        {planning.map((c, index) => (
          <li key={`${c.debut}-${c.etat}-${index}`}>
            <Pastille etat={c.etat}>{c.libelle}</Pastille>{' '}
            <strong>{plageEnClair(c.debut, c.fin, regles.decalages)}</strong>
            {c.detail && <span className="discret"> · {c.detail}</span>}
          </li>
        ))}
      </ul>
    </>
  )
}
