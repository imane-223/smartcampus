import { useRef, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { ErreurApi, messageDe } from '../../api/client'
import { espacesApi, type FiltresEspaces } from '../../api/services'
import type { Espace, EspaceSaisie, StatutEspace } from '../../api/types'
import { ChampsEspaces, StatutEspacePastille, useCatalogueEspaces } from '../../composants/ChampsEspaces'
import { Alerte, Champ, Chargement, Pagination, Succes, TitrePage, Vide, useChargement } from '../../composants/commun'

const TAILLE = 15
const VIDE: EspaceSaisie = {
  code: '', libelle: '', categorieId: null, capacite: 30, batimentId: null, etage: 0, statut: 'ACTIF', equipementIds: [],
}

export function AdminEspaces() {
  const catalogue = useCatalogueEspaces()
  const equipements = useChargement(espacesApi.equipements, 'equipements')
  const [page, setPage] = useState(0)
  const [filtre, setFiltre] = useState<FiltresEspaces>({})
  const [soumis, setSoumis] = useState<FiltresEspaces>({})
  const espaces = useChargement(
    () => espacesApi.rechercher({ ...soumis, inclureInactifs: true, page, size: TAILLE }), JSON.stringify([soumis, page]),
  )
  const [edition, setEdition] = useState<{ id: number | null; saisie: EspaceSaisie }>()
  const [erreur, setErreur] = useState<unknown>()
  const [succes, setSucces] = useState<string>()
  const [envoi, setEnvoi] = useState(false)
  const titreFormulaire = useRef<HTMLHeadingElement>(null)

  function ouvrir(espace?: Espace) {
    setErreur(undefined)
    setSucces(undefined)
    setEdition(espace ? {
      id: espace.id,
      saisie: {
        code: espace.code, libelle: espace.libelle, categorieId: espace.categorieId, capacite: espace.capacite,
        batimentId: espace.batimentId, etage: espace.etage, statut: espace.statut, equipementIds: espace.equipements.map((e) => e.id),
      },
    } : { id: null, saisie: VIDE })
    requestAnimationFrame(() => titreFormulaire.current?.focus())
  }

  function modifier(champ: Partial<EspaceSaisie>) {
    setEdition((e) => e && { ...e, saisie: { ...e.saisie, ...champ } })
  }

  async function enregistrer(evenement: FormEvent) {
    evenement.preventDefault()
    if (!edition) return
    setErreur(undefined)
    setEnvoi(true)
    try {
      const espace = edition.id === null
        ? await espacesApi.creer(edition.saisie)
        : await espacesApi.modifier(edition.id, edition.saisie)
      setSucces(`Espace ${espace.code} ${edition.id === null ? 'créé' : 'enregistré'}.`)
      setEdition(undefined)
      espaces.recharger()
    } catch (e) {
      setErreur(e)
    } finally {
      setEnvoi(false)
    }
  }

  const validation = erreur instanceof ErreurApi ? erreur : undefined
  const saisie = edition?.saisie

  return (
    <>
      <div className="en-tete-actions">
        <TitrePage sousTitre="Créez un espace, mettez-le en maintenance ou archivez-le.">Gérer les espaces</TitrePage>
        <div className="liens">
          <Link to="/admin/catalogue" className="bouton secondaire">Catégories et bâtiments</Link>
          <button type="button" className="bouton principal" onClick={() => ouvrir()}>Nouvel espace</button>
        </div>
      </div>
      {succes && <Succes>{succes}</Succes>}
      {edition && saisie && (
        <section className="carte bloc" aria-labelledby="titre-formulaire-espace">
          <h2 id="titre-formulaire-espace" ref={titreFormulaire} tabIndex={-1}>
            {edition.id === null ? 'Nouvel espace' : `Modifier ${saisie.code}`}
          </h2>
          <form onSubmit={enregistrer} aria-label="Fiche de gestion de l’espace">
            <Alerte>{!!erreur && messageDe(erreur)}</Alerte>
            {catalogue.donnees && (!catalogue.donnees.categories.length || !catalogue.donnees.batiments.length) && (
              <p className="message message-info">Ajoutez une catégorie et un bâtiment dans le <Link to="/admin/catalogue">catalogue</Link>.</p>
            )}
            <div className="grille-filtres">
              <Champ libelle="Code" name="code" required maxLength={20} value={saisie.code}
                onChange={(e) => modifier({ code: e.target.value })} erreur={validation?.champ('code')} />
              <Champ libelle="Libellé" name="libelle" required maxLength={120} value={saisie.libelle}
                onChange={(e) => modifier({ libelle: e.target.value })} erreur={validation?.champ('libelle')} />
              <Champ libelle="Capacité" name="capacite" type="number" min={1} max={5000} required value={saisie.capacite}
                onChange={(e) => modifier({ capacite: Number(e.target.value) })} erreur={validation?.champ('capacite')} />
              <Champ libelle="Étage" name="etage" type="number" min={-5} max={50} required value={saisie.etage}
                onChange={(e) => modifier({ etage: Number(e.target.value) })} erreur={validation?.champ('etage')}
                aide="0 pour le rez-de-chaussée." />
              <ChampsEspaces catalogue={catalogue} categorie={String(saisie.categorieId ?? '')}
                erreurs={{ categorie: validation?.champ('categorieId'), batiment: validation?.champ('batimentId'),
                  statut: validation?.champ('statut') }}
                batiment={String(saisie.batimentId ?? '')} statut={saisie.statut} choix={false} archive
                onCategorie={(v) => modifier({ categorieId: v ? Number(v) : null })}
                onBatiment={(v) => modifier({ batimentId: v ? Number(v) : null })}
                onStatut={(v) => modifier({ statut: v || 'ACTIF' })} />
            </div>
            <fieldset>
              <legend>Équipements</legend>
              <Alerte>{equipements.erreur}</Alerte>
              {equipements.enCours && <Chargement />}
              <div className="cases">
                {equipements.donnees?.map((equipement) => (
                  <label key={equipement.id}>
                    <input type="checkbox" checked={saisie.equipementIds.includes(equipement.id)}
                      onChange={(e) => modifier({
                        equipementIds: e.target.checked ? [...saisie.equipementIds, equipement.id]
                          : saisie.equipementIds.filter((i) => i !== equipement.id),
                      })} /> {equipement.libelle}
                  </label>
                ))}
              </div>
            </fieldset>
            <div className="liens">
              <button type="submit" className="bouton principal" disabled={envoi || !saisie.categorieId || !saisie.batimentId || !equipements.donnees}>
                {envoi ? 'Enregistrement…' : 'Enregistrer'}
              </button>
              <button type="button" className="bouton secondaire" disabled={envoi} onClick={() => setEdition(undefined)}>
                Fermer sans enregistrer
              </button>
            </div>
          </form>
        </section>
      )}
      <form className="carte filtres" aria-label="Filtres de gestion" onSubmit={(e) => {
        e.preventDefault()
        setPage(0)
        setSoumis(filtre)
      }}>
        <div className="grille-filtres">
          <Champ libelle="Recherche" type="search" placeholder="Code ou libellé" value={filtre.q ?? ''}
            onChange={(e) => setFiltre({ ...filtre, q: e.target.value })} />
          <ChampsEspaces catalogue={catalogue} categorie={String(filtre.categorieId ?? '')}
            batiment={String(filtre.batimentId ?? '')} statut={filtre.statut ?? ''} archive
            onCategorie={(v) => setFiltre({ ...filtre, categorieId: v })}
            onBatiment={(v) => setFiltre({ ...filtre, batimentId: v })}
            onStatut={(v: StatutEspace | '') => setFiltre({ ...filtre, statut: v })} />
        </div>
        <button type="submit" className="bouton secondaire">Filtrer les espaces</button>
      </form>
      <Alerte>{espaces.erreur}</Alerte>
      {espaces.enCours && !espaces.donnees && <Chargement />}
      {espaces.donnees?.content.length === 0 && <Vide>Aucun espace pour ces filtres.</Vide>}
      {!!espaces.donnees?.content.length && (
        <div className="defilement" tabIndex={0} role="region" aria-label="Catalogue des espaces">
          <table>
            <caption className="sr-seulement">Catalogue des espaces</caption>
            <thead><tr><th scope="col">Code</th><th scope="col">Libellé</th><th scope="col">Catégorie</th>
              <th scope="col">Capacité</th><th scope="col">Bâtiment</th><th scope="col">État</th><th scope="col">Actions</th></tr></thead>
            <tbody>
              {espaces.donnees.content.map((espace) => (
                <tr key={espace.id}>
                  <th scope="row"><Link to={`/espaces/${espace.id}`}>{espace.code}</Link></th>
                  <td>{espace.libelle}</td><td>{espace.categorie}</td><td>{espace.capacite}</td><td>{espace.batiment}</td>
                  <td><StatutEspacePastille statut={espace.statut} /></td>
                  <td><button type="button" className="bouton secondaire" aria-label={`Modifier l'espace ${espace.code}`}
                    onClick={() => ouvrir(espace)}>Modifier</button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <Pagination page={page} taille={TAILLE} total={espaces.donnees?.totalElements ?? 0} onChange={setPage} />
    </>
  )
}
