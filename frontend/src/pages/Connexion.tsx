import { useState, type FormEvent } from 'react'
import { Link, Navigate, useLocation } from 'react-router-dom'
import { ErreurApi, messageDe } from '../api/client'
import { Alerte, Champ, TitrePage } from '../composants/commun'
import { LogoEnsa, LogoUsms } from '../composants/Identite'
import { useSession } from '../session/Session'

export function Connexion() {
  const { etat, connecter } = useSession()
  const emplacement = useLocation()
  const [courriel, setCourriel] = useState('')
  const [motDePasse, setMotDePasse] = useState('')
  const [erreur, setErreur] = useState<ErreurApi | string>()
  const [envoi, setEnvoi] = useState(false)
  const [visible, setVisible] = useState(false)

  if (etat.statut === 'connecte') {
    const origine = (emplacement.state as { depuis?: string } | null)?.depuis
    return <Navigate to={origine ?? '/'} replace />
  }

  async function soumettre(evenement: FormEvent) {
    evenement.preventDefault()
    setErreur(undefined)
    setEnvoi(true)
    try {
      await connecter(courriel, motDePasse)
    } catch (e) {
      // Le message vient du serveur, identique que le compte existe ou non : on l'affiche tel quel.
      setErreur(e instanceof ErreurApi ? e : messageDe(e))
    } finally {
      setEnvoi(false)
    }
  }

  const champs = erreur instanceof ErreurApi ? erreur : undefined

  return (
    <main className="page-connexion">
      <header className="entete connexion-entete">
        <LogoEnsa />
        <strong className="marque">SmartCampus</strong>
        <LogoUsms />
      </header>
      <div className="connexion-corps">
        <section className="connexion-campus" aria-label="Services du campus">
          <div className="connexion-introduction">
            <p className="institution">ENSA Khouribga · Université Sultan Moulay Slimane</p>
            <p className="promesse">Une université connectée,<br />une expérience simplifiée.</p>
            <p>Consultez les espaces, suivez vos demandes de réservation et retrouvez les annonces du campus.</p>
          </div>
        </section>
        <div className="carte carte-connexion">
        <TitrePage sousTitre="Utilisez votre adresse institutionnelle.">Connexion</TitrePage>
        {/* Un vrai formulaire : la touche Entrée le soumet depuis n'importe quel champ. */}
        <form onSubmit={soumettre} noValidate>
          <Alerte>{erreur && !champs?.champs.length ? (typeof erreur === 'string' ? erreur : erreur.message) : null}</Alerte>
          <Champ
            libelle="Courriel"
            type="email"
            placeholder="prenom.nom@usms.ma"
            name="courriel"
            autoComplete="username"
            required
            autoFocus
            value={courriel}
            onChange={(e) => setCourriel(e.target.value)}
            erreur={champs?.champ('courriel')}
          />
          <Champ
            libelle="Mot de passe"
            type={visible ? 'text' : 'password'}
            name="motDePasse"
            autoComplete="current-password"
            required
            value={motDePasse}
            onChange={(e) => setMotDePasse(e.target.value)}
            erreur={champs?.champ('motDePasse')}
          />
          <label className="afficher-mdp">
            <input type="checkbox" checked={visible} onChange={(e) => setVisible(e.target.checked)} />
            Afficher le mot de passe
          </label>
          <button type="submit" className="bouton principal large" disabled={envoi}>
            {envoi ? 'Connexion…' : 'Se connecter'}
          </button>
        </form>
        <Link className="retour-accueil" to="/">Revenir à la page d’accueil</Link>
      </div>
      </div>
    </main>
  )
}
