// Formes des réponses de l'API. Les horodatages sont des chaînes ISO-8601 en UTC.

export type Role = 'ETUDIANT' | 'ENSEIGNANT' | 'ADMINISTRATEUR'

export interface Utilisateur {
  id: number
  courriel: string
  prenom: string
  nom: string
  role: Role
  changerMotDePasse: boolean
}

export interface Batiment {
  id: number
  nom: string
}

export interface CategorieEspace extends Batiment {
  code: string
}

export type StatutEspace = 'ACTIF' | 'MAINTENANCE' | 'ARCHIVE'

export const LIBELLE_ESPACE: Record<StatutEspace, string> = {
  ACTIF: 'Actif',
  MAINTENANCE: 'En maintenance',
  ARCHIVE: 'Archivé',
}

export const LIBELLE_ROLE: Record<Role, string> = {
  ETUDIANT: 'Étudiant',
  ENSEIGNANT: 'Enseignant',
  ADMINISTRATEUR: 'Administrateur',
}

export interface Equipement {
  id: number
  code: string
  libelle: string
}

export interface Espace {
  id: number
  code: string
  libelle: string
  type: string
  categorie: string
  categorieId: number
  capacite: number
  batiment: string
  batimentId: number
  etage: number
  actif: boolean
  statut: StatutEspace
  equipements: Equipement[]
  /** Calculé par le serveur pour l'utilisateur courant. */
  reservableParMoi: boolean
  motifNonReservable: string | null
}

export interface EspaceSaisie {
  code: string
  libelle: string
  categorieId: number | null
  capacite: number
  batimentId: number | null
  etage: number
  statut: StatutEspace
  equipementIds: number[]
}

export interface Page<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
}

export type EtatReservation = 'EN_ATTENTE' | 'CONFIRMEE' | 'REFUSEE' | 'ANNULEE' | 'TERMINEE'

export const LIBELLE_ETAT: Record<EtatReservation, string> = {
  EN_ATTENTE: 'En attente',
  CONFIRMEE: 'Confirmée',
  REFUSEE: 'Refusée',
  ANNULEE: 'Annulée',
  TERMINEE: 'Terminée',
}

export interface Reservation {
  id: number
  espace: { id: number; code: string; libelle: string; type: string; categorie: string }
  auteur: { id: number; prenom: string; nom: string; courriel: string }
  debut: string
  fin: string
  motif: string
  statut: EtatReservation
  creeLe: string
  annuleeLe: string | null
  annuleeParUnAdministrateur: boolean
  /** Calculé par le serveur pour l'utilisateur courant. */
  annulableParMoi: boolean
  motifAnnulation: string | null
  motifDecision: string | null
  decideLe: string | null
  decidableParMoi: boolean
  confirmableParMoi: boolean
}

export interface CreneauSaisie {
  espaceId: number
  debut: string
  fin: string
  motif: string
}

export interface CreneauOccupe {
  debut: string
  fin: string
  nature: 'RESERVATION' | 'BLOCAGE'
  aMoi: boolean
  motif: string | null
  auteur: string | null
  reservationId: number | null
}

export interface Blocage {
  id: number
  espace: Reservation['espace']
  debut: string
  fin: string
  motif: string
  creePar: { id: number; prenom: string; nom: string; courriel: string }
  creeLe: string
  leveLe: string | null
  /** Réservations annulées par le blocage lors de sa confirmation. */
  reservationsConcernees: Reservation[]
}

export interface PeriodeDecalage {
  aPartirDe: string
  decalageMinutes: number
}

export type JourSemaine = 'MONDAY' | 'TUESDAY' | 'WEDNESDAY' | 'THURSDAY' | 'FRIDAY' | 'SATURDAY' | 'SUNDAY'

export interface Regles {
  /** Libellé seulement : ne jamais convertir une heure à partir de ce nom. */
  fuseau: string
  decalageMinutes: number
  decalages: PeriodeDecalage[]
  dureeMinMinutes: number
  granulariteMinutes: number
  dureeMaxMinutes: number
  horizonJours: number
  ouverture: string
  fermeture: string
  joursOuverts: JourSemaine[]
  delaiDemandeMinutes: number
  delaiAnnulationMinutes: number
}

export interface ErreurChamp {
  field: string
  message: string
}

export interface Niveau {
  id: number
  nom: string
}

export interface ProfilSaisie {
  courriel: string
  prenom: string
  nom: string
  role: Role
  actif: boolean
  numero: string
  codeMassar: string
  filiere: string
  niveauId: number | null
  codeEnseignant: string
  grade: string
  specialite: string
}

export interface Compte extends Omit<ProfilSaisie, 'niveauId' | 'numero' | 'codeMassar' | 'filiere' | 'codeEnseignant' | 'grade' | 'specialite'> {
  id: number
  niveau: Niveau | null
  numero: string | null
  codeMassar: string | null
  filiere: string | null
  codeEnseignant: string | null
  grade: string | null
  specialite: string | null
}

export interface CompteImporte {
  courriel: string
  motDePasseTemporaire: string
}

export interface Notification {
  id: number
  message: string
  typeObjet: 'SIGNALEMENT' | 'RESERVATION'
  objetId: number
  lue: boolean
  creeLe: string
}

export const CATEGORIES_SIGNALEMENT = {
  MATERIEL: 'Matériel',
  PROPRETE: 'Propreté',
  SECURITE: 'Sécurité',
  AUTRE: 'Autre',
}

export const STATUTS_SIGNALEMENT = {
  OUVERT: 'Ouvert',
  EN_COURS: 'En cours',
  RESOLU: 'Résolu',
  FERME: 'Fermé',
}

export type CategorieSignalement = keyof typeof CATEGORIES_SIGNALEMENT
export type StatutSignalement = keyof typeof STATUTS_SIGNALEMENT

export interface SignalementSaisie {
  espaceId: number
  categorie: CategorieSignalement
  titre: string
  description: string
}

export interface Signalement extends SignalementSaisie {
  id: number
  espaceCode: string
  espaceNom: string
  auteurId: number
  auteur: string
  statut: StatutSignalement
  creeLe: string
  modifieLe: string
}

export interface DetailSignalement {
  signalement: Signalement
  commentaires: { id: number; auteur: string; contenu: string; creeLe: string }[]
}

export interface AnnonceSaisie {
  titre: string
  contenu: string
  publicRole: 'ETUDIANT' | 'ENSEIGNANT' | null
  expireLe: string
}

export interface Annonce extends AnnonceSaisie {
  ficheNom: string | null
  id: number
  publieeLe: string
  retireeLe: string | null
}

export interface Mesure {
  libelle: string
  total: number
}

export interface Statistiques {
  du: string
  au: string
  enAttente: number
  prochaines: number
  signalementsOuverts: number
  total: number
  tauxRefus: number | null
  jours: Mesure[]
  salles: Mesure[]
  sallesLesPlusDemandees: Mesure[]
  etats: Mesure[]
}

export interface ParametresReservation {
  ouverture: string
  fermeture: string
  joursOuverts: JourSemaine[]
  delaiDemandeMinutes: number
  delaiAnnulationMinutes: number
  horizonJours: number
  granulariteMinutes: number
  dureeMinMinutes: number
  maxEtudiantMinutes: number
  maxEnseignantMinutes: number
  maxAdminMinutes: number
}
