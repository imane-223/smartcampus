import type { Regles } from '../api/types'
import { ajouterJours, ajouterMinutes, aujourdHui, depuisCampus, heureEnClair, heuresEntre } from '../temps/campus'
import { Champ, Liste } from './commun'

export interface Creneau {
  date: string
  debut: string
  fin: string
}

/**
 * Date, heure de début et heure de fin, en heure du campus. Les listes ne proposent que des
 * heures conformes aux règles reçues du serveur (ouverture, pas, durées) : c'est un guide de
 * saisie, pas un contrôle. Le serveur reste seul juge.
 */
export function SaisieCreneau({
  regles,
  valeur,
  onChange,
  facultatif = false,
  erreurs = {},
}: {
  regles: Regles
  valeur: Creneau
  onChange: (creneau: Creneau) => void
  facultatif?: boolean
  erreurs?: { debut?: string; fin?: string }
}) {
  const jour = aujourdHui(regles.decalages)
  const delai = (regles.delaiDemandeMinutes ?? 0) * 60_000
  const maintenant = Date.now()
  const debuts = heuresEntre(
    regles.ouverture,
    ajouterMinutes(regles.fermeture, -regles.dureeMinMinutes),
    regles.granulariteMinutes,
  ).filter((heure) => facultatif || !valeur.date
    || Date.parse(depuisCampus(valeur.date, heure, regles.decalages)) >= maintenant + delai)
  const finMax = valeur.debut
    ? [ajouterMinutes(valeur.debut, regles.dureeMaxMinutes), regles.fermeture].sort()[0]!
    : regles.fermeture
  const fins = valeur.debut
    ? heuresEntre(ajouterMinutes(valeur.debut, regles.dureeMinMinutes), finMax, regles.granulariteMinutes)
    : []

  function changerDebut(debut: string) {
    // La fin proposée suit le début : une heure plus tard si possible, sinon la plus proche.
    const possibles = debut
      ? heuresEntre(
          ajouterMinutes(debut, regles.dureeMinMinutes),
          [ajouterMinutes(debut, regles.dureeMaxMinutes), regles.fermeture].sort()[0]!,
          regles.granulariteMinutes,
        )
      : []
    const souhaitee = debut ? ajouterMinutes(debut, 60) : ''
    const fin = possibles.includes(valeur.fin)
      ? valeur.fin
      : possibles.includes(souhaitee)
        ? souhaitee
        : (possibles[possibles.length - 1] ?? '')
    onChange({ ...valeur, debut, fin })
  }

  return (
    <div className="grille-creneau">
      <Champ
        libelle="Date"
        type="date"
        name="date"
        required={!facultatif}
        min={facultatif ? jour : aujourdHui(regles.decalages, maintenant + delai)}
        max={ajouterJours(jour, regles.horizonJours)}
        value={valeur.date}
        onChange={(e) => {
          const date = e.target.value
          const tropTot = !facultatif && date && valeur.debut
            && Date.parse(depuisCampus(date, valeur.debut, regles.decalages)) < maintenant + delai
          onChange({ date, debut: tropTot ? '' : valeur.debut, fin: tropTot ? '' : valeur.fin })
        }}
      />
      <Liste
        libelle="Début"
        name="debut"
        required={!facultatif}
        value={valeur.debut}
        onChange={(e) => changerDebut(e.target.value)}
        erreur={erreurs.debut}
      >
        <option value="">{facultatif ? 'Indifférent' : 'Choisir…'}</option>
        {debuts.map((h) => (
          <option key={h} value={h}>
            {heureEnClair(h)}
          </option>
        ))}
      </Liste>
      <Liste
        libelle="Fin"
        name="fin"
        required={!facultatif}
        disabled={!valeur.debut}
        value={valeur.fin}
        onChange={(e) => onChange({ ...valeur, fin: e.target.value })}
        erreur={erreurs.fin}
      >
        <option value="">{valeur.debut ? 'Choisir…' : '—'}</option>
        {fins.map((h) => (
          <option key={h} value={h}>
            {heureEnClair(h)}
          </option>
        ))}
      </Liste>
    </div>
  )
}

export const creneauComplet = (c: Creneau) => Boolean(c.date && c.debut && c.fin)
