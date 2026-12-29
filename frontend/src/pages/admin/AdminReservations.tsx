import { useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { espacesApi, reservationsApi } from '../../api/services'
import { LIBELLE_ETAT, type EtatReservation } from '../../api/types'
import { Alerte, Chargement, Liste, Pagination, TitrePage, useChargement } from '../../composants/commun'
import { TableauReservations } from '../../composants/reservations'

const TAILLE = 15

export function AdminReservations() {
  const [espaceId, setEspaceId] = useState('')
  const [parametres, changerParametres] = useSearchParams()
  const choix = parametres.get('statut')
  const statut: EtatReservation | '' = choix && Object.hasOwn(LIBELLE_ETAT, choix) ? choix as EtatReservation : ''
  const [page, setPage] = useState(0)
  const espaces = useChargement(() => espacesApi.options(true), 'tous-espaces')
  const liste = useChargement(
    () => reservationsApi.toutes({ espaceId, statut, page, size: TAILLE }),
    `${espaceId}-${statut}-${page}`,
  )

  return (
    <>
      <TitrePage sousTitre="Traitez les demandes et consultez l’historique des créneaux.">
        Toutes les réservations
      </TitrePage>
      <div className="carte filtres grille-filtres">
        <Liste
          libelle="Espace"
          value={espaceId}
          onChange={(e) => {
            setEspaceId(e.target.value)
            setPage(0)
          }}
        >
          <option value="">Tous les espaces</option>
          {(espaces.donnees ?? []).map((e) => (
            <option key={e.id} value={e.id}>
              {e.code} — {e.libelle}
            </option>
          ))}
        </Liste>
        <Liste libelle="État" value={statut} onChange={(e) => {
          changerParametres(e.target.value ? { statut: e.target.value } : {}, { replace: true })
          setPage(0)
        }}>
          <option value="">Tous les états</option>
          {Object.entries(LIBELLE_ETAT).map(([etat, libelle]) => <option key={etat} value={etat}>{libelle}</option>)}
        </Liste>
      </div>
      <Alerte>{liste.erreur || espaces.erreur}</Alerte>
      {liste.enCours && !liste.donnees && <Chargement />}
      {liste.donnees && (
        <>
          <p role="status" className="compteur">
            {liste.donnees.totalElements} réservation{liste.donnees.totalElements > 1 ? 's' : ''}
          </p>
          <TableauReservations
            reservations={liste.donnees.content}
            avecAuteur
            onChange={liste.recharger}
            legende="Toutes les réservations"
          />
          <Pagination page={page} taille={TAILLE} total={liste.donnees.totalElements} onChange={setPage} />
        </>
      )}
    </>
  )
}
