import { Link, useParams } from 'react-router-dom'
import { reservationsApi } from '../api/services'
import { Alerte, Chargement, TitrePage, useChargement } from '../composants/commun'
import { TableauReservations } from '../composants/reservations'
import { useConnecte } from '../session/Session'

export function FicheReservation() {
  const { id } = useParams()
  const { utilisateur } = useConnecte()
  const reservation = useChargement(() => reservationsApi.consulter(Number(id)), `reservation-${id}`)
  return (
    <>
      <Link className="retour" to="/reservations">← Mes réservations</Link>
      <TitrePage>{`Réservation n° ${id ?? ''}`}</TitrePage>
      <Alerte>{reservation.erreur}</Alerte>
      {reservation.enCours && !reservation.donnees && <Chargement />}
      {reservation.donnees && <TableauReservations legende="Détail de la réservation" reservations={[reservation.donnees]}
        avecAuteur={utilisateur.role === 'ADMINISTRATEUR'} onChange={reservation.recharger} />}
    </>
  )
}
