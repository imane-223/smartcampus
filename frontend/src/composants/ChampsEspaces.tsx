import { catalogueApi } from '../api/services'
import { LIBELLE_ESPACE, type StatutEspace } from '../api/types'
import { Alerte, Liste, Pastille, useChargement } from './commun'

export function useCatalogueEspaces() {
  return useChargement(async () => {
    const [categories, batiments] = await Promise.all([catalogueApi.categories(), catalogueApi.batiments()])
    return { categories, batiments }
  }, 'catalogue-espaces')
}

export function ChampsEspaces({
  catalogue, categorie, batiment, statut, onCategorie, onBatiment, onStatut, choix = true, archive = false, erreurs,
}: {
  catalogue: ReturnType<typeof useCatalogueEspaces>
  categorie: string
  batiment: string
  statut: StatutEspace | ''
  onCategorie: (valeur: string) => void
  onBatiment: (valeur: string) => void
  onStatut: (valeur: StatutEspace | '') => void
  choix?: boolean
  archive?: boolean
  erreurs?: { categorie?: string; batiment?: string; statut?: string }
}) {
  return (
    <>
      <Liste libelle="Catégorie" name="categorieId" value={categorie} required={!choix} erreur={erreurs?.categorie}
        disabled={catalogue.enCours || !!catalogue.erreur} onChange={(e) => onCategorie(e.target.value)}>
        <option value="">{choix ? 'Toutes les catégories' : 'Choisir une catégorie'}</option>
        {catalogue.donnees?.categories.map((c) => <option key={c.id} value={c.id}>{c.nom}</option>)}
      </Liste>
      <Liste libelle="Bâtiment" name="batimentId" value={batiment} required={!choix} erreur={erreurs?.batiment}
        disabled={catalogue.enCours || !!catalogue.erreur} onChange={(e) => onBatiment(e.target.value)}>
        <option value="">{choix ? 'Tous les bâtiments' : 'Choisir un bâtiment'}</option>
        {catalogue.donnees?.batiments.map((b) => <option key={b.id} value={b.id}>{b.nom}</option>)}
      </Liste>
      <Liste libelle="État" name="statut" value={statut} erreur={erreurs?.statut}
        onChange={(e) => onStatut(e.target.value as StatutEspace | '')}>
        {choix && <option value="">Tous les états</option>}
        {Object.entries(LIBELLE_ESPACE).filter(([s]) => archive || s !== 'ARCHIVE')
          .map(([s, nom]) => <option key={s} value={s}>{nom}</option>)}
      </Liste>
      {catalogue.erreur && <Alerte>{catalogue.erreur}</Alerte>}
    </>
  )
}

export function StatutEspacePastille({ statut }: { statut: StatutEspace }) {
  return <Pastille etat={statut}>{LIBELLE_ESPACE[statut]}</Pastille>
}
