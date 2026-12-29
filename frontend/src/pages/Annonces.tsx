import { useState, type FormEvent } from 'react'
import { messageDe } from '../api/client'
import { annoncesApi } from '../api/services'
import { LIBELLE_ROLE, type Annonce, type AnnonceSaisie } from '../api/types'
import { Alerte, BoutonAConfirmer, Champ, Chargement, Liste, Pagination, Pastille, Succes, Texte, TitrePage, Vide, useChargement } from '../composants/commun'
import { useConnecte } from '../session/Session'
import { ajouterJours, aujourdHui, dateCampus, dateEnClair, depuisCampus, heureCampus } from '../temps/campus'

const TAILLE = 12

export function ListeAnnonces({ annonces, administration = false, rendreActions }: {
  annonces: Annonce[]
  administration?: boolean
  rendreActions?: (a: Annonce) => React.ReactNode
}) {
  const { regles } = useConnecte()
  if (!annonces.length) return <Vide>Aucune annonce à afficher.</Vide>
  return (
    <ul className="liste-panneaux">
      {annonces.map((a) => {
        const retiree = !!a.retireeLe
        const expiree = Date.parse(a.expireLe) <= Date.now()
        return (
          <li key={a.id} className="carte annonce">
            <div className="ligne-entete">
              <h2>{a.titre}</h2>
              {administration && <Pastille etat={retiree || expiree ? 'ARCHIVE' : 'ACTIF'}>
                {retiree ? 'Retirée' : expiree ? 'Expirée' : 'Publiée'}
              </Pastille>}
            </div>
            <small className="discret">{dateEnClair(dateCampus(a.publieeLe, regles.decalages))}
              {administration && ` · ${a.publicRole ? LIBELLE_ROLE[a.publicRole] : 'Tout le campus'} · Jusqu’au ${dateEnClair(dateCampus(a.expireLe, regles.decalages))}`}
            </small>
            <p className="texte-libre">{a.contenu}</p>
            {a.ficheNom && <p><a href={annoncesApi.fiche(a.id)} download={a.ficheNom}>Télécharger {a.ficheNom}</a></p>}
            {rendreActions?.(a)}
          </li>
        )
      })}
    </ul>
  )
}

export function Annonces({ administration = false }: { administration?: boolean }) {
  const { regles } = useConnecte()
  const [page, setPage] = useState(0)
  const liste = useChargement(() => administration ? annoncesApi.gerer(page, TAILLE) : annoncesApi.lister(page, TAILLE),
    `annonces-${administration}-${page}`)
  const [edition, setEdition] = useState<{ id: number | null; titre: string; contenu: string;
    publicRole: AnnonceSaisie['publicRole']; date: string; heure: string;
    ficheNom?: string | null; fiche?: File; retirerFiche?: boolean }>()
  const [erreur, setErreur] = useState<string>()
  const [succes, setSucces] = useState<string>()
  const [envoi, setEnvoi] = useState(false)

  function ouvrir(a?: Annonce) {
    setErreur(undefined)
    setSucces(undefined)
    setEdition(a ? {
      id: a.id, titre: a.titre, contenu: a.contenu, publicRole: a.publicRole, ficheNom: a.ficheNom,
      date: dateCampus(a.expireLe, regles.decalages), heure: heureCampus(a.expireLe, regles.decalages),
    } : { id: null, titre: '', contenu: '', publicRole: null,
      date: ajouterJours(aujourdHui(regles.decalages), 7), heure: '18:00' })
  }

  async function enregistrer(e: FormEvent) {
    e.preventDefault()
    if (!edition) return
    setErreur(undefined)
    if (edition.fiche && (edition.fiche.size === 0 || edition.fiche.size > 5 * 1024 * 1024)) {
      setErreur('Choisissez une fiche PDF non vide de 5 Mo maximum.')
      return
    }
    setEnvoi(true)
    try {
      const { titre, contenu, publicRole, date, heure } = edition
      await annoncesApi.enregistrer(edition.id, { titre, contenu, publicRole, expireLe: depuisCampus(date, heure, regles.decalages) },
        edition.fiche, edition.retirerFiche)
      setEdition(undefined)
      setSucces('Annonce enregistrée.')
      setPage(0)
      liste.recharger()
    } catch (ex) {
      setErreur(messageDe(ex))
    } finally {
      setEnvoi(false)
    }
  }

  async function retirer(a: Annonce) {
    setErreur(undefined)
    try {
      await annoncesApi.retirer(a.id)
      setSucces('Annonce retirée.')
      if (edition?.id === a.id) setEdition(undefined)
      liste.recharger()
    } catch (ex) {
      setErreur(messageDe(ex))
    }
  }

  return (
    <>
      <div className="en-tete-actions">
        <TitrePage>{administration ? 'Gérer les annonces' : 'Annonces du campus'}</TitrePage>
        {administration && !edition && <button type="button" className="bouton principal" onClick={() => ouvrir()}>Nouvelle annonce</button>}
      </div>
      <Alerte>{erreur || liste.erreur}</Alerte>
      {succes && <Succes>{succes}</Succes>}
      {edition && administration && (
        <form key={edition.id ?? 'nouvelle'} onSubmit={enregistrer} className="carte bloc" aria-label="Édition de l’annonce">
          <h2>{edition.id === null ? 'Publier une annonce' : 'Modifier l’annonce'}</h2>
          <Champ libelle="Titre" required maxLength={120} value={edition.titre} onChange={(e) => setEdition({ ...edition, titre: e.target.value })} />
          <Texte libelle="Texte de l’annonce" required maxLength={3000} rows={5} value={edition.contenu}
            onChange={(e) => setEdition({ ...edition, contenu: e.target.value })} />
          <div className="grille-filtres">
            <Liste libelle="Public" value={edition.publicRole ?? ''}
              onChange={(e) => setEdition({ ...edition, publicRole: (e.target.value || null) as AnnonceSaisie['publicRole'] })}>
              <option value="">Tout le campus</option><option value="ETUDIANT">Étudiants</option><option value="ENSEIGNANT">Enseignants</option>
            </Liste>
            <Champ libelle="Date de fin d’affichage" type="date" required min={aujourdHui(regles.decalages)}
              value={edition.date} onChange={(e) => setEdition({ ...edition, date: e.target.value })} />
            <Champ libelle="Heure de fin (campus)" type="time" required value={edition.heure}
              onChange={(e) => setEdition({ ...edition, heure: e.target.value })} />
          </div>
          <Champ libelle={edition.ficheNom ? 'Remplacer la fiche PDF' : 'Fiche d’annonce (facultative)'}
            type="file" accept="application/pdf,.pdf" aide="PDF de 5 Mo maximum."
            onChange={(e) => setEdition({ ...edition, fiche: e.target.files?.[0], retirerFiche: false })} />
          {edition.ficheNom && !edition.fiche && <label className="fiche-annonce-option">
            <input type="checkbox" checked={edition.retirerFiche ?? false}
              onChange={(e) => setEdition({ ...edition, retirerFiche: e.target.checked })} />
            Retirer la fiche {edition.ficheNom}
          </label>}
          <div className="liens">
            <button type="submit" className="bouton principal" disabled={envoi}>{edition.id === null ? 'Publier' : 'Enregistrer'}</button>
            <button type="button" className="bouton secondaire" disabled={envoi} onClick={() => setEdition(undefined)}>Fermer</button>
          </div>
        </form>
      )}
      {liste.enCours && !liste.donnees && <Chargement />}
      {liste.donnees && <ListeAnnonces annonces={liste.donnees.content} administration={administration}
        rendreActions={administration ? (a) => !a.retireeLe && (
          <div className="liens">
            <button type="button" className="bouton secondaire" aria-label={`Modifier ${a.titre}`} onClick={() => ouvrir(a)}>Modifier</button>
            <BoutonAConfirmer libelle="Retirer" libelleAccessible={`Retirer ${a.titre}`} confirmation="Retirer cette annonce ?"
              onConfirmer={() => retirer(a)} />
          </div>
        ) : undefined} />}
      <Pagination page={page} taille={TAILLE} total={liste.donnees?.totalElements ?? 0} onChange={setPage} />
    </>
  )
}
