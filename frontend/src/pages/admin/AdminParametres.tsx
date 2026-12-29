import { useState, type FormEvent } from 'react'
import { messageDe } from '../../api/client'
import { parametresApi } from '../../api/services'
import type { JourSemaine, ParametresReservation } from '../../api/types'
import { Alerte, Champ, Chargement, Succes, TitrePage, useChargement } from '../../composants/commun'
import { useSession } from '../../session/Session'

const JOURS: Record<JourSemaine, string> = {
  MONDAY: 'Lundi', TUESDAY: 'Mardi', WEDNESDAY: 'Mercredi', THURSDAY: 'Jeudi',
  FRIDAY: 'Vendredi', SATURDAY: 'Samedi', SUNDAY: 'Dimanche',
}

const NOMBRES = [
  ['delaiDemandeMinutes', 'Préavis de demande (minutes)', 0],
  ['delaiAnnulationMinutes', 'Préavis d’annulation (minutes)', 0],
  ['horizonJours', 'Horizon (jours)', 1],
  ['granulariteMinutes', 'Pas entre les horaires (minutes)', 1],
  ['dureeMinMinutes', 'Durée minimale (minutes)', 1],
  ['maxEtudiantMinutes', 'Durée maximale étudiant (minutes)', 1],
  ['maxEnseignantMinutes', 'Durée maximale enseignant (minutes)', 1],
  ['maxAdminMinutes', 'Durée maximale administrateur (minutes)', 1],
] as const

export function AdminParametres() {
  const parametres = useChargement(parametresApi.lire, 'parametres')
  return (
    <>
      <TitrePage sousTitre="Les changements s’appliquent aux prochaines demandes.">Paramètres de réservation</TitrePage>
      <Alerte>{parametres.erreur}</Alerte>
      {parametres.enCours && !parametres.donnees && <Chargement />}
      {parametres.donnees && <Formulaire init={parametres.donnees} />}
    </>
  )
}

function Formulaire({ init }: { init: ParametresReservation }) {
  const { actualiserRegles } = useSession()
  const [saisie, setSaisie] = useState(init)
  const [erreur, setErreur] = useState<string>()
  const [succes, setSucces] = useState(false)
  const [envoi, setEnvoi] = useState(false)

  async function enregistrer(e: FormEvent) {
    e.preventDefault()
    setErreur(undefined)
    setSucces(false)
    setEnvoi(true)
    try {
      setSaisie(await parametresApi.modifier(saisie))
      setSucces(true)
      await actualiserRegles()
    } catch (ex) {
      setErreur(messageDe(ex))
    } finally {
      setEnvoi(false)
    }
  }

  return (
    <form onSubmit={enregistrer} className="carte">
      {succes && <Succes>Paramètres enregistrés.</Succes>}
      <Alerte>{erreur}</Alerte>
      <fieldset>
        <legend>Horaires du campus</legend>
        <div className="grille-filtres">
          <Champ libelle="Ouverture" type="time" required value={saisie.ouverture}
            onChange={(e) => setSaisie({ ...saisie, ouverture: e.target.value })} />
          <Champ libelle="Fermeture" type="time" required value={saisie.fermeture}
            onChange={(e) => setSaisie({ ...saisie, fermeture: e.target.value })} />
        </div>
        <div className="cases">
          {(Object.entries(JOURS) as [JourSemaine, string][]).map(([jour, nom]) =>
            <label key={jour}><input type="checkbox" checked={saisie.joursOuverts.includes(jour)}
              onChange={(e) => setSaisie({ ...saisie, joursOuverts: e.target.checked
                ? [...saisie.joursOuverts, jour] : saisie.joursOuverts.filter((item) => item !== jour) })} /> {nom}</label>)}
        </div>
      </fieldset>
      <fieldset>
        <legend>Préavis et limites</legend>
        <div className="grille-filtres">
          {NOMBRES.map(([cle, libelle, min]) =>
            <Champ key={cle} libelle={libelle} required type="number" min={min} value={saisie[cle]}
              onChange={(e) => setSaisie({ ...saisie, [cle]: Number(e.target.value) })} />)}
        </div>
      </fieldset>
      <button type="submit" className="bouton principal" disabled={envoi}>Enregistrer les paramètres</button>
    </form>
  )
}
