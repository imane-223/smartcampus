import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { espacesApi, type FiltresEspaces } from '../api/services'
import type { Espace, StatutEspace } from '../api/types'
import { ChampsEspaces, StatutEspacePastille, useCatalogueEspaces } from '../composants/ChampsEspaces'
import { Alerte, Champ, Chargement, Pagination, TitrePage, Vide, useChargement } from '../composants/commun'
import { SaisieCreneau, creneauComplet, type Creneau } from '../composants/SaisieCreneau'
import { useConnecte } from '../session/Session'
import { creneauEnClair, depuisCampus } from '../temps/campus'

const TAILLE = 12

const etageEnClair = (etage: number) =>
  etage === 0 ? 'rez-de-chaussée' : etage < 0 ? `sous-sol ${-etage}` : `étage ${etage}`

/** Carte d'un espace. L'interdiction de réserver se lit ici, avant tout formulaire. */
export function CarteEspace({ espace, creneau }: { espace: Espace; creneau?: Creneau }) {
  const lien =
    creneau && creneauComplet(creneau)
      ? `/espaces/${espace.id}?date=${creneau.date}&debut=${creneau.debut}&fin=${creneau.fin}`
      : `/espaces/${espace.id}`
  return (
    <li className="carte carte-espace">
      <div className="ligne-entete">
        <span className="code-espace">{espace.code}</span>
        <StatutEspacePastille statut={espace.statut} />
      </div>
      <h3><Link to={lien}>{espace.libelle}</Link></h3>
      <p className="categorie-espace">{espace.categorie}</p>
      <p className="meta-espace"><span>{espace.capacite} places</span><span>{espace.batiment}, {etageEnClair(espace.etage)}</span></p>
      {espace.equipements.length > 0 && (
        <p className="discret">{espace.equipements.map((e) => e.libelle).join(' · ')}</p>
      )}
      {!espace.reservableParMoi && (
        <p className="non-reservable">
          <span className="pastille etat-terminee">Non réservable</span> {espace.motifNonReservable}
        </p>
      )}
    </li>
  )
}

export function Espaces() {
  const { regles } = useConnecte()
  const catalogue = useCatalogueEspaces()
  const equipements = useChargement(espacesApi.equipements, 'equipements')

  // Ce que l'utilisateur saisit, et ce qui a été soumis : la recherche ne part qu'à la validation.
  const [categorieId, setCategorie] = useState('')
  const [capaciteMin, setCapaciteMin] = useState('')
  const [batimentId, setBatiment] = useState('')
  const [statut, setStatut] = useState<StatutEspace | ''>('')
  const [equipementIds, setEquipements] = useState<number[]>([])
  const [q, setQ] = useState('')
  const [creneau, setCreneau] = useState<Creneau>({ date: '', debut: '', fin: '' })
  const [erreurCreneau, setErreurCreneau] = useState<string>()
  const [soumis, setSoumis] = useState<{ filtres: FiltresEspaces; creneau?: Creneau }>({ filtres: {} })
  const [page, setPage] = useState(0)

  const resultats = useChargement(
    () => espacesApi.rechercher({ ...soumis.filtres, page, size: TAILLE }),
    JSON.stringify([soumis.filtres, page]),
  )

  function chercher(evenement: FormEvent) {
    evenement.preventDefault()
    const filtres: FiltresEspaces = { categorieId, capaciteMin, batimentId, statut, q, equipementIds: equipementIds.join(',') }
    const partiel = Boolean(creneau.date || creneau.debut || creneau.fin)
    if (partiel && !creneauComplet(creneau)) {
      setErreurCreneau('Pour chercher par disponibilité, indiquez la date, le début et la fin.')
      return
    }
    setErreurCreneau(undefined)
    if (creneauComplet(creneau)) {
      filtres.debut = depuisCampus(creneau.date, creneau.debut, regles.decalages)
      filtres.fin = depuisCampus(creneau.date, creneau.fin, regles.decalages)
    }
    setPage(0)
    setSoumis({ filtres, creneau: creneauComplet(creneau) ? creneau : undefined })
  }

  function reinitialiser() {
    setCategorie('')
    setCapaciteMin('')
    setBatiment('')
    setStatut('')
    setEquipements([])
    setQ('')
    setCreneau({ date: '', debut: '', fin: '' })
    setErreurCreneau(undefined)
    setPage(0)
    setSoumis({ filtres: {} })
  }

  const total = resultats.donnees?.totalElements ?? 0

  return (
    <>
      <TitrePage sousTitre="Trouvez un espace et consultez ses disponibilités.">
        Espaces
      </TitrePage>

      <form className="carte filtres" onSubmit={chercher} aria-label="Filtres de recherche">
        <div className="grille-filtres">
          <Champ libelle="Recherche" type="search" name="q" placeholder="Code ou libellé" value={q} onChange={(e) => setQ(e.target.value)} />
          <ChampsEspaces catalogue={catalogue} categorie={categorieId} batiment={batimentId} statut={statut}
            onCategorie={setCategorie} onBatiment={setBatiment} onStatut={setStatut} />
          <Champ
            libelle="Capacité minimale"
            type="number"
            name="capaciteMin"
            min={1}
            inputMode="numeric"
            value={capaciteMin}
            onChange={(e) => setCapaciteMin(e.target.value)}
          />
        </div>
        <fieldset>
          <legend>Équipements (l’espace doit tous les posséder)</legend>
          <Alerte>{equipements.erreur}</Alerte>
          {!equipements.donnees && equipements.enCours && <Chargement />}
          <div className="cases">
            {equipements.donnees?.map((equipement) => (
              <label key={equipement.id}>
                <input
                  type="checkbox"
                  checked={equipementIds.includes(equipement.id)}
                  onChange={(e) =>
                    setEquipements(
                      e.target.checked
                        ? [...equipementIds, equipement.id]
                        : equipementIds.filter((id) => id !== equipement.id),
                    )
                  }
                />{' '}
                {equipement.libelle}
              </label>
            ))}
          </div>
        </fieldset>
        <fieldset>
          <legend>Disponible sur un créneau (facultatif, heure du campus)</legend>
          <SaisieCreneau regles={regles} valeur={creneau} onChange={setCreneau} facultatif />
          <Alerte>{erreurCreneau}</Alerte>
        </fieldset>
        <div className="liens">
          <button type="submit" className="bouton principal">
            Rechercher
          </button>
          <button type="button" className="bouton secondaire" onClick={reinitialiser}>
            Réinitialiser
          </button>
        </div>
      </form>

      <section aria-labelledby="titre-resultats" className="bloc">
        <h2 id="titre-resultats">Espaces disponibles à la consultation</h2>
        <Alerte>{resultats.erreur}</Alerte>
        {/* Le nombre de résultats est annoncé après chaque recherche. */}
        <p role="status" className="compteur">
          {resultats.enCours
            ? 'Recherche en cours…'
            : resultats.donnees &&
              `${total} espace${total > 1 ? 's' : ''}${
                soumis.creneau
                  ? ` libre${total > 1 ? 's' : ''} le ${creneauEnClair(
                      soumis.filtres.debut!,
                      soumis.filtres.fin!,
                      regles.decalages,
                    )}`
                  : ''
              }`}
        </p>
        {!resultats.donnees && resultats.enCours && <Chargement />}
        {resultats.donnees && total === 0 && <Vide>Aucun espace pour ces filtres.</Vide>}
        {resultats.donnees && (
          <>
            <ul className="grille-cartes">
              {resultats.donnees.content.map((espace) => (
                <CarteEspace key={espace.id} espace={espace} creneau={soumis.creneau} />
              ))}
            </ul>
            <Pagination page={page} taille={TAILLE} total={total} onChange={setPage} />
          </>
        )}
      </section>
    </>
  )
}
