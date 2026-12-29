import type { ErreurChamp } from './types'

/**
 * Erreur renvoyée par l'API, au format commun (docs/conventions.md, section 5).
 * Le code est stable : c'est lui qu'on teste, jamais le message.
 */
export class ErreurApi extends Error {
  readonly status: number
  readonly code: string
  readonly champs: ErreurChamp[]
  readonly retryAt: string | null

  constructor(status: number, code: string, message: string, champs: ErreurChamp[] = [], retryAt: string | null = null) {
    super(message)
    this.name = 'ErreurApi'
    this.status = status
    this.code = code
    this.champs = champs
    this.retryAt = retryAt
  }

  /** Message d'erreur du champ donné, s'il y en a un. */
  champ(nom: string): string | undefined {
    return this.champs.find((c) => c.field === nom)?.message
  }
}

const COOKIE_CSRF = 'XSRF-TOKEN'
const EN_TETE_CSRF = 'X-XSRF-TOKEN'

type Ecouteur = () => void
const ecouteursSessionPerdue = new Set<Ecouteur>()

/** Prévenu quand l'API répond 401 en dehors de la connexion : la session a expiré. */
export function surSessionPerdue(ecouteur: Ecouteur): () => void {
  ecouteursSessionPerdue.add(ecouteur)
  return () => ecouteursSessionPerdue.delete(ecouteur)
}

function lireCookie(nom: string): string | null {
  for (const morceau of document.cookie.split(';')) {
    const [cle, ...valeur] = morceau.trim().split('=')
    if (cle === nom) {
      return decodeURIComponent(valeur.join('='))
    }
  }
  return null
}

/**
 * Le jeton CSRF est relu dans le cookie à chaque requête, jamais mis en cache : le serveur le
 * renouvelle à la connexion. S'il manque, on demande au serveur de le déposer.
 */
async function jetonCsrf(forcer = false): Promise<string> {
  let jeton = lireCookie(COOKIE_CSRF)
  if (!jeton || forcer) {
    await fetch('/api/auth/csrf', { credentials: 'same-origin' })
    jeton = lireCookie(COOKIE_CSRF)
  }
  return jeton ?? ''
}

async function versErreur(reponse: Response): Promise<ErreurApi> {
  try {
    const corps = await reponse.json()
    return new ErreurApi(
      reponse.status,
      corps.code ?? 'ERREUR',
      corps.message ?? 'Une erreur est survenue.',
      corps.fieldErrors ?? [],
      corps.retryAt ?? null,
    )
  } catch {
    return new ErreurApi(reponse.status, 'ERREUR', 'Une erreur est survenue. Réessayez plus tard.')
  }
}

type Methode = 'GET' | 'POST' | 'PUT' | 'DELETE'

export type Parametres = Record<string, string | number | boolean | null | undefined>

function avecParametres(chemin: string, parametres?: Parametres): string {
  if (!parametres) {
    return chemin
  }
  const recherche = new URLSearchParams()
  for (const [cle, valeur] of Object.entries(parametres)) {
    if (valeur !== null && valeur !== undefined && valeur !== '') {
      recherche.set(cle, String(valeur))
    }
  }
  const chaine = recherche.toString()
  return chaine ? `${chemin}?${chaine}` : chemin
}

async function requete<T>(methode: Methode, chemin: string, corps?: unknown, dejaRejouee = false): Promise<T> {
  const enTetes: Record<string, string> = { Accept: 'application/json' }
  if (methode !== 'GET') {
    enTetes[EN_TETE_CSRF] = await jetonCsrf(dejaRejouee)
  }
  const formulaire = corps instanceof FormData
  if (corps !== undefined && !formulaire) {
    enTetes['Content-Type'] = 'application/json'
  }

  let reponse: Response
  try {
    reponse = await fetch(chemin, {
      method: methode,
      headers: enTetes,
      credentials: 'same-origin',
      body: formulaire ? corps : corps === undefined ? undefined : JSON.stringify(corps),
    })
  } catch {
    throw new ErreurApi(0, 'RESEAU', 'Le serveur est injoignable. Vérifiez votre connexion et réessayez.')
  }

  if (reponse.ok) {
    return (reponse.status === 204 ? undefined : await reponse.json()) as T
  }

  const erreur = await versErreur(reponse)
  // Jeton CSRF périmé (session renouvelée dans un autre onglet...) : on en redemande un, une fois.
  if (erreur.code === 'JETON_CSRF_INVALIDE' && !dejaRejouee) {
    return requete<T>(methode, chemin, corps, true)
  }
  if (erreur.status === 401 && erreur.code === 'NON_AUTHENTIFIE') {
    ecouteursSessionPerdue.forEach((ecouteur) => ecouteur())
  }
  throw erreur
}

export const api = {
  get: <T>(chemin: string, parametres?: Parametres) => requete<T>('GET', avecParametres(chemin, parametres)),
  post: <T>(chemin: string, corps?: unknown) => requete<T>('POST', chemin, corps),
  put: <T>(chemin: string, corps?: unknown) => requete<T>('PUT', chemin, corps),
  delete: <T = void>(chemin: string) => requete<T>('DELETE', chemin),
}

/** Message à afficher pour une erreur quelconque. */
export function messageDe(erreur: unknown): string {
  return erreur instanceof ErreurApi ? erreur.message : 'Une erreur inattendue est survenue.'
}
