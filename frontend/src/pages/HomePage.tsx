import { ArrowRight, DoorOpen, ShieldCheck } from 'lucide-react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/authState'

export function HomePage() {
  const { user } = useAuth()

  if (!user) return null

  return (
    <div className="page-wrap dashboard-page">
      <section className="dashboard-hero">
        <div className="dashboard-hero-copy">
          <span className="eyebrow">VOTRE PORTAIL UNIVERSITAIRE</span>
          <h1 aria-label={`Bonjour ${user.prenom} ${user.nom}`}>Bonjour {user.prenom} {user.nom}<span>Bienvenue sur le campus.</span></h1>
          <p>Retrouvez les informations et les espaces de l’ENSA Khouribga depuis un seul endroit.</p>
          <Link className="button button-primary" to="/espaces">Explorer les espaces <ArrowRight size={16} /></Link>
        </div>
        <div className="dashboard-hero-art" aria-hidden="true">
          <div className="hero-orbit hero-orbit-one" />
          <div className="hero-orbit hero-orbit-two" />
          <img src="/logoEnsa.png" alt="" />
        </div>
        <span className="hero-accent" aria-hidden="true" />
      </section>

      <section className="dashboard-section" aria-labelledby="quick-access-title">
        <div className="section-heading">
          <div><span className="eyebrow">ACCÈS RAPIDE</span><h2 id="quick-access-title">Que souhaitez-vous faire ?</h2></div>
        </div>
        <div className="quick-access-grid">
          <Link to="/espaces" className="quick-access-card">
            <span className="quick-card-icon"><DoorOpen size={21} /></span>
            <span className="quick-card-content"><strong>Consulter les espaces</strong><small>Rechercher une salle, un laboratoire ou un lieu de travail.</small></span>
            <ArrowRight className="quick-card-arrow" size={18} />
          </Link>
          {user.role === 'ADMIN' && <Link to="/espaces/nouveau" className="quick-access-card">
            <span className="quick-card-icon quick-card-icon-red"><ShieldCheck size={21} /></span>
            <span className="quick-card-content"><strong>Ajouter un espace</strong><small>Enregistrer un nouvel espace dans le catalogue du campus.</small></span>
            <ArrowRight className="quick-card-arrow" size={18} />
          </Link>}
        </div>
      </section>
    </div>
  )
}
