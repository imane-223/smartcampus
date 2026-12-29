import type { PeriodeDecalage } from '../api/types'

/**
 * Conversion entre instants UTC et heure du campus.
 *
 * RÈGLE : tout passe par les décalages calculés par le SERVEUR (`decalages` de
 * GET /api/reservations/regles). On n'utilise jamais le nom du fuseau avec `Intl` ni l'heure
 * locale du navigateur : le navigateur embarque ses propres données de fuseau, qui peuvent
 * contredire celles du serveur (cas vécu : retour du Maroc à GMT en septembre 2026). Les seules
 * méthodes de `Date` employées ici sont les variantes UTC, qui ne dépendent d'aucun fuseau.
 */

const MINUTE = 60_000
const JOUR = 24 * 60 * MINUTE

const JOURS = ['dimanche', 'lundi', 'mardi', 'mercredi', 'jeudi', 'vendredi', 'samedi']
const MOIS = [
  'janvier',
  'février',
  'mars',
  'avril',
  'mai',
  'juin',
  'juillet',
  'août',
  'septembre',
  'octobre',
  'novembre',
  'décembre',
]

/** Décalage du campus (minutes à ajouter à UTC) à l'instant donné. */
export function decalageA(instantMs: number, periodes: PeriodeDecalage[]): number {
  let decalage = periodes[0]?.decalageMinutes ?? 0
  for (const periode of periodes) {
    if (Date.parse(periode.aPartirDe) <= instantMs) {
      decalage = periode.decalageMinutes
    } else {
      break
    }
  }
  return decalage
}

/** Une `Date` dont les champs UTC portent l'heure du campus. À ne lire qu'avec getUTC*. */
function horlogeCampus(iso: string, periodes: PeriodeDecalage[]): Date {
  const ms = Date.parse(iso)
  return new Date(ms + decalageA(ms, periodes) * MINUTE)
}

const deux = (n: number) => String(n).padStart(2, '0')

/** Date du campus au format AAAA-MM-JJ (celui d'un champ de type date). */
export function dateCampus(iso: string, periodes: PeriodeDecalage[]): string {
  const h = horlogeCampus(iso, periodes)
  return `${h.getUTCFullYear()}-${deux(h.getUTCMonth() + 1)}-${deux(h.getUTCDate())}`
}

/** Heure du campus au format HH:mm. */
export function heureCampus(iso: string, periodes: PeriodeDecalage[]): string {
  const h = horlogeCampus(iso, periodes)
  return `${deux(h.getUTCHours())}:${deux(h.getUTCMinutes())}`
}

/**
 * Instant UTC (ISO) correspondant à une date et une heure du campus.
 * On estime d'abord le décalage, puis on le relit à l'instant obtenu : exact de part et d'autre
 * d'un changement d'heure.
 */
export function depuisCampus(date: string, heure: string, periodes: PeriodeDecalage[]): string {
  const [annee = 1970, mois = 1, jour = 1] = date.split('-').map(Number)
  const [heures = 0, minutes = 0] = heure.split(':').map(Number)
  const commeSiUtc = Date.UTC(annee, mois - 1, jour, heures, minutes)
  const estimation = commeSiUtc - decalageA(commeSiUtc, periodes) * MINUTE
  return new Date(commeSiUtc - decalageA(estimation, periodes) * MINUTE).toISOString()
}

/** « 8 h » ou « 8 h 30 », à partir de « HH:mm ». */
export function heureEnClair(hhmm: string): string {
  const [heures = 0, minutes = 0] = hhmm.split(':').map(Number)
  return minutes === 0 ? `${heures} h` : `${heures} h ${deux(minutes)}`
}

/** « mardi 17 novembre 2026 », à partir de AAAA-MM-JJ. */
export function dateEnClair(date: string): string {
  const [annee = 1970, mois = 1, jour = 1] = date.split('-').map(Number)
  const jourSemaine = new Date(Date.UTC(annee, mois - 1, jour)).getUTCDay()
  return `${JOURS[jourSemaine]} ${jour === 1 ? '1er' : jour} ${MOIS[mois - 1]} ${annee}`
}

/** « mardi 17 novembre 2026, de 10 h à 11 h 30 » (heure du campus). */
export function creneauEnClair(debut: string, fin: string, periodes: PeriodeDecalage[]): string {
  const jourDebut = dateCampus(debut, periodes)
  const jourFin = dateCampus(fin, periodes)
  const de = heureEnClair(heureCampus(debut, periodes))
  const a = heureEnClair(heureCampus(fin, periodes))
  if (jourDebut === jourFin) {
    return `${dateEnClair(jourDebut)}, de ${de} à ${a}`
  }
  return `du ${dateEnClair(jourDebut)} à ${de} au ${dateEnClair(jourFin)} à ${a}`
}

/** « de 10 h à 11 h 30 » (heure du campus). */
export function plageEnClair(debut: string, fin: string, periodes: PeriodeDecalage[]): string {
  return `de ${heureEnClair(heureCampus(debut, periodes))} à ${heureEnClair(heureCampus(fin, periodes))}`
}

/** Date du jour au campus, AAAA-MM-JJ. */
export function aujourdHui(periodes: PeriodeDecalage[], maintenantMs: number = Date.now()): string {
  return dateCampus(new Date(maintenantMs).toISOString(), periodes)
}

/** Ajoute des jours à une date AAAA-MM-JJ. */
export function ajouterJours(date: string, jours: number): string {
  const [annee = 1970, mois = 1, jour = 1] = date.split('-').map(Number)
  const d = new Date(Date.UTC(annee, mois - 1, jour) + jours * JOUR)
  return `${d.getUTCFullYear()}-${deux(d.getUTCMonth() + 1)}-${deux(d.getUTCDate())}`
}

const enMinutes = (hhmm: string) => {
  const [heures = 0, minutes = 0] = hhmm.split(':').map(Number)
  return heures * 60 + minutes
}

const enHhmm = (minutes: number) => `${deux(Math.floor(minutes / 60))}:${deux(minutes % 60)}`

/** Heures proposables entre deux bornes incluses, au pas donné : « 08:00 », « 08:15 »... */
export function heuresEntre(de: string, a: string, pasMinutes: number): string[] {
  const heures: string[] = []
  for (let m = enMinutes(de); m <= enMinutes(a); m += pasMinutes) {
    heures.push(enHhmm(m))
  }
  return heures
}

/** Ajoute des minutes à une heure « HH:mm », sans dépasser la journée. */
export function ajouterMinutes(hhmm: string, minutes: number): string {
  return enHhmm(Math.min(enMinutes(hhmm) + minutes, 24 * 60 - 1))
}

/** « +00:00 », « +01:00 » : le décalage tel qu'on l'affiche. */
export function decalageEnClair(minutes: number): string {
  const absolu = Math.abs(minutes)
  return `UTC${minutes < 0 ? '−' : '+'}${deux(Math.floor(absolu / 60))}:${deux(absolu % 60)}`
}
