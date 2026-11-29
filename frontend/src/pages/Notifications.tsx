import { useState } from 'react'
import { Link } from 'react-router-dom'
import { messageDe } from '../api/client'
import { notificationsApi } from '../api/services'
import { Alerte, Chargement, Pagination, Pastille, TitrePage, Vide, useChargement } from '../composants/commun'
import { useConnecte } from '../session/Session'
import { dateCampus, dateEnClair } from '../temps/campus'

const TAILLE = 12

export function Notifications() {
  const { regles } = useConnecte()
  const [page, setPage] = useState(0)
  const [enCours, setEnCours] = useState<number>()
  const [erreur, setErreur] = useState<string>()
  const liste = useChargement(() => notificationsApi.lister(page, TAILLE), `notifications-${page}`)

  async function lire(id: number) {
    setErreur(undefined)
    setEnCours(id)
    try {
      await notificationsApi.lire(id)
      liste.recharger()
    } catch (ex) {
      setErreur(messageDe(ex))
    } finally {
      setEnCours(undefined)
    }
  }

  return (
    <>
      <TitrePage>Notifications</TitrePage>
      <Alerte>{erreur || liste.erreur}</Alerte>
      {liste.enCours && !liste.donnees && <Chargement />}
      {liste.donnees?.content.length === 0 && <Vide>Aucune notification.</Vide>}
      <ul className="liste-panneaux">
        {liste.donnees?.content.map((n) => (
          <li key={n.id} className="carte">
            <div className="ligne-entete">
              <strong>{n.message}</strong>
              {!n.lue && <Pastille etat="EN_ATTENTE">Non lue</Pastille>}
            </div>
            <small className="discret">{dateEnClair(dateCampus(n.creeLe, regles.decalages))}</small>
            <div className="liens">
              <Link to={n.typeObjet === 'SIGNALEMENT' ? `/signalements/${n.objetId}` : `/reservations/${n.objetId}`}>Voir le détail</Link>
              {!n.lue && <button type="button" className="bouton secondaire" disabled={!!enCours}
                aria-label={`Marquer la notification n° ${n.id} comme lue`} onClick={() => void lire(n.id)}>Marquer comme lue</button>}
            </div>
          </li>
        ))}
      </ul>
      <Pagination page={page} taille={TAILLE} total={liste.donnees?.totalElements ?? 0} onChange={setPage} />
    </>
  )
}
