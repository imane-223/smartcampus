import { Link } from 'react-router-dom'
import { LogoEnsa, LogoUsms } from '../composants/Identite'

const services = [
  { titre: 'Espaces', texte: 'Trouvez une salle et consultez ses disponibilités.' },
  { titre: 'Réservations', texte: 'Envoyez une demande et suivez sa décision.' },
  { titre: 'Signalements', texte: 'Signalez un problème et suivez son traitement.' },
  { titre: 'Annonces', texte: 'Retrouvez les nouvelles du campus.' },
]

export function Vitrine() {
  return (
    <main className="vitrine">
      <header className="vitrine-entete">
        <LogoEnsa />
        <strong>SmartCampus</strong>
        <LogoUsms />
      </header>
      <section className="vitrine-hero">
        <h1>Une université connectée, une expérience simplifiée.</h1>
        <p>La plateforme de l’ENSA Khouribga pour les étudiants, les enseignants et l’administration.</p>
        <Link className="vitrine-bouton" to="/connexion">Se connecter</Link>
      </section>
      <ul className="vitrine-services">
        {services.map((s) => (
          <li key={s.titre}>
            <h2>{s.titre}</h2>
            <p>{s.texte}</p>
          </li>
        ))}
      </ul>
      <div className="vitrine-photos">
        <img src="/identite/allee.jpg" alt="Allée principale du campus" />
        <img src="/identite/jardin.jpg" alt="Jardin du campus au coucher du soleil" />
        <img src="/identite/batiment.jpg" alt="Bâtiment du campus en fin de journée" />
      </div>
    </main>
  )
}
