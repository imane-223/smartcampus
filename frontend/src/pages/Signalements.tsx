import { useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { messageDe } from '../api/client'
import { espacesApi, signalementsApi } from '../api/services'
import {
  CATEGORIES_SIGNALEMENT, STATUTS_SIGNALEMENT, type CategorieSignalement, type DetailSignalement, type StatutSignalement,
} from '../api/types'
import { Alerte, Champ, Chargement, Liste, Pagination, Pastille, Succes, Texte, TitrePage, Vide, useChargement } from '../composants/commun'
import { useConnecte } from '../session/Session'
import { dateCampus, dateEnClair } from '../temps/campus'

const TAILLE = 12

export function Signalements() {
  const { utilisateur, regles } = useConnecte()
  const admin = utilisateur.role === 'ADMINISTRATEUR'
  const [query] = useSearchParams()
  const [nouveau, setNouveau] = useState(query.has('espace'))
  const [statut, setStatut] = useState<StatutSignalement | ''>('')
  const [page, setPage] = useState(0)
  const liste = useChargement(() => signalementsApi.lister(page, TAILLE, statut), `${page}-${statut}`)
  return (
    <>
      <div className="en-tete-actions">
        <TitrePage sousTitre={admin ? 'Suivez les problèmes signalés dans les espaces.' : 'Retrouvez vos signalements et leur traitement.'}>
          {admin ? 'Signalements du campus' : 'Mes signalements'}
        </TitrePage>
        {!admin && <button type="button" className="bouton principal" onClick={() => setNouveau(!nouveau)}>
          {nouveau ? 'Fermer le formulaire' : 'Signaler un problème'}
        </button>}
      </div>
      {nouveau && !admin && <FormulaireSignalement initial={query.get('espace') ?? ''} />}
      <div className="carte filtres formulaire-etroit">
        <Liste libelle="État" value={statut} onChange={(e) => { setPage(0); setStatut(e.target.value as StatutSignalement | '') }}>
          <option value="">Tous les états</option>
          {Object.entries(STATUTS_SIGNALEMENT).map(([code, nom]) => <option key={code} value={code}>{nom}</option>)}
        </Liste>
      </div>
      <Alerte>{liste.erreur}</Alerte>
      {liste.enCours && !liste.donnees && <Chargement />}
      {liste.donnees?.content.length === 0 && <Vide>Aucun signalement pour ces filtres.</Vide>}
      <ul className="liste-panneaux">
        {liste.donnees?.content.map((s) => (
          <li key={s.id} className="carte">
            <div className="ligne-entete">
              <h2><Link to={`/signalements/${s.id}`}>{s.titre}</Link></h2>
              <Pastille etat={s.statut}>{STATUTS_SIGNALEMENT[s.statut]}</Pastille>
            </div>
            <p className="discret">{s.espaceCode} · {CATEGORIES_SIGNALEMENT[s.categorie]} · {dateEnClair(dateCampus(s.creeLe, regles.decalages))}
              {admin && ` · ${s.auteur}`}</p>
          </li>
        ))}
      </ul>
      <Pagination page={page} taille={TAILLE} total={liste.donnees?.totalElements ?? 0} onChange={setPage} />
    </>
  )
}

function FormulaireSignalement({ initial }: { initial: string }) {
  const naviguer = useNavigate()
  const espaces = useChargement(() => espacesApi.options(), 'lieux-signalement')
  const [espace, setEspace] = useState(initial)
  const [categorie, setCategorie] = useState<CategorieSignalement>('MATERIEL')
  const [titre, setTitre] = useState('')
  const [description, setDescription] = useState('')
  const [erreur, setErreur] = useState<string>()
  const [envoi, setEnvoi] = useState(false)

  async function envoyer(e: FormEvent) {
    e.preventDefault()
    setErreur(undefined)
    setEnvoi(true)
    try {
      const cree = await signalementsApi.creer({ espaceId: Number(espace), categorie, titre, description })
      naviguer(`/signalements/${cree.id}`, { state: { cree: true } })
    } catch (ex) {
      setErreur(messageDe(ex))
    } finally {
      setEnvoi(false)
    }
  }

  return (
    <form onSubmit={envoyer} className="carte bloc" aria-label="Nouveau signalement">
      <h2>Nouveau signalement</h2>
      <Alerte>{erreur || espaces.erreur}</Alerte>
      <div className="grille-filtres">
        <Liste libelle="Espace" required value={espace} onChange={(e) => setEspace(e.target.value)} disabled={!espaces.donnees}>
          <option value="">Choisir un espace</option>
          {espaces.donnees?.map((item) => <option key={item.id} value={item.id}>{item.code} · {item.libelle}</option>)}
        </Liste>
        <Liste libelle="Catégorie" value={categorie} onChange={(e) => setCategorie(e.target.value as CategorieSignalement)}>
          {Object.entries(CATEGORIES_SIGNALEMENT).map(([code, nom]) => <option key={code} value={code}>{nom}</option>)}
        </Liste>
      </div>
      <Champ libelle="Titre" required maxLength={120} value={titre} onChange={(e) => setTitre(e.target.value)} />
      <Texte libelle="Description" required maxLength={2000} rows={4} value={description} onChange={(e) => setDescription(e.target.value)} />
      <button type="submit" className="bouton principal" disabled={envoi || !espaces.donnees}>Envoyer le signalement</button>
    </form>
  )
}

export function FicheSignalement() {
  const { id } = useParams()
  const detail = useChargement(() => signalementsApi.consulter(Number(id)), `signalement-${id}`)
  if (detail.erreur) return <><TitrePage>Signalement</TitrePage><Alerte>{detail.erreur}</Alerte><Link to="/signalements">Retour aux signalements</Link></>
  if (!detail.donnees) return <Chargement />
  return <Suivi detail={detail.donnees} recharger={detail.recharger} />
}

function Suivi({ detail, recharger }: { detail: DetailSignalement; recharger: () => void }) {
  const { utilisateur, regles } = useConnecte()
  const { signalement, commentaires } = detail
  const [statut, setStatut] = useState<StatutSignalement>(signalement.statut)
  const [commentaire, setCommentaire] = useState('')
  const [erreur, setErreur] = useState<string>()
  const [succes, setSucces] = useState<string>()
  const [envoi, setEnvoi] = useState(false)
  const ouvert = signalement.statut !== 'FERME'

  async function soumettre(e: FormEvent, action: 'traiter' | 'commenter') {
    e.preventDefault()
    setErreur(undefined)
    setSucces(undefined)
    setEnvoi(true)
    try {
      if (action === 'traiter') {
        await signalementsApi.traiter(signalement.id, statut)
        setSucces('État du signalement mis à jour.')
      } else {
        await signalementsApi.commenter(signalement.id, commentaire)
        setCommentaire('')
        setSucces('Commentaire ajouté.')
      }
      recharger()
    } catch (ex) {
      setErreur(messageDe(ex))
    } finally {
      setEnvoi(false)
    }
  }

  return (
    <>
      <Link className="retour" to="/signalements">← Signalements</Link>
      <TitrePage sousTitre={`${signalement.espaceCode} · ${CATEGORIES_SIGNALEMENT[signalement.categorie]}`}>{signalement.titre}</TitrePage>
      <Alerte>{erreur}</Alerte>
      {succes && <Succes>{succes}</Succes>}
      <section className="carte bloc" aria-label="Détail">
        <Pastille etat={signalement.statut}>{STATUTS_SIGNALEMENT[signalement.statut]}</Pastille>
        <p className="texte-libre">{signalement.description}</p>
        {utilisateur.role === 'ADMINISTRATEUR' && ouvert && (
          <form className="formulaire-interne" onSubmit={(e) => void soumettre(e, 'traiter')}>
            <Liste libelle="Nouvel état" value={statut} onChange={(e) => setStatut(e.target.value as StatutSignalement)}>
              {Object.entries(STATUTS_SIGNALEMENT).map(([code, nom]) => <option key={code} value={code}>{nom}</option>)}
            </Liste>
            <button type="submit" className="bouton principal" disabled={envoi || statut === signalement.statut}>Enregistrer l’état</button>
          </form>
        )}
      </section>
      <section className="carte" aria-labelledby="titre-commentaires">
        <h2 id="titre-commentaires">Suivi</h2>
        {commentaires.length === 0 && <Vide>Aucun commentaire.</Vide>}
        <ul className="liste-gestion">
          {commentaires.map((c) => (
            <li key={c.id}>
              <div><strong>{c.auteur}</strong> <small className="discret">{dateEnClair(dateCampus(c.creeLe, regles.decalages))}</small>
                <p className="texte-libre">{c.contenu}</p></div>
            </li>
          ))}
        </ul>
        {ouvert && (
          <form onSubmit={(e) => void soumettre(e, 'commenter')}>
            <Texte libelle="Commentaire" rows={3} maxLength={1000} required value={commentaire} onChange={(e) => setCommentaire(e.target.value)} />
            <button type="submit" className="bouton principal" disabled={envoi}>Ajouter le commentaire</button>
          </form>
        )}
      </section>
    </>
  )
}
