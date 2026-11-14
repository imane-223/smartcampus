import { useState, type FormEvent } from 'react'
import { ArrowRight, LockKeyhole } from 'lucide-react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import { ApiError } from '../api/client'
import { useAuth } from '../auth/authState'

export function LoginPage() {
  const { user, loading, login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const from = (location.state as { from?: string } | null)?.from ?? '/'
  const [courriel, setCourriel] = useState('')
  const [motDePasse, setMotDePasse] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  if (!loading && user) return <Navigate to={from} replace />

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await login(courriel, motDePasse)
      navigate(from, { replace: true })
    } catch (reason) {
      const fields = reason instanceof ApiError && reason.fields ? Object.values(reason.fields).join(' ') : ''
      setError(reason instanceof ApiError ? fields || reason.message : 'Connexion impossible. Vérifiez le serveur et réessayez.')
      setBusy(false)
    }
  }

  return (
    <main className="login-layout">
      <section className="login-intro">
        <Link className="login-brand" to="/login" aria-label="SmartCampus, connexion">
          <img src="/logoEnsa.png" alt="Logo ENSA Khouribga" />
          <span><strong>SmartCampus</strong><small>ENSA Khouribga · USMS</small></span>
        </Link>
        <div className="intro-copy"><span className="eyebrow">PORTAIL UNIVERSITAIRE</span><h1>Les espaces du campus, à portée de main.</h1><p>Retrouvez les salles, laboratoires et lieux de travail de l’ENSA Khouribga.</p></div>
        <div className="login-institution"><span className="login-institution-mark" aria-hidden="true" /><span>Université Sultan Moulay Slimane</span></div>
      </section>
      <section className="login-panel"><div className="login-card"><div className="login-icon"><LockKeyhole size={22}/></div><span className="eyebrow">ESPACE SÉCURISÉ</span><h2>Connexion</h2><p>Connectez-vous avec votre compte campus pour consulter les espaces.</p>
        <form onSubmit={submit} className="form-stack" aria-labelledby="login-title">
          <h2 id="login-title" className="sr-only">Connexion à SmartCampus</h2>
          <label>Adresse e-mail<input name="courriel" type="email" autoComplete="username" required value={courriel} onChange={event => setCourriel(event.target.value)} placeholder="nom@usms.ac.ma"/></label>
          <label>Mot de passe<input name="motDePasse" type="password" autoComplete="current-password" required value={motDePasse} onChange={event => setMotDePasse(event.target.value)} placeholder="Votre mot de passe"/></label>
          {error && <div className="form-error" role="alert">{error}</div>}
          <button className="button button-primary button-wide" type="submit" disabled={busy || loading}>{busy ? 'Connexion…' : <>Se connecter <ArrowRight size={17}/></>}</button>
        </form><small className="login-note">La session utilise l’authentification SmartCampus existante.</small>
      </div></section>
    </main>
  )
}
