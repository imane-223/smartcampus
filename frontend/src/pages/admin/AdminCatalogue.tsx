import { useRef, useState, type FormEvent } from 'react'
import { ErreurApi, messageDe } from '../../api/client'
import { catalogueApi } from '../../api/services'
import type { Batiment, CategorieEspace } from '../../api/types'
import { Alerte, BoutonAConfirmer, Champ, Chargement, Succes, TitrePage, Vide, useChargement } from '../../composants/commun'

export function AdminCatalogue() {
  return (
    <>
      <TitrePage sousTitre="Ces listes alimentent la création et les filtres des espaces.">Catégories et bâtiments</TitrePage>
      <div className="deux-colonnes">
        <GestionListe type="categorie" />
        <GestionListe type="batiment" />
      </div>
    </>
  )
}

function GestionListe({ type }: { type: 'categorie' | 'batiment' }) {
  const categorie = type === 'categorie'
  const titre = categorie ? 'Catégories d’espaces' : 'Bâtiments'
  const liste = useChargement<(Batiment | CategorieEspace)[]>(
    () => categorie ? catalogueApi.categories() : catalogueApi.batiments(), type,
  )
  const [edition, setEdition] = useState<{ id: number | null; code: string; nom: string }>()
  const [erreur, setErreur] = useState<unknown>()
  const [succes, setSucces] = useState<string>()
  const [envoi, setEnvoi] = useState(false)
  const formulaire = useRef<HTMLHeadingElement>(null)

  function ouvrir(element?: Batiment | CategorieEspace) {
    setErreur(undefined)
    setSucces(undefined)
    setEdition({ id: element?.id ?? null, nom: element?.nom ?? '', code: element && 'code' in element ? element.code : '' })
    requestAnimationFrame(() => formulaire.current?.focus())
  }

  async function enregistrer(evenement: FormEvent) {
    evenement.preventDefault()
    if (!edition) return
    setErreur(undefined)
    setEnvoi(true)
    try {
      const nom = edition.nom.trim()
      const resultat = categorie
        ? await catalogueApi.enregistrerCategorie(edition.id, { nom, code: edition.code.trim() })
        : await catalogueApi.enregistrerBatiment(edition.id, nom)
      setSucces(`« ${resultat.nom} » a été enregistré.`)
      setEdition(undefined)
      liste.recharger()
    } catch (e) {
      setErreur(e)
    } finally {
      setEnvoi(false)
    }
  }

  async function supprimer(element: Batiment) {
    setErreur(undefined)
    setSucces(undefined)
    try {
      await (categorie ? catalogueApi.supprimerCategorie(element.id) : catalogueApi.supprimerBatiment(element.id))
      if (edition?.id === element.id) setEdition(undefined)
      setSucces(`« ${element.nom} » a été supprimé.`)
      liste.recharger()
    } catch (e) {
      setErreur(e)
    }
  }

  const validation = erreur instanceof ErreurApi ? erreur : undefined

  return (
    <section className="carte" aria-labelledby={`gestion-${type}`}>
      <div className="ligne-entete">
        <h2 id={`gestion-${type}`}>{titre}</h2>
        <button type="button" className="bouton principal" onClick={() => ouvrir()}>
          {categorie ? 'Nouvelle catégorie' : 'Nouveau bâtiment'}
        </button>
      </div>
      <Alerte>{liste.erreur || (!!erreur && messageDe(erreur))}</Alerte>
      {succes && <Succes>{succes}</Succes>}
      {edition && (
        <form className="formulaire-interne" onSubmit={enregistrer}>
          <h3 ref={formulaire} tabIndex={-1}>{edition.id === null ? 'Ajouter au catalogue' : 'Modifier dans le catalogue'}</h3>
          <Champ libelle={categorie ? 'Nom de la catégorie' : 'Nom du bâtiment'} required
            maxLength={categorie ? 100 : 60} erreur={validation?.champ('nom')} value={edition.nom}
            onChange={(e) => setEdition({ ...edition, nom: e.target.value })} />
          {categorie && (
            <Champ libelle="Code de la catégorie" required maxLength={40} pattern="[A-Za-z0-9][A-Za-z0-9_\-]*"
              erreur={validation?.champ('code')} value={edition.code} aide="Lettres, chiffres, tirets et underscores."
              onChange={(e) => setEdition({ ...edition, code: e.target.value })} />
          )}
          <div className="liens">
            <button className="bouton principal" type="submit" disabled={envoi}>Enregistrer</button>
            <button className="bouton secondaire" type="button" onClick={() => setEdition(undefined)} disabled={envoi}>Fermer</button>
          </div>
        </form>
      )}
      {liste.enCours && !liste.donnees && <Chargement />}
      {liste.donnees?.length === 0 && <Vide>{categorie ? 'Aucune catégorie.' : 'Aucun bâtiment.'}</Vide>}
      {!!liste.donnees?.length && (
        <ul className="liste-gestion">
          {liste.donnees.map((element) => (
            <li key={element.id}>
              <div>
                <strong>{element.nom}</strong>
                {'code' in element && <small className="discret">{element.code}</small>}
              </div>
              <div className="liens">
                <button type="button" className="bouton secondaire" aria-label={`Modifier ${element.nom}`}
                  onClick={() => ouvrir(element)}>Modifier</button>
                <BoutonAConfirmer libelle="Supprimer" libelleAccessible={`Supprimer ${element.nom}`}
                  confirmation={`Supprimer « ${element.nom} » ?`} onConfirmer={() => supprimer(element)} />
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
