import { useState } from 'react'
import { Link } from 'react-router-dom'
import { reservationsApi } from '../api/services'
import { Alerte, Chargement, Pagination, TitrePage, useChargement } from '../composants/commun'
import { TableauReservations } from '../composants/reservations'

const TAILLE = 10

export function MesReservations() {
  const [aVenir, setAVenir] = useState(true)
  const [page, setPage] = useState(0)
  const liste = useChargement(() => reservationsApi.miennes({ aVenir, page, size: TAILLE }), `${aVenir}-${page}`)

  return (
    <>
      <TitrePage sousTitre="Suivez vos demandes, leurs décisions et votre historique.">Mes réservations</TitrePage>

      <fieldset className="bascule">
        <legend className="sr-seulement">Réservations à afficher</legend>
        <label>
          <input
            type="radio"
            name="periode"
            checked={aVenir}
            onChange={() => {
              setAVenir(true)
              setPage(0)
            }}
          />{' '}
          À venir
        </label>
        <label>
          <input
            type="radio"
            name="periode"
            checked={!aVenir}
            onChange={() => {
              setAVenir(false)
              setPage(0)
            }}
          />{' '}
          Tout l'historique
        </label>
      </fieldset>

      <Alerte>{liste.erreur}</Alerte>
      {!liste.donnees && liste.enCours && <Chargement />}
      {liste.donnees && (
        <>
          <TableauReservations
            reservations={liste.donnees.content}
            onChange={liste.recharger}
            legende={aVenir ? 'Mes réservations à venir' : 'Toutes mes réservations'}
          />
          <Pagination page={page} taille={TAILLE} total={liste.donnees.totalElements} onChange={setPage} />
        </>
      )}
      <p className="liens">
        <Link className="bouton principal" to="/espaces">
          Chercher un espace
        </Link>
      </p>
    </>
  )
}
