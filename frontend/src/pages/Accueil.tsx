import { Link } from 'react-router-dom'
import { annoncesApi, reservationsApi, statistiquesApi } from '../api/services'
import { Alerte, Chargement, TitrePage, useChargement } from '../composants/commun'
import { TableauReservations } from '../composants/reservations'
import { useConnecte } from '../session/Session'
import { decalageEnClair, heureEnClair } from '../temps/campus'
import { ListeAnnonces } from './Annonces'
import { Synthese } from './admin/AdminStatistiques'

function SyntheseAdministration() {
  const stats = useChargement(() => statistiquesApi.lire(), 'statistiques-accueil')
  return (
    <section className="bloc" aria-labelledby="titre-synthese">
      <div className="ligne-entete"><h2 id="titre-synthese">Activité du campus</h2><Link to="/admin/tableau-de-bord">Voir le tableau de bord</Link></div>
      <Alerte>{stats.erreur}</Alerte>
      {stats.enCours && !stats.donnees && <Chargement />}
      {stats.donnees && <Synthese statistiques={stats.donnees} />}
    </section>
  )
}

const JOURS: Record<string, string> = {
  MONDAY: 'lundi', TUESDAY: 'mardi', WEDNESDAY: 'mercredi', THURSDAY: 'jeudi',
  FRIDAY: 'vendredi', SATURDAY: 'samedi', SUNDAY: 'dimanche',
}

const duree = (minutes: number) => minutes % 60 === 0 ? `${minutes / 60} h`
  : `${Math.floor(minutes / 60)} h ${minutes % 60} min`

export function Accueil() {
  const { utilisateur, regles } = useConnecte()
  const admin = utilisateur.role === 'ADMINISTRATEUR'
  const aVenir = useChargement(() => reservationsApi.miennes({ aVenir: true, size: 5 }), 'accueil')
  const annonces = useChargement(() => annoncesApi.lister(0, 3), 'annonces-accueil')

  return (
    <>
      <section className="accueil-hero">
        <div>
          <p className="institution">ENSA Khouribga</p>
          <TitrePage sousTitre="Retrouvez les espaces, vos réservations et la vie du campus." nom={`${utilisateur.prenom} ${utilisateur.nom}`}>Bonjour</TitrePage>
        </div>
        <Link className="bouton principal" to="/espaces">Chercher un espace <span aria-hidden="true">→</span></Link>
      </section>

      {admin && <SyntheseAdministration />}

      <div className="raccourcis bloc">
        <Link className="carte raccourci" to="/espaces"><span aria-hidden="true">▦</span><div><strong>Espaces</strong><small>Consulter les disponibilités</small></div></Link>
        <Link className="carte raccourci" to="/reservations"><span aria-hidden="true">◫</span><div><strong>Mes réservations</strong><small>Suivre mes demandes</small></div></Link>
        <Link className="carte raccourci" to="/signalements"><span aria-hidden="true">◈</span><div><strong>Signalements</strong>
          <small>{admin ? 'Traiter les signalements du campus' : 'Signaler un problème dans un espace'}</small></div></Link>
      </div>

      <section aria-labelledby="titre-a-venir" className="bloc">
        <div className="ligne-entete"><h2 id="titre-a-venir">Vos prochaines réservations</h2>
          <Link to="/reservations">Voir mon historique</Link></div>
        <Alerte>{aVenir.erreur}</Alerte>
        {aVenir.enCours && !aVenir.donnees && <Chargement />}
        {aVenir.donnees && <TableauReservations reservations={aVenir.donnees.content} onChange={aVenir.recharger}
          legende="Vos prochaines réservations" />}
      </section>

      <section aria-labelledby="titre-annonces" className="bloc">
        <div className="ligne-entete"><h2 id="titre-annonces">Annonces du campus</h2><Link to="/annonces">Toutes les annonces</Link></div>
        <Alerte>{annonces.erreur}</Alerte>
        {annonces.enCours && !annonces.donnees && <Chargement />}
        {annonces.donnees && <ListeAnnonces annonces={annonces.donnees.content} />}
      </section>

      <details className="carte bloc">
        <summary>Horaires et délais de réservation</summary>
        <ul>
          <li>De {heureEnClair(regles.ouverture)} à {heureEnClair(regles.fermeture)} en heure du campus
            ({decalageEnClair(regles.decalageMinutes)}), le {regles.joursOuverts.map((j) => JOURS[j]).join(', ')}.</li>
          <li>Demande au moins {duree(regles.delaiDemandeMinutes)} et au plus {regles.horizonJours} jours à l’avance.</li>
          {!admin && <li>Annulation jusqu’à {duree(regles.delaiAnnulationMinutes)} avant le début, avec un motif.</li>}
        </ul>
      </details>
    </>
  )
}
