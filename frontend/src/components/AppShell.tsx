import { useEffect, useState } from 'react'
import { DoorOpen, LayoutDashboard, LogOut, Menu, X } from 'lucide-react'
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/authState'
import { ROLE_LABELS } from '../auth/roles'

export function AppShell() {
  const { user, logout } = useAuth()
  const [menuOpen, setMenuOpen] = useState(false)
  const [leaving, setLeaving] = useState(false)
  const location = useLocation()
  const navigate = useNavigate()

  useEffect(() => setMenuOpen(false), [location.pathname])

  async function handleLogout() {
    setLeaving(true)
    try {
      await logout()
    } catch {
      // Le contexte ferme la session locale même si la requête réseau échoue.
    } finally {
      navigate('/login', { replace: true })
      setLeaving(false)
    }
  }

  return (
    <div className="app-shell">
      {menuOpen && <button className="sidebar-backdrop" aria-label="Fermer le menu" onClick={() => setMenuOpen(false)} />}
      <aside id="campus-sidebar" className={`sidebar${menuOpen ? ' sidebar-open' : ''}`} aria-label="Navigation principale">
        <Link className="brand-lockup" to="/" aria-label="SmartCampus, accueil">
          <img className="brand-logo" src="/logoEnsa.png" alt="ENSA Khouribga" />
          <span className="brand-copy"><strong>SmartCampus</strong><small>ENSA Khouribga · USMS</small></span>
        </Link>

        <div className="sidebar-section-label">ESPACE CAMPUS</div>
        <nav className="sidebar-nav" aria-label="Pages">
          <NavLink to="/" end className={({ isActive }) => `sidebar-link${isActive ? ' sidebar-link-active' : ''}`}>
            <LayoutDashboard size={18} strokeWidth={1.8} /><span>Accueil</span>
          </NavLink>
          <NavLink to="/espaces" className={({ isActive }) => `sidebar-link${isActive ? ' sidebar-link-active' : ''}`}>
            <DoorOpen size={18} strokeWidth={1.8} /><span>Espaces</span>
          </NavLink>
        </nav>

        <div className="sidebar-bottom">
          <div className="sidebar-institution"><span className="institution-mark" aria-hidden="true" /><span><strong>Université Sultan Moulay Slimane</strong><small>Portail universitaire</small></span></div>
          <div className="sidebar-account">
            <span className="user-avatar" aria-hidden="true">{user?.prenom?.slice(0, 1) ?? 'U'}</span>
            <span className="user-details"><strong>{user?.prenom} {user?.nom}</strong><small>{user ? ROLE_LABELS[user.role] : ''}</small></span>
            <button className="icon-button logout-button" type="button" aria-label="Se déconnecter" title="Se déconnecter" disabled={leaving} onClick={() => void handleLogout()}>
              <LogOut size={17} />
            </button>
          </div>
        </div>
      </aside>

      <div className="app-main">
        <header className="topbar">
          <button className="mobile-menu-button" type="button" aria-label={menuOpen ? 'Fermer le menu' : 'Ouvrir le menu'} aria-expanded={menuOpen} aria-controls="campus-sidebar" onClick={() => setMenuOpen(open => !open)}>
            {menuOpen ? <X size={20} /> : <Menu size={20} />}
          </button>
          <div className="topbar-context"><span>SmartCampus</span><span className="context-separator">/</span><strong>{location.pathname.startsWith('/espaces') ? 'Gestion des espaces' : 'Tableau de bord'}</strong></div>
          <div className="topbar-institution">ENSA Khouribga <span>·</span> USMS</div>
        </header>
        <main className="app-content"><Outlet /></main>
        <footer className="app-footer"><span>SmartCampus · ENSA Khouribga</span><span>Université Sultan Moulay Slimane</span></footer>
      </div>
    </div>
  )
}
