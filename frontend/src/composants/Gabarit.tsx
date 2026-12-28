import { useRef, useState } from 'react'
import { Link, NavLink, Navigate, Outlet, useLocation } from 'react-router-dom'
import { messageDe } from '../api/client'
import { LIBELLE_ROLE, type Role } from '../api/types'
import { useSession } from '../session/Session'
import { Alerte, Chargement } from './commun'
import { LogoEnsa, LogoUsms } from './Identite'
import { Avatar } from './PhotoProfil'
import { Vitrine } from '../pages/Vitrine'

const navigation = [
  { href: '/', nom: 'Accueil', icone: '⌂', end: true },
  { href: '/espaces', nom: 'Espaces', icone: '▦' },
  { href: '/reservations', nom: 'Mes réservations', icone: '◫' },
  { href: '/signalements', nom: 'Signalements', icone: '◈' },
  { href: '/annonces', nom: 'Annonces', icone: '≋' },
]

const administration = [
  { href: '/admin/tableau-de-bord', nom: 'Tableau de bord', icone: '▥' },
  { href: '/admin/espaces', nom: 'Gérer les espaces', icone: '▦' },
  { href: '/admin/catalogue', nom: 'Catégories et bâtiments', icone: '▤' },
  { href: '/admin/reservations', nom: 'Toutes les réservations', icone: '◫' },
  { href: '/admin/blocages', nom: 'Blocages', icone: '⊘' },
  { href: '/admin/comptes', nom: 'Comptes', icone: '◎' },
  { href: '/admin/annonces', nom: 'Gérer les annonces', icone: '≋' },
  { href: '/admin/parametres', nom: 'Paramètres', icone: '⚙' },
]

type LienNavigation = { href: string; nom: string; icone: string; end?: boolean }

function Liens({ elements, fermer }: { elements: LienNavigation[]; fermer: () => void }) {
  return (
    <ul className="liste-navigation">
      {elements.map((lien) => (
        <li key={lien.href}>
          <NavLink to={lien.href} end={lien.end} onClick={fermer}>
            <span aria-hidden="true" className="icone-nav">{lien.icone}</span>
            {lien.nom}
          </NavLink>
        </li>
      ))}
    </ul>
  )
}

export function Gabarit() {
  const { etat, deconnecter } = useSession()
  const emplacement = useLocation()
  const [ouvert, setOuvert] = useState(false)
  const [sortie, setSortie] = useState(false)
  const [confirmer, setConfirmer] = useState(false)
  const [erreur, setErreur] = useState<string>()
  const boutonMenu = useRef<HTMLButtonElement>(null)
  // Après une déconnexion, on revient à la connexion et non à la page publique.
  const dejaConnecte = useRef(false)
  if (etat.statut === 'connecte') dejaConnecte.current = true

  if (etat.statut === 'chargement') {
    return <Chargement libelle="Ouverture de la session…" />
  }
  if (etat.statut === 'anonyme') {
    if (emplacement.pathname === '/' && !dejaConnecte.current) return <Vitrine />
    return <Navigate to="/connexion" replace state={{ depuis: emplacement.pathname }} />
  }

  const { utilisateur } = etat
  const force = utilisateur.changerMotDePasse
  if (force && emplacement.pathname !== '/compte') {
    return <Navigate to="/compte" replace />
  }

  const admin = utilisateur.role === 'ADMINISTRATEUR'
  const initiales = (utilisateur.prenom.charAt(0) + utilisateur.nom.charAt(0)).toUpperCase()

  async function quitter() {
    setSortie(true)
    setErreur(undefined)
    try {
      await deconnecter()
    } catch (e) {
      setErreur(messageDe(e))
    } finally {
      setSortie(false)
    }
  }

  function fermerMenu() {
    setOuvert(false)
  }

  return (
    <div
      className={`application role-${utilisateur.role.toLowerCase()}${ouvert ? ' menu-ouvert' : ''}${force ? ' acces-limite' : ''}`}
      onKeyDown={(e) => {
        if (e.key === 'Escape' && ouvert) {
          fermerMenu()
          boutonMenu.current?.focus()
        }
      }}
    >
      <a className="evitement" href="#contenu">Aller au contenu</a>

      <header className="entete">
        <div className="entete-marque">
          <LogoEnsa />
          {!force && (
            <button
              type="button" className="bouton secondaire interrupteur-menu" aria-expanded={ouvert}
              aria-controls="navigation" ref={boutonMenu} onClick={() => setOuvert(!ouvert)}
            >
              <span aria-hidden="true">☰</span> Menu
            </button>
          )}
          <Link to={force ? '/compte' : '/'} className="marque entete-nom">SmartCampus</Link>
        </div>
        <div className="entete-compte">
          {!force && <Link className="bouton secondaire bouton-notifs" to="/notifications">Notifications</Link>}
          <Link to="/compte" className="profil-entete">
            <Avatar id={utilisateur.id} initiales={initiales} />
            <span className="identite-compte">
              <strong>{utilisateur.prenom} {utilisateur.nom}</strong>
              <small>{LIBELLE_ROLE[utilisateur.role]}</small>
            </span>
            <span className="sr-seulement">Mon compte</span>
          </Link>
          <button type="button" className="bouton secondaire deconnexion" disabled={sortie} onClick={() => setConfirmer(true)}>
            {sortie ? 'Déconnexion…' : 'Se déconnecter'}
          </button>
        </div>
        <LogoUsms />
      </header>

      {confirmer && (
        <dialog
          className="confirmation" aria-labelledby="titre-confirmation" onCancel={() => setConfirmer(false)}
          ref={(d) => {
            if (d && !d.open) {
              if (d.showModal) d.showModal()
              else d.setAttribute('open', '')
            }
          }}
        >
          <h2 id="titre-confirmation">Voulez-vous vous déconnecter ?</h2>
          <div>
            <button type="button" className="bouton secondaire" autoFocus onClick={() => setConfirmer(false)}>Annuler</button>
            <button type="button" className="bouton principal" onClick={() => { setConfirmer(false); void quitter() }}>
              Oui, me déconnecter
            </button>
          </div>
        </dialog>
      )}

      {!force && (
        <aside className="sidebar" id="navigation">
          <nav aria-label="Navigation principale">
            <p className="titre-navigation">Mon campus</p>
            <Liens elements={navigation} fermer={fermerMenu} />
            {admin && (
              <>
                <p className="titre-navigation">Administration</p>
                <Liens elements={administration} fermer={fermerMenu} />
              </>
            )}
          </nav>
        </aside>
      )}

      <main id="contenu" className="contenu" tabIndex={-1}>
        <Alerte>{erreur}</Alerte>
        <div key={emplacement.pathname} className="vue"><Outlet /></div>
      </main>
    </div>
  )
}

export function ReserveA({ role }: { role: Role }) {
  const { etat } = useSession()
  if (etat.statut === 'connecte' && etat.utilisateur.role !== role) {
    return <Navigate to="/" replace />
  }
  return <Outlet />
}
