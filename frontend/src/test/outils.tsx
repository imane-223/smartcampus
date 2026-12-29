import { render } from '@testing-library/react'
import type { ReactElement } from 'react'
import { MemoryRouter } from 'react-router-dom'
import { vi } from 'vitest'
import type { Espace, Regles, Reservation, Utilisateur } from '../api/types'
import { FournisseurSession } from '../session/Session'

export const SALMA: Utilisateur = {
  id: 3,
  courriel: 'salma.bennani@usms.ma',
  prenom: 'Salma',
  nom: 'Bennani',
  role: 'ETUDIANT',
  changerMotDePasse: false,
}

export const ADMIN: Utilisateur = { ...SALMA, id: 1, courriel: 'admin@usms.ma', prenom: 'Nadia', nom: 'Tazi', role: 'ADMINISTRATEUR' }

/** Règles telles que le serveur les sert. Le campus est ici à UTC+1, pour que toute confusion avec UTC se voie. */
export const REGLES: Regles = {
  fuseau: 'Africa/Casablanca',
  decalageMinutes: 60,
  decalages: [{ aPartirDe: '2020-01-01T00:00:00Z', decalageMinutes: 60 }],
  dureeMinMinutes: 30,
  granulariteMinutes: 15,
  dureeMaxMinutes: 120,
  horizonJours: 30,
  delaiDemandeMinutes: 480,
  delaiAnnulationMinutes: 1440,
  ouverture: '08:00',
  fermeture: '20:00',
  joursOuverts: ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'],
}

export const SALLE: Espace = {
  id: 1,
  code: 'A101',
  libelle: 'Salle de cours A101',
  type: 'SALLE_COURS',
  categorieId: 1,
  categorie: 'Salle de cours',
  capacite: 40,
  batiment: 'Bâtiment A',
  batimentId: 1,
  etage: 1,
  actif: true,
  statut: 'ACTIF',
  equipements: [{ id: 1, code: 'VIDEOPROJECTEUR', libelle: 'Vidéoprojecteur' }],
  reservableParMoi: true,
  motifNonReservable: null,
}

export const AMPHI: Espace = {
  ...SALLE,
  id: 7,
  code: 'AMPHI-1',
  libelle: 'Amphithéâtre Ibn Khaldoun',
  type: 'AMPHI',
  categorieId: 3,
  categorie: 'Amphithéâtre',
  capacite: 250,
}

export function reservation(surcharge: Partial<Reservation> = {}): Reservation {
  return {
    id: 10,
    espace: { id: 1, code: 'A101', libelle: 'Salle de cours A101', type: 'SALLE_COURS', categorie: 'Salle de cours' },
    auteur: { id: 3, prenom: 'Salma', nom: 'Bennani', courriel: 'salma.bennani@usms.ma' },
    debut: '2026-11-17T09:00:00Z',
    fin: '2026-11-17T10:00:00Z',
    motif: 'Révision',
    statut: 'CONFIRMEE',
    creeLe: '2026-11-16T09:00:00Z',
    annuleeLe: null,
    annuleeParUnAdministrateur: false,
    annulableParMoi: true,
    motifAnnulation: null,
    motifDecision: null,
    decideLe: null,
    decidableParMoi: false,
    confirmableParMoi: false,
    ...surcharge,
  }
}

export interface Appel {
  methode: string
  chemin: string
  recherche: URLSearchParams
  corps: unknown
  enTetes: Record<string, string>
}

type Reponse = { status?: number; corps?: unknown } | ((appel: Appel) => { status?: number; corps?: unknown })

export const erreurApi = (status: number, code: string, message: string, extra: object = {}) => ({
  status,
  corps: { status, code, message, path: '/api', timestamp: '2026-11-16T09:00:00Z', ...extra },
})

/**
 * Remplace fetch par une table de routes « MÉTHODE /chemin ». Toute requête non prévue fait
 * échouer le test, et chaque appel est enregistré pour vérifier ce qui part réellement.
 */
export function simulerApi(routes: Record<string, Reponse>) {
  const appels: Appel[] = []
  const table: Record<string, Reponse> = {
    'GET /api/auth/csrf': () => {
      document.cookie = 'XSRF-TOKEN=jeton-de-test; path=/'
      return { status: 204 }
    },
    ...routes,
  }
  vi.stubGlobal(
    'fetch',
    vi.fn(async (entree: string | URL, init: RequestInit = {}) => {
      const url = new URL(String(entree), 'http://localhost')
      const appel: Appel = {
        methode: (init.method ?? 'GET').toUpperCase(),
        chemin: url.pathname,
        recherche: url.searchParams,
        corps: init.body ? JSON.parse(String(init.body)) : undefined,
        enTetes: (init.headers ?? {}) as Record<string, string>,
      }
      appels.push(appel)
      const route = table[`${appel.methode} ${appel.chemin}`]
      if (!route) {
        throw new Error(`Requête non prévue par le test : ${appel.methode} ${appel.chemin}`)
      }
      const { status = 200, corps } = typeof route === 'function' ? route(appel) : route
      return new Response(corps === undefined ? null : JSON.stringify(corps), {
        status,
        headers: { 'Content-Type': 'application/json' },
      })
    }),
  )
  return {
    appels,
    vers: (methode: string, chemin: string) => appels.filter((a) => a.methode === methode && a.chemin === chemin),
  }
}

/** Routes d'une session ouverte pour l'utilisateur donné. */
export const sessionDe = (utilisateur: Utilisateur, regles: Regles = REGLES): Record<string, Reponse> => ({
  'GET /api/auth/me': { corps: utilisateur },
  'GET /api/reservations/regles': { corps: regles },
})

export const SANS_SESSION: Record<string, Reponse> = {
  'GET /api/auth/me': erreurApi(401, 'NON_AUTHENTIFIE', 'Authentification requise.'),
}

export const CATALOGUE: Record<string, Reponse> = {
  'GET /api/categories-espaces': { corps: [
    { id: 1, code: 'SALLE_COURS', nom: 'Salle de cours' },
    { id: 3, code: 'AMPHI', nom: 'Amphithéâtre' },
  ] },
  'GET /api/batiments': { corps: [{ id: 1, nom: 'Bâtiment A' }, { id: 3, nom: 'Bâtiment C' }] },
  'GET /api/equipements': { corps: [
    { id: 1, code: 'VIDEOPROJECTEUR', libelle: 'Vidéoprojecteur' },
    { id: 2, code: 'TABLEAU_BLANC', libelle: 'Tableau blanc' },
  ] },
}

/** Rend un composant avec le routeur et la session, à l'adresse donnée. */
export function rendre(ui: ReactElement, adresse = '/') {
  return render(
    <MemoryRouter initialEntries={[adresse]}>
      <FournisseurSession>{ui}</FournisseurSession>
    </MemoryRouter>,
  )
}
