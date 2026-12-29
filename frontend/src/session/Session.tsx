import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { surSessionPerdue } from '../api/client'
import { authApi, reservationsApi } from '../api/services'
import type { Regles, Utilisateur } from '../api/types'

type Etat =
  | { statut: 'chargement' }
  | { statut: 'anonyme' }
  | { statut: 'connecte'; utilisateur: Utilisateur; regles: Regles }

interface ValeurSession {
  etat: Etat
  connecter: (courriel: string, motDePasse: string) => Promise<void>
  deconnecter: () => Promise<void>
  changerMotDePasse: (actuel: string, nouveau: string) => Promise<void>
  actualiserRegles: () => Promise<void>
}

const ContexteSession = createContext<ValeurSession | null>(null)

/**
 * Qui est connecté, et les règles de réservation qui lui sont applicables (dont les décalages
 * horaires du campus, nécessaires à tout affichage d'heure).
 */
export function FournisseurSession({ children }: { children: ReactNode }) {
  const [etat, setEtat] = useState<Etat>({ statut: 'chargement' })

  const ouvrir = useCallback(async (utilisateur: Utilisateur) => {
    const regles = await reservationsApi.regles()
    setEtat({ statut: 'connecte', utilisateur, regles })
  }, [])

  useEffect(() => {
    let actif = true
    authApi
      .moi()
      .then((utilisateur) => (actif ? ouvrir(utilisateur) : undefined))
      .catch(() => actif && setEtat({ statut: 'anonyme' }))
    return () => {
      actif = false
    }
  }, [ouvrir])

  // Une réponse 401 en cours de navigation : la session a expiré côté serveur.
  useEffect(() => surSessionPerdue(() => setEtat({ statut: 'anonyme' })), [])

  const connecter = useCallback(
    async (courriel: string, motDePasse: string) => {
      await ouvrir(await authApi.connexion(courriel, motDePasse))
    },
    [ouvrir],
  )

  const deconnecter = useCallback(async () => {
    await authApi.deconnexion()
    setEtat({ statut: 'anonyme' })
  }, [])

  const changerMotDePasse = useCallback(async (actuel: string, nouveau: string) => {
    await ouvrir(await authApi.motDePasse(actuel, nouveau))
  }, [ouvrir])

  const actualiserRegles = useCallback(async () => {
    const regles = await reservationsApi.regles()
    setEtat((precedent) => precedent.statut === 'connecte' ? { ...precedent, regles } : precedent)
  }, [])

  const valeur = useMemo(() => ({ etat, connecter, deconnecter, changerMotDePasse, actualiserRegles }),
    [etat, connecter, deconnecter, changerMotDePasse, actualiserRegles])
  return <ContexteSession.Provider value={valeur}>{children}</ContexteSession.Provider>
}

export function useSession(): ValeurSession {
  const valeur = useContext(ContexteSession)
  if (!valeur) {
    throw new Error('useSession doit être utilisé sous FournisseurSession')
  }
  return valeur
}

/** Utilisateur et règles, pour les pages qui ne s'affichent que connecté. */
export function useConnecte(): { utilisateur: Utilisateur; regles: Regles } {
  const { etat } = useSession()
  if (etat.statut !== 'connecte') {
    throw new Error('Cette page exige un utilisateur connecté')
  }
  return etat
}
