import {
  useCallback,
  useEffect,
  useId,
  useRef,
  useState,
  type InputHTMLAttributes,
  type ReactNode,
  type SelectHTMLAttributes,
  type TextareaHTMLAttributes,
} from 'react'
import { messageDe } from '../api/client'

/**
 * Titre de page. Met à jour le titre de l'onglet et reçoit le focus à l'arrivée sur la page,
 * pour qu'un lecteur d'écran annonce le changement de page d'une application sans rechargement.
 */
export function TitrePage({ children, nom, sousTitre }: { children: string; nom?: string; sousTitre?: ReactNode }) {
  const ref = useRef<HTMLHeadingElement>(null)
  useEffect(() => {
    document.title = `${nom ? `${children} ${nom}` : children} — SmartCampus`
    ref.current?.focus()
  }, [children, nom])
  return (
    <header className="titre-page">
      <h1 ref={ref} tabIndex={-1}>
        {children}
        {nom && <> <span className="titre-nom">{nom}</span></>}
      </h1>
      {sousTitre && <p className="sous-titre">{sousTitre}</p>}
    </header>
  )
}

/** Message d'erreur annoncé immédiatement par les lecteurs d'écran. */
export function Alerte({ children }: { children: ReactNode }) {
  if (!children) {
    return null
  }
  return (
    <div className="message message-erreur" role="alert">
      {children}
    </div>
  )
}

/** Confirmation annoncée sans interrompre la lecture en cours. */
export function Succes({ children }: { children: ReactNode }) {
  return (
    <div className="message message-succes" role="status">
      {children}
    </div>
  )
}

export function Chargement({ libelle = 'Chargement…' }: { libelle?: string }) {
  return (
    <p className="chargement" role="status">
      <span className="squelette" aria-hidden="true" />
      {libelle}
    </p>
  )
}

interface ProprietesTexte extends TextareaHTMLAttributes<HTMLTextAreaElement> {
  libelle: string
  erreur?: string
}

export function Texte({ libelle, erreur, id, ...reste }: ProprietesTexte) {
  const auto = useId()
  const idChamp = id ?? auto
  const idErreur = erreur ? `${idChamp}-erreur` : undefined
  return (
    <div className="champ">
      <label htmlFor={idChamp}>{libelle}</label>
      <textarea id={idChamp} aria-invalid={!!erreur || undefined} aria-describedby={idErreur} {...reste} />
      {erreur && <p id={idErreur} className="erreur-champ">{erreur}</p>}
    </div>
  )
}

export function Pastille({ etat, children }: { etat: string; children: ReactNode }) {
  return <span className={`pastille etat-${etat.toLowerCase()}`}>{children}</span>
}

export function Vide({ children }: { children: ReactNode }) {
  return <div className="vide">{children}</div>
}

interface ProprietesChamp extends InputHTMLAttributes<HTMLInputElement> {
  libelle: string
  erreur?: string
  aide?: string
}

/** Champ de saisie : étiquette associée, aide et erreur reliées par aria-describedby. */
export function Champ({ libelle, erreur, aide, id, ...reste }: ProprietesChamp) {
  const auto = useId()
  const idChamp = id ?? auto
  const idAide = aide ? `${idChamp}-aide` : undefined
  const idErreur = erreur ? `${idChamp}-erreur` : undefined
  return (
    <div className="champ">
      <label htmlFor={idChamp}>{libelle}</label>
      <input
        id={idChamp}
        aria-invalid={erreur ? true : undefined}
        aria-describedby={[idAide, idErreur].filter(Boolean).join(' ') || undefined}
        {...reste}
      />
      {aide && (
        <p id={idAide} className="aide">
          {aide}
        </p>
      )}
      {erreur && (
        <p id={idErreur} className="erreur-champ">
          {erreur}
        </p>
      )}
    </div>
  )
}

interface ProprietesListe extends SelectHTMLAttributes<HTMLSelectElement> {
  libelle: string
  erreur?: string
  children: ReactNode
}

export function Liste({ libelle, erreur, id, children, ...reste }: ProprietesListe) {
  const auto = useId()
  const idChamp = id ?? auto
  const idErreur = erreur ? `${idChamp}-erreur` : undefined
  return (
    <div className="champ">
      <label htmlFor={idChamp}>{libelle}</label>
      <select id={idChamp} aria-invalid={erreur ? true : undefined} aria-describedby={idErreur} {...reste}>
        {children}
      </select>
      {erreur && (
        <p id={idErreur} className="erreur-champ">
          {erreur}
        </p>
      )}
    </div>
  )
}

export function Pagination({
  page,
  taille,
  total,
  onChange,
}: {
  page: number
  taille: number
  total: number
  onChange: (page: number) => void
}) {
  const pages = Math.max(1, Math.ceil(total / taille))
  if (pages <= 1) {
    return null
  }
  return (
    <nav className="pagination" aria-label="Pagination">
      <button type="button" className="bouton secondaire" disabled={page === 0} onClick={() => onChange(page - 1)}>
        Page précédente
      </button>
      <span aria-live="polite">
        Page {page + 1} sur {pages}
      </span>
      <button
        type="button"
        className="bouton secondaire"
        disabled={page >= pages - 1}
        onClick={() => onChange(page + 1)}
      >
        Page suivante
      </button>
    </nav>
  )
}

/**
 * Bouton d'action irréversible en deux temps, sans boîte de dialogue : le premier appui
 * demande confirmation, annoncée aux lecteurs d'écran ; le second exécute.
 */
export function BoutonAConfirmer({
  libelle,
  confirmation,
  libelleAccessible,
  onConfirmer,
}: {
  libelle: string
  confirmation: string
  libelleAccessible: string
  onConfirmer: () => Promise<void>
}) {
  const [etape, setEtape] = useState<'repos' | 'confirmer' | 'envoi'>('repos')
  if (etape === 'repos') {
    return (
      <button
        type="button"
        className="bouton danger"
        aria-label={libelleAccessible}
        onClick={() => setEtape('confirmer')}
      >
        {libelle}
      </button>
    )
  }
  return (
    <span className="confirmation" role="group" aria-label={libelleAccessible}>
      <span role="status">{confirmation}</span>
      <button
        type="button"
        className="bouton danger"
        disabled={etape === 'envoi'}
        onClick={async () => {
          setEtape('envoi')
          try {
            await onConfirmer()
          } finally {
            setEtape('repos')
          }
        }}
      >
        Oui, confirmer
      </button>
      <button type="button" className="bouton secondaire" disabled={etape === 'envoi'} onClick={() => setEtape('repos')}>
        Non
      </button>
    </span>
  )
}

interface EtatChargement<T> {
  donnees: T | undefined
  erreur: string | undefined
  enCours: boolean
  recharger: () => void
}

/** Charge des données au montage et à chaque changement de `cle`. */
export function useChargement<T>(charger: () => Promise<T>, cle: string): EtatChargement<T> {
  const [donnees, setDonnees] = useState<T>()
  const [erreur, setErreur] = useState<string>()
  const [enCours, setEnCours] = useState(true)
  const [version, setVersion] = useState(0)
  const chargerRef = useRef(charger)
  chargerRef.current = charger

  useEffect(() => {
    let actif = true
    setEnCours(true)
    setErreur(undefined)
    Promise.resolve().then(() => chargerRef.current())
      .then((resultat) => {
        if (actif) {
          setDonnees(resultat)
          setErreur(undefined)
        }
      })
      .catch((e: unknown) => actif && setErreur(messageDe(e)))
      .finally(() => actif && setEnCours(false))
    return () => {
      actif = false
    }
  }, [cle, version])

  const recharger = useCallback(() => setVersion((v) => v + 1), [])
  return { donnees, erreur, enCours, recharger }
}
