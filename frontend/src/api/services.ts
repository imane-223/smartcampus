import { api, type Parametres } from './client'
import type {
  Annonce,
  AnnonceSaisie,
  Batiment,
  Blocage,
  CategorieEspace,
  Compte,
  CompteImporte,
  CreneauOccupe,
  CreneauSaisie,
  DetailSignalement,
  Equipement,
  Espace,
  EspaceSaisie,
  EtatReservation,
  Niveau,
  Notification,
  Page,
  ParametresReservation,
  ProfilSaisie,
  Regles,
  Reservation,
  Role,
  Signalement,
  SignalementSaisie,
  Statistiques,
  StatutEspace,
  StatutSignalement,
  Utilisateur,
} from './types'

export const authApi = {
  moi: () => api.get<Utilisateur>('/api/auth/me'),
  connexion: (courriel: string, motDePasse: string) =>
    api.post<Utilisateur>('/api/auth/login', { courriel, motDePasse }),
  deconnexion: () => api.post<void>('/api/auth/logout'),
  motDePasse: (actuel: string, nouveau: string) => api.post<Utilisateur>('/api/auth/mot-de-passe', { actuel, nouveau }),
}

export interface FiltresEspaces extends Parametres {
  type?: string
  categorieId?: number | string
  capaciteMin?: number | string
  batiment?: string
  batimentId?: number | string
  statut?: StatutEspace | ''
  q?: string
  debut?: string
  fin?: string
  /** Identifiants séparés par des virgules : l'espace doit posséder tous ces équipements. */
  equipementIds?: string
  inclureInactifs?: boolean
  page?: number
  size?: number
}

export const espacesApi = {
  rechercher: (filtres: FiltresEspaces) => api.get<Page<Espace>>('/api/espaces', filtres),
  consulter: (id: number) => api.get<Espace>(`/api/espaces/${id}`),
  batiments: () => api.get<string[]>('/api/espaces/batiments'),
  options: async (inclureInactifs = false) => {
    const espaces: Espace[] = []
    for (let page = 0; ; page++) {
      const lot = await api.get<Page<Espace>>('/api/espaces', { inclureInactifs, page, size: 100 })
      espaces.push(...lot.content)
      if (!lot.content.length || espaces.length >= lot.totalElements) return espaces
    }
  },
  creer: (espace: EspaceSaisie) => api.post<Espace>('/api/espaces', espace),
  modifier: (id: number, espace: EspaceSaisie) => api.put<Espace>(`/api/espaces/${id}`, espace),
  equipements: () => api.get<Equipement[]>('/api/equipements'),
  creneauxOccupes: (id: number, du: string, au: string) =>
    api.get<CreneauOccupe[]>(`/api/espaces/${id}/disponibilites`, { du, au }),
}

export const reservationsApi = {
  regles: () => api.get<Regles>('/api/reservations/regles'),
  creer: (saisie: CreneauSaisie) => api.post<Reservation>('/api/reservations', saisie),
  consulter: (id: number) => api.get<Reservation>(`/api/reservations/${id}`),
  miennes: (parametres: { aVenir?: boolean; page?: number; size?: number }) =>
    api.get<Page<Reservation>>('/api/reservations/miennes', parametres),
  toutes: (parametres: { espaceId?: number | string; statut?: EtatReservation | ''; page?: number; size?: number }) =>
    api.get<Page<Reservation>>('/api/reservations', parametres),
  annuler: (id: number, motif: string) => api.post<Reservation>(`/api/reservations/${id}/annulation`, { motif }),
  decider: (id: number, confirmer: boolean, motif: string) =>
    api.post<Reservation>(`/api/reservations/${id}/decision`, { confirmer, motif }),
}

export const blocagesApi = {
  lister: (inclureTermines = false) => api.get<Blocage[]>('/api/blocages', { inclureTermines }),
  consulter: (id: number) => api.get<Blocage>(`/api/blocages/${id}`),
  apercu: ({ espaceId, debut, fin }: CreneauSaisie) =>
    api.get<Reservation[]>('/api/blocages/apercu', { espaceId, debut, fin }),
  creer: (saisie: CreneauSaisie, reservationsConfirmees: number[]) =>
    api.post<Blocage>('/api/blocages', { ...saisie, reservationsConfirmees }),
  lever: (id: number) => api.delete(`/api/blocages/${id}`),
}

export const catalogueApi = {
  categories: () => api.get<CategorieEspace[]>('/api/categories-espaces'),
  batiments: () => api.get<Batiment[]>('/api/batiments'),
  enregistrerCategorie: (id: number | null, saisie: Pick<CategorieEspace, 'code' | 'nom'>) =>
    id === null
      ? api.post<CategorieEspace>('/api/categories-espaces', saisie)
      : api.put<CategorieEspace>(`/api/categories-espaces/${id}`, saisie),
  supprimerCategorie: (id: number) => api.delete(`/api/categories-espaces/${id}`),
  enregistrerBatiment: (id: number | null, nom: string) =>
    id === null ? api.post<Batiment>('/api/batiments', { nom }) : api.put<Batiment>(`/api/batiments/${id}`, { nom }),
  supprimerBatiment: (id: number) => api.delete(`/api/batiments/${id}`),
}

export const utilisateursApi = {
  lister: (page: number, size: number, q: string, role: Role | '') =>
    api.get<Page<Compte>>('/api/utilisateurs', { page, size, q, role }),
  niveaux: () => api.get<Niveau[]>('/api/utilisateurs/niveaux'),
  creer: (profil: ProfilSaisie, motDePasseTemporaire: string) =>
    api.post<Compte>('/api/utilisateurs', { profil, motDePasseTemporaire }),
  modifier: (id: number, profil: ProfilSaisie) => api.put<Compte>(`/api/utilisateurs/${id}`, profil),
  reinitialiser: (id: number, motDePasseTemporaire: string) =>
    api.post<void>(`/api/utilisateurs/${id}/reinitialisation`, { motDePasseTemporaire }),
  importer: (csv: string) => api.post<CompteImporte[]>('/api/utilisateurs/import', { csv }),
}

export const notificationsApi = {
  lister: (page: number, size: number) => api.get<Page<Notification>>('/api/notifications', { page, size }),
  lire: (id: number) => api.post<void>(`/api/notifications/${id}/lecture`),
}

export const signalementsApi = {
  lister: (page: number, size: number, statut: StatutSignalement | '' = '') =>
    api.get<Page<Signalement>>('/api/signalements', { page, size, statut }),
  creer: (saisie: SignalementSaisie) => api.post<Signalement>('/api/signalements', saisie),
  consulter: (id: number) => api.get<DetailSignalement>(`/api/signalements/${id}`),
  traiter: (id: number, statut: StatutSignalement) => api.put<Signalement>(`/api/signalements/${id}/statut`, { statut }),
  commenter: (id: number, contenu: string) => api.post<void>(`/api/signalements/${id}/commentaires`, { contenu }),
}

export const annoncesApi = {
  lister: (page: number, size: number) => api.get<Page<Annonce>>('/api/annonces', { page, size }),
  gerer: (page: number, size: number) => api.get<Page<Annonce>>('/api/annonces/gestion', { page, size }),
  enregistrer: (id: number | null, saisie: AnnonceSaisie, fiche?: File, retirerFiche = false) => {
    let corps: AnnonceSaisie | FormData = saisie
    if (fiche || retirerFiche) {
      const formulaire = new FormData()
      formulaire.append('annonce', new Blob([JSON.stringify(saisie)], { type: 'application/json' }))
      if (fiche) formulaire.append('fiche', fiche)
      if (retirerFiche) formulaire.append('retirerFiche', 'true')
      corps = formulaire
    }
    return id === null ? api.post<Annonce>('/api/annonces', corps) : api.put<Annonce>(`/api/annonces/${id}`, corps)
  },
  fiche: (id: number) => `/api/annonces/${id}/fiche`,
  retirer: (id: number) => api.delete(`/api/annonces/${id}`),
}

export const statistiquesApi = {
  lire: (du = '', au = '') => api.get<Statistiques>('/api/statistiques', { du, au }),
  lienExport: (du: string, au: string) => `/api/statistiques/export?${new URLSearchParams({ du, au })}`,
}

export const parametresApi = {
  lire: () => api.get<ParametresReservation>('/api/parametres/reservation'),
  modifier: (saisie: ParametresReservation) => api.put<ParametresReservation>('/api/parametres/reservation', saisie),
}
