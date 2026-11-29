import { useId, useState, type CSSProperties, type FormEvent, type KeyboardEvent } from 'react'
import { Link } from 'react-router-dom'
import { statistiquesApi } from '../../api/services'
import { LIBELLE_ETAT, type EtatReservation, type Mesure, type Statistiques } from '../../api/types'
import { Alerte, Champ, Chargement, TitrePage, Vide, useChargement } from '../../composants/commun'
import { useConnecte } from '../../session/Session'
import { ajouterJours, aujourdHui, dateEnClair } from '../../temps/campus'
import './statistiques.css'

const nombre = new Intl.NumberFormat('fr-FR')
const pourcentage = new Intl.NumberFormat('fr-FR', { style: 'percent', maximumFractionDigits: 1 })
const jourCourt = new Intl.DateTimeFormat('fr-FR', { day: 'numeric', month: 'short', timeZone: 'UTC' })
const datePeriode = new Intl.DateTimeFormat('fr-FR', { dateStyle: 'medium', timeZone: 'UTC' })
const LIGNES_VISIBLES = 5
const JOUR_MS = 86_400_000

type Periode = { du: string; au: string }
type BarreActivite = { debut: string; fin: string; total: number }

const raccourcis = [
  { libelle: '7 derniers jours', debut: -6, fin: 0 },
  { libelle: '30 derniers jours', debut: -29, fin: 0 },
  { libelle: '90 derniers jours', debut: -89, fin: 0 },
  { libelle: '7 prochains jours', debut: 1, fin: 7 },
]
const couleursEtat: Record<EtatReservation, string> = {
  TERMINEE: '#17638a',
  CONFIRMEE: '#187768',
  EN_ATTENTE: '#b67823',
  REFUSEE: '#a12a41',
  ANNULEE: '#6a6399',
}

const dateUTC = (date: string) => new Date(`${date}T00:00:00Z`)
const dateCourte = (date: string) => jourCourt.format(dateUTC(date))
const periodeEgale = (a: Periode, b: Periode) => a.du === b.du && a.au === b.au
const libelleEtat = (valeur: string) => LIBELLE_ETAT[valeur as EtatReservation] ?? valeur
const texteRecherche = (texte: string) => texte.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLocaleLowerCase('fr-FR')

export function Synthese({ statistiques }: { statistiques: Statistiques }) {
  return (
    <div className="grille-statistiques">
      <Link className="carte carte-stat" to="/admin/reservations?statut=EN_ATTENTE"><span>Demandes en attente</span><strong>{statistiques.enAttente}</strong></Link>
      <Link className="carte carte-stat" to="/admin/reservations"><span>Réservations des 7 prochains jours</span><strong>{statistiques.prochaines}</strong></Link>
      <Link className="carte carte-stat" to="/signalements"><span>Signalements ouverts</span><strong>{statistiques.signalementsOuverts}</strong></Link>
    </div>
  )
}

function Indicateur({ libelle, valeur, precision, variante, lien }: {
  libelle: string; valeur: string; precision: string; variante: string; lien?: string
}) {
  const classe = `statistiques-indicateur carte ${variante}`
  const contenu = <><span className="statistiques-indicateur-libelle">{libelle}</span><strong>{valeur}</strong><small>{precision}</small></>
  return lien ? <Link className={classe} to={lien}>{contenu}</Link> : <div className={classe}>{contenu}</div>
}

function TableauMesures({ titre, colonne, mesures, libelle = (valeur) => valeur }: {
  titre: string; colonne: string; mesures: Mesure[]; libelle?: (valeur: string) => string
}) {
  const id = useId()
  const [etendu, setEtendu] = useState(false)
  const visibles = etendu ? mesures : mesures.slice(0, LIGNES_VISIBLES)
  return (
    <section className="statistiques-tableau carte">
      <h3>{titre}</h3>
      {!mesures.length ? <Vide>Aucune ligne à afficher.</Vide> : (
        <>
          <div className="defilement" id={id} tabIndex={0} role="region" aria-label={titre}>
            <table>
              <thead><tr><th scope="col">{colonne}</th><th className="statistiques-ligne-total" scope="col">Demandes</th></tr></thead>
              <tbody>{visibles.map((m) => (
                <tr key={m.libelle}><th scope="row">{libelle(m.libelle)}</th><td className="statistiques-ligne-total">{nombre.format(m.total)}</td></tr>
              ))}</tbody>
            </table>
          </div>
          <div className="statistiques-pied-tableau">
            <small aria-live="polite">{visibles.length} sur {mesures.length}</small>
            {mesures.length > LIGNES_VISIBLES && (
              <button type="button" className="bouton secondaire" aria-controls={id} aria-expanded={etendu}
                onClick={() => setEtendu(!etendu)}>{etendu ? 'Voir moins' : 'Voir plus'}</button>
            )}
          </div>
        </>
      )}
    </section>
  )
}

function barresActivite({ du, au, jours }: Statistiques) {
  const parDate = new Map(jours.map(({ libelle, total }) => [libelle, total]))
  const duree = (dateUTC(au).getTime() - dateUTC(du).getTime()) / JOUR_MS + 1
  const parSemaine = duree > 45
  const pas = parSemaine ? 7 : 1
  const barres: BarreActivite[] = []
  for (let i = 0; i < duree; i += pas) {
    const debut = ajouterJours(du, i)
    const fin = ajouterJours(du, Math.min(i + pas, duree) - 1)
    let total = 0
    for (let j = i; j < Math.min(i + pas, duree); j++) {
      total += parDate.get(ajouterJours(du, j)) ?? 0
    }
    barres.push({ debut, fin, total })
  }
  return { barres, parSemaine }
}

function GraphiqueActivite({ statistiques }: { statistiques: Statistiques }) {
  const { barres, parSemaine } = barresActivite(statistiques)
  const [selection, setSelection] = useState<number>()
  const pic = Math.max(1, ...barres.map((barre) => barre.total))
  const intervalle = Math.max(1, Math.ceil(pic / 3))
  const maximum = intervalle * 3
  const active = selection === undefined ? barres.find((barre) => barre.total === pic) : barres[selection]
  const indiceActif = Math.max(0, active ? barres.indexOf(active) : 0)
  const reperes = [...new Set([0, Math.floor((barres.length - 1) / 2), barres.length - 1])]

  function naviguer(e: KeyboardEvent<HTMLButtonElement>, index: number) {
    const direction = e.key === 'ArrowLeft' ? -1 : e.key === 'ArrowRight' ? 1 : 0
    if (!direction) return
    e.preventDefault()
    const suivant = direction === 1 ? e.currentTarget.nextElementSibling : e.currentTarget.previousElementSibling
    if (suivant instanceof HTMLButtonElement) {
      setSelection(index + direction)
      suivant.focus()
    }
  }

  return (
    <section className="statistiques-carte carte">
      <div className="statistiques-carte-entete">
        <div><h2>Évolution des demandes</h2><p>{parSemaine ? 'Par tranche de 7 jours' : 'Par jour'} · Date du créneau</p></div>
        <span className="statistiques-total">{nombre.format(statistiques.total)} demandes</span>
      </div>
      <div className="statistiques-activite">
        <div className="statistiques-axes" aria-hidden="true">
          {[maximum, intervalle * 2, intervalle, 0].map((n) => <span key={n}>{nombre.format(n)}</span>)}
        </div>
        <div className="statistiques-colonnes" style={{ '--colonnes': barres.length } as CSSProperties}>
          {barres.map((barre, index) => (
            <button key={barre.debut} type="button" className="statistiques-colonne" tabIndex={index === indiceActif ? 0 : -1}
              aria-label={`${dateEnClair(barre.debut)}${barre.debut === barre.fin ? '' : ` au ${dateEnClair(barre.fin)}`} · ${nombre.format(barre.total)} ${barre.total === 1 ? 'demande' : 'demandes'}`}
              aria-pressed={index === indiceActif} data-zero={barre.total === 0}
              onClick={() => setSelection(index)} onKeyDown={(e) => naviguer(e, index)}>
              <span style={{ '--niveau': `${barre.total / maximum * 100}%` } as CSSProperties} />
            </button>
          ))}
        </div>
        <div className="statistiques-reperes" aria-hidden="true">
          {reperes.map((index) => {
            const barre = barres[index]
            return barre && <span key={index}>{dateCourte(barre.debut)}</span>
          })}
        </div>
      </div>
      {active && <p className="statistiques-lecture" aria-live="polite">
        <span>{active.debut === active.fin ? dateEnClair(active.debut) : `Du ${dateCourte(active.debut)} au ${dateCourte(active.fin)}`}</span>
        <strong>{nombre.format(active.total)} {active.total === 1 ? 'demande' : 'demandes'}</strong>
      </p>}
    </section>
  )
}

function GraphiqueEtats({ etats, total }: { etats: Mesure[]; total: number }) {
  const [choix, setChoix] = useState<string>()
  const actif = etats.find((etat) => etat.libelle === choix)
  let cumul = 0
  const segments = etats.map((etat) => {
    const debut = cumul
    cumul += etat.total / total * 100
    const couleur = couleursEtat[etat.libelle as EtatReservation] ?? '#67778b'
    return { ...etat, debut, fin: cumul, couleur }
  })
  const anneau = segments.length === 1 ? segments[0]?.couleur : `conic-gradient(${segments.map((segment, i) =>
    `${!actif || actif.libelle === segment.libelle ? segment.couleur : '#e2ebf2'} ${segment.debut}% ${i === segments.length - 1 ? 100 : segment.fin}%`
  ).join(', ')})`
  return (
    <section className="statistiques-carte carte">
      <div className="statistiques-carte-entete"><div><h2>Demandes par état</h2><p>Répartition sur la période</p></div></div>
      <div className="statistiques-repartition">
        <div className="statistiques-anneau" style={{ '--anneau': anneau } as CSSProperties}>
          <div className="statistiques-anneau-centre" aria-live="polite">
            <strong>{nombre.format(actif?.total ?? total)}</strong>
            <small>{actif ? libelleEtat(actif.libelle) : 'Demandes'}</small>
          </div>
        </div>
        <ul className="statistiques-legende" aria-label="États des demandes">
          {segments.map((etat) => <li key={etat.libelle}>
            <button type="button" className="statistiques-etat" aria-pressed={choix === etat.libelle}
              onClick={() => setChoix(choix === etat.libelle ? undefined : etat.libelle)}>
              <span className="statistiques-point" style={{ '--serie': etat.couleur } as CSSProperties} aria-hidden="true" />
              <span>{libelleEtat(etat.libelle)}</span>
              <strong>{nombre.format(etat.total)}</strong><small>{pourcentage.format(etat.total / total)}</small>
            </button>
          </li>)}
        </ul>
      </div>
    </section>
  )
}

function Analyses({ statistiques }: { statistiques: Statistiques }) {
  const [recherche, setRecherche] = useState('')
  const terme = texteRecherche(recherche.trim())
  const salles = statistiques.salles.filter((salle) => texteRecherche(salle.libelle).includes(terme))
  const classement = salles.slice(0, LIGNES_VISIBLES)
  const maxSalles = Math.max(1, ...classement.map((salle) => salle.total))
  return (
    <>
      <div className="statistiques-graphiques">
        <GraphiqueActivite statistiques={statistiques} />
        <GraphiqueEtats etats={statistiques.etats} total={statistiques.total} />
      </div>
      <section className="statistiques-salles statistiques-carte carte">
        <div className="statistiques-carte-entete">
          <div><h2>Salles les plus demandées</h2><p>{salles.length} {salles.length === 1 ? 'salle avec des demandes' : 'salles avec des demandes'}</p></div>
          <Champ libelle="Rechercher une salle" type="search" value={recherche}
            placeholder="Code ou nom de salle" onChange={(e) => setRecherche(e.target.value)} />
        </div>
        {!classement.length ? <Vide>Aucune salle ne correspond à la recherche.</Vide> : (
          <ol className="statistiques-classement">
            {classement.map((salle) => <li className="statistiques-salle" key={salle.libelle}>
              <div className="statistiques-salle-libelle"><span>{salle.libelle}</span><strong>{nombre.format(salle.total)}</strong></div>
              <div className="statistiques-barre" aria-hidden="true"><span style={{ '--niveau': `${salle.total / maxSalles * 100}%` } as CSSProperties} /></div>
            </li>)}
          </ol>
        )}
      </section>
      <section className="statistiques-details" aria-label="Données détaillées">
        <h2>Données détaillées</h2>
        <div className="deux-colonnes">
          <TableauMesures titre="Détail par jour" colonne="Date" mesures={statistiques.jours} libelle={dateEnClair} />
          <TableauMesures key={terme} titre="Détail par salle" colonne="Salle" mesures={salles} />
          <TableauMesures titre="Détail par état" colonne="État" mesures={statistiques.etats} libelle={libelleEtat} />
        </div>
      </section>
    </>
  )
}

export function AdminStatistiques() {
  const { regles } = useConnecte()
  const jour = aujourdHui(regles.decalages)
  const [dates, setDates] = useState<Periode>({ du: ajouterJours(jour, -29), au: jour })
  const [filtre, setFiltre] = useState(dates)
  const [erreurPeriode, setErreurPeriode] = useState<string>()
  const statistiques = useChargement(() => statistiquesApi.lire(filtre.du, filtre.au), `${filtre.du}/${filtre.au}`)
  const donnees = statistiques.donnees && periodeEgale(statistiques.donnees, filtre) ? statistiques.donnees : undefined

  function appliquer(periode: Periode) {
    if ((dateUTC(periode.au).getTime() - dateUTC(periode.du).getTime()) / JOUR_MS > 365) {
      setErreurPeriode('Choisissez une période de 366 jours maximum.')
      return
    }
    setErreurPeriode(undefined)
    if (periodeEgale(periode, filtre)) statistiques.recharger()
    else setFiltre(periode)
  }

  function filtrer(e: FormEvent) {
    e.preventDefault()
    appliquer(dates)
  }

  return (
    <div className="statistiques">
      <div className="statistiques-entete">
        <TitrePage sousTitre="Suivez les réservations et l’activité des espaces du campus.">Tableau de bord</TitrePage>
        {donnees && <div className="statistiques-export">
          <span className="statistiques-periode">{datePeriode.formatRange(dateUTC(donnees.du), dateUTC(donnees.au))}</span>
          <a href={statistiquesApi.lienExport(donnees.du, donnees.au)} className="bouton secondaire">Exporter le CSV</a>
        </div>}
      </div>
      <form className="statistiques-filtres carte" onSubmit={filtrer}>
        <div className="statistiques-filtres-titre"><h2>Période des statistiques</h2><p>Filtre les demandes selon la date du créneau.</p></div>
        <div className="statistiques-raccourcis" role="group" aria-label="Périodes rapides">
          {raccourcis.map((option) => {
            const periode = { du: ajouterJours(jour, option.debut), au: ajouterJours(jour, option.fin) }
            return <button key={option.libelle} type="button" className="bouton secondaire"
              aria-pressed={periodeEgale(filtre, periode)} onClick={() => {
                setDates(periode)
                appliquer(periode)
              }}>{option.libelle}</button>
          })}
        </div>
        <div className="statistiques-dates">
          <Champ libelle="Du" type="date" required value={dates.du} max={dates.au} onChange={(e) => {
            setDates({ ...dates, du: e.target.value })
            setErreurPeriode(undefined)
          }} />
          <Champ libelle="Au" type="date" required value={dates.au} min={dates.du} onChange={(e) => {
            setDates({ ...dates, au: e.target.value })
            setErreurPeriode(undefined)
          }} />
          <button type="submit" className="bouton principal">Appliquer la période</button>
        </div>
        <Alerte>{erreurPeriode}</Alerte>
      </form>
      <Alerte>{statistiques.erreur}</Alerte>
      {!donnees && !statistiques.erreur && <Chargement libelle="Chargement des statistiques…" />}
      {donnees && (
        <>
          <section className="statistiques-indicateurs" aria-label="Indicateurs">
            <Indicateur variante="stat-volume" libelle="Demandes" valeur={nombre.format(donnees.total)} precision="Période sélectionnée" />
            <Indicateur variante="stat-attente" libelle="Demandes en attente" valeur={nombre.format(donnees.enAttente)}
              precision="Toutes périodes" lien="/admin/reservations?statut=EN_ATTENTE" />
            <Indicateur variante="stat-prochaines" libelle="Réservations confirmées" valeur={nombre.format(donnees.prochaines)}
              precision="7 prochains jours" lien="/admin/reservations" />
            <Indicateur variante="stat-signalements" libelle="Signalements ouverts" valeur={nombre.format(donnees.signalementsOuverts)}
              precision="En cours de traitement inclus" lien="/signalements" />
            <Indicateur variante="stat-refus" libelle="Taux de refus" valeur={donnees.tauxRefus === null ? '—' : pourcentage.format(donnees.tauxRefus / 100)}
              precision={donnees.tauxRefus === null ? 'Aucune demande traitée' : 'Demandes traitées sur la période'} />
          </section>
          {donnees.total > 0
            ? <Analyses key={`${donnees.du}/${donnees.au}`} statistiques={donnees} />
            : <Vide>Aucune demande sur cette période. Choisissez d’autres dates pour consulter les graphiques.</Vide>}
        </>
      )}
    </div>
  )
}
