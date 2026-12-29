import { useRef, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { messageDe } from '../api/client'
import { reservationsApi } from '../api/services'
import { LIBELLE_ETAT, type Reservation } from '../api/types'
import { useConnecte } from '../session/Session'
import { creneauEnClair } from '../temps/campus'
import { Alerte, Pastille, Succes, Texte, Vide } from './commun'

type Action = 'annuler' | 'confirmer' | 'refuser'
const LIBELLES: Record<Action, string> = { annuler: 'Annuler', confirmer: 'Confirmer', refuser: 'Refuser' }

export function TableauReservations({
  reservations, avecAuteur = false, onChange, legende,
}: {
  reservations: Reservation[]
  avecAuteur?: boolean
  onChange?: () => void
  legende: string
}) {
  const { regles } = useConnecte()
  const [edition, setEdition] = useState<{ reservation: Reservation; action: Action }>()
  const [motif, setMotif] = useState('')
  const [erreur, setErreur] = useState<string>()
  const [succes, setSucces] = useState<string>()
  const [envoi, setEnvoi] = useState(false)
  const titre = useRef<HTMLHeadingElement>(null)
  const actions = !!onChange

  function ouvrir(reservation: Reservation, action: Action) {
    setErreur(undefined)
    setSucces(undefined)
    setMotif('')
    setEdition({ reservation, action })
    requestAnimationFrame(() => titre.current?.focus())
  }

  async function valider(e: FormEvent) {
    e.preventDefault()
    if (!edition || !onChange) return
    setErreur(undefined)
    setEnvoi(true)
    try {
      const { reservation, action } = edition
      const resultat = action === 'annuler'
        ? await reservationsApi.annuler(reservation.id, motif)
        : await reservationsApi.decider(reservation.id, action === 'confirmer', motif)
      setSucces(`Demande n° ${resultat.id} mise à jour.`)
      setEdition(undefined)
      onChange()
    } catch (ex) {
      setErreur(messageDe(ex))
    } finally {
      setEnvoi(false)
    }
  }

  return (
    <>
      {succes && <Succes>{succes}</Succes>}
      {edition && (
        <form className="carte formulaire-interne bloc" onSubmit={valider} aria-label="Décision sur la réservation">
          <h3 ref={titre} tabIndex={-1}>{LIBELLES[edition.action]} la demande n° {edition.reservation.id}</h3>
          <Alerte>{erreur}</Alerte>
          <Texte libelle="Motif de la décision" required={edition.action !== 'confirmer'} maxLength={200}
            rows={2} value={motif} onChange={(e) => setMotif(e.target.value)} />
          <div className="liens">
            <button type="submit" className={`bouton ${edition.action === 'confirmer' ? 'principal' : 'danger'}`}
              disabled={envoi}>{LIBELLES[edition.action]} la demande</button>
            <button type="button" className="bouton secondaire" onClick={() => setEdition(undefined)} disabled={envoi}>Fermer</button>
          </div>
        </form>
      )}
      {!reservations.length ? <Vide>Aucune réservation.</Vide> : (
        <div className="defilement" tabIndex={0} role="region" aria-label={legende}>
          <table>
            <caption className="sr-seulement">{legende}</caption>
            <thead><tr>
              <th scope="col">Espace</th><th scope="col">Créneau (heure du campus)</th>
              {avecAuteur && <th scope="col">Demandeur</th>}
              <th scope="col">Justification</th><th scope="col">État</th>
              {actions && <th scope="col">Actions</th>}
            </tr></thead>
            <tbody>
              {reservations.map((r) => {
                const creneau = creneauEnClair(r.debut, r.fin, regles.decalages)
                return (
                  <tr key={r.id}>
                    <th scope="row"><Link to={`/espaces/${r.espace.id}`}>{r.espace.code}</Link>
                      <small className="discret ligne">{r.espace.libelle}</small></th>
                    <td>{creneau}</td>
                    {avecAuteur && <td>{r.auteur.prenom} {r.auteur.nom}
                      <small className="discret ligne">{r.auteur.courriel}</small></td>}
                    <td>{r.motif}</td>
                    <td>
                      <Pastille etat={r.statut}>{LIBELLE_ETAT[r.statut]}</Pastille>
                      {(r.motifAnnulation || r.motifDecision) && <small className="discret ligne">{r.motifAnnulation || r.motifDecision}</small>}
                    </td>
                    {actions && <td className="actions">
                      <div className="liens">
                        {r.confirmableParMoi && <button type="button" className="bouton principal"
                          aria-label={`Confirmer la demande n° ${r.id}`} onClick={() => ouvrir(r, 'confirmer')}>Confirmer</button>}
                        {r.decidableParMoi && <button type="button" className="bouton secondaire"
                          aria-label={`Refuser la demande n° ${r.id}`} onClick={() => ouvrir(r, 'refuser')}>Refuser</button>}
                        {r.annulableParMoi && <button type="button" className="bouton secondaire"
                          aria-label={`Annuler la réservation de ${r.espace.code}, ${creneau}`}
                          onClick={() => ouvrir(r, 'annuler')}>Annuler</button>}
                      </div>
                    </td>}
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}
