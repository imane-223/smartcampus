import { useRef, useState, type FormEvent } from 'react'
import { messageDe } from '../../api/client'
import { utilisateursApi } from '../../api/services'
import { LIBELLE_ROLE, type Compte, type CompteImporte, type ProfilSaisie, type Role } from '../../api/types'
import { Alerte, Champ, Chargement, Liste, Pagination, Pastille, Succes, TitrePage, Vide, useChargement } from '../../composants/commun'
import { useConnecte } from '../../session/Session'

const TAILLE = 15
const PROFIL_VIDE: ProfilSaisie = {
  prenom: '', nom: '', courriel: '', role: 'ETUDIANT', actif: true,
  numero: '', codeMassar: '', filiere: '', niveauId: null, codeEnseignant: '', grade: '', specialite: '',
}
const ANNEXES = [
  { cle: 'numero', libelle: 'Numéro', taille: 20 },
  { cle: 'codeMassar', libelle: 'Code Massar', taille: 32 },
  { cle: 'filiere', libelle: 'Filière', taille: 80 },
  { cle: 'codeEnseignant', libelle: 'Code enseignant', taille: 32 },
  { cle: 'grade', libelle: 'Grade', taille: 80 },
  { cle: 'specialite', libelle: 'Spécialité', taille: 80 },
] as const
const MODELE = 'courriel;prenom;nom;role;numero;codeMassar;filiere;niveau;codeEnseignant;grade;specialite'
const EXEMPLE = MODELE + '\nexemple.etudiant@usms.ma;Prénom;Nom;ETUDIANT;E-001;MASSAR001;Informatique;2e année API;;;\n'

function depuisCompte(compte: Compte): ProfilSaisie {
  return {
    courriel: compte.courriel, prenom: compte.prenom, nom: compte.nom, role: compte.role, actif: compte.actif,
    numero: compte.numero ?? '', codeMassar: compte.codeMassar ?? '', filiere: compte.filiere ?? '',
    niveauId: compte.niveau?.id ?? null, codeEnseignant: compte.codeEnseignant ?? '', grade: compte.grade ?? '',
    specialite: compte.specialite ?? '',
  }
}

export function AdminComptes() {
  const { utilisateur } = useConnecte()
  const [page, setPage] = useState(0)
  const [recherche, setRecherche] = useState('')
  const [q, setQ] = useState('')
  const [roleFiltre, setRoleFiltre] = useState<Role | ''>('')
  const comptes = useChargement(() => utilisateursApi.lister(page, TAILLE, q, roleFiltre), JSON.stringify([page, q, roleFiltre]))
  const niveaux = useChargement(utilisateursApi.niveaux, 'niveaux')
  const [edition, setEdition] = useState<{ id: number | null; profil: ProfilSaisie }>()
  const [reinitialisation, setReinitialisation] = useState<Compte>()
  const [importOuvert, setImportOuvert] = useState(false)
  const [fichier, setFichier] = useState<File>()
  const [importes, setImportes] = useState<CompteImporte[]>()
  const [temporaire, setTemporaire] = useState('')
  const [envoi, setEnvoi] = useState(false)
  const [erreur, setErreur] = useState<string>()
  const [succes, setSucces] = useState<string>()
  const titre = useRef<HTMLHeadingElement>(null)

  function ouvrir(compte?: Compte, action: 'editer' | 'reinitialiser' | 'importer' = 'editer') {
    setErreur(undefined)
    setSucces(undefined)
    setTemporaire('')
    setFichier(undefined)
    setImportes(undefined)
    setImportOuvert(action === 'importer')
    setReinitialisation(action === 'reinitialiser' ? compte : undefined)
    setEdition(action === 'editer' ? { id: compte?.id ?? null, profil: compte ? depuisCompte(compte) : PROFIL_VIDE } : undefined)
    requestAnimationFrame(() => titre.current?.focus())
  }

  function fermer() {
    setEdition(undefined)
    setReinitialisation(undefined)
    setImportOuvert(false)
    setImportes(undefined)
    setTemporaire('')
    setErreur(undefined)
  }

  function modifier(champs: Partial<ProfilSaisie>) {
    setEdition((e) => e && { ...e, profil: { ...e.profil, ...champs } })
  }

  async function soumettre(e: FormEvent) {
    e.preventDefault()
    setErreur(undefined)
    setEnvoi(true)
    try {
      if (edition) {
        if (edition.id === null) await utilisateursApi.creer(edition.profil, temporaire)
        else await utilisateursApi.modifier(edition.id, edition.profil)
        setSucces('Compte enregistré.')
        fermer()
      } else if (reinitialisation) {
        await utilisateursApi.reinitialiser(reinitialisation.id, temporaire)
        setSucces('Mot de passe réinitialisé.')
        fermer()
      } else if (fichier) {
        if (fichier.size > 524288) throw new Error('Le CSV doit peser au maximum 512 Ko.')
        setImportes(await utilisateursApi.importer(await fichier.text()))
        setFichier(undefined)
      }
      comptes.recharger()
    } catch (ex) {
      setErreur(ex instanceof Error ? ex.message : messageDe(ex))
    } finally {
      setEnvoi(false)
    }
  }

  const profil = edition?.profil
  const niveauRequis = profil?.role === 'ETUDIANT'
  const courant = edition?.id === utilisateur.id
  const champs = profil?.role === 'ETUDIANT' ? ANNEXES.slice(0, 3)
    : profil?.role === 'ENSEIGNANT' ? [ANNEXES[0], ...ANNEXES.slice(3)] : []

  return (
    <>
      <div className="en-tete-actions">
        <TitrePage sousTitre="Créez des comptes institutionnels et gérez leurs accès.">Comptes</TitrePage>
        <div className="liens">
          <button type="button" className="bouton secondaire" onClick={() => ouvrir(undefined, 'importer')}>Importer un CSV</button>
          <button type="button" className="bouton principal" onClick={() => ouvrir()}>Nouveau compte</button>
        </div>
      </div>
      <Alerte>{comptes.erreur}</Alerte>
      {succes && <Succes>{succes}</Succes>}
      {(edition || reinitialisation || importOuvert) && (
        <section className="carte bloc" aria-labelledby="titre-gestion-compte">
          <h2 ref={titre} tabIndex={-1} id="titre-gestion-compte">
            {edition ? edition.id ? 'Modifier le compte' : 'Nouveau compte'
              : reinitialisation ? `Réinitialiser le mot de passe de ${reinitialisation.courriel}` : 'Importer des comptes'}
          </h2>
          <Alerte>{erreur}</Alerte>
          {importes ? (
            <>
              <Succes>{importes.length} compte(s) importé(s). Transmettez chaque mot de passe temporaire en privé.</Succes>
              <div className="defilement"><table>
                <thead><tr><th scope="col">Courriel</th><th scope="col">Mot de passe temporaire</th></tr></thead>
                <tbody>{importes.map((c) => <tr key={c.courriel}><th scope="row">{c.courriel}</th><td><code>{c.motDePasseTemporaire}</code></td></tr>)}</tbody>
              </table></div>
              <button type="button" className="bouton secondaire" onClick={fermer}>Fermer les résultats</button>
            </>
          ) : (
            <form onSubmit={soumettre}>
              {profil && (
                <div className="grille-filtres">
                  <Champ libelle="Prénom" required maxLength={80} value={profil.prenom} onChange={(e) => modifier({ prenom: e.target.value })} />
                  <Champ libelle="Nom" required maxLength={80} value={profil.nom} onChange={(e) => modifier({ nom: e.target.value })} />
                  <Champ libelle="Courriel institutionnel" required type="email" maxLength={254} value={profil.courriel}
                    aide="Domaine @usms.ma." onChange={(e) => modifier({ courriel: e.target.value })} />
                  <Liste libelle="Rôle" value={profil.role} disabled={courant} onChange={(e) => modifier({ role: e.target.value as Role })}>
                    {Object.entries(LIBELLE_ROLE).map(([v, nom]) => <option key={v} value={v}>{nom}</option>)}
                  </Liste>
                  {champs.map(({ cle, libelle, taille }) => (
                    <Champ key={cle} libelle={libelle} required maxLength={taille} value={profil[cle]}
                      onChange={(e) => modifier({ [cle]: e.target.value })} />
                  ))}
                  {niveauRequis && (
                    <Liste libelle="Niveau d’études" required value={profil.niveauId ?? ''} disabled={!niveaux.donnees}
                      onChange={(e) => modifier({ niveauId: e.target.value ? Number(e.target.value) : null })}>
                      <option value="">Choisir le niveau</option>
                      {niveaux.donnees?.map((n) => <option key={n.id} value={n.id}>{n.nom}</option>)}
                    </Liste>
                  )}
                  {niveauRequis && <Alerte>{niveaux.erreur}</Alerte>}
                </div>
              )}
              {profil && (
                <label className="case-seule"><input type="checkbox" checked={profil.actif} disabled={courant}
                  onChange={(e) => modifier({ actif: e.target.checked })} /> Compte actif</label>
              )}
              {(edition?.id === null || reinitialisation) && (
                <Champ libelle="Mot de passe temporaire" type="password" minLength={12} maxLength={72} required
                  autoComplete="new-password" aide="Au moins 12 caractères. L’utilisateur devra le changer à la connexion."
                  value={temporaire} onChange={(e) => setTemporaire(e.target.value)} />
              )}
              {importOuvert && (
                <>
                  <p className="aide">Fichier UTF-8, jusqu’à 200 comptes. Le niveau doit correspondre à un libellé existant.</p>
                  <a href={`data:text/csv;charset=utf-8,${encodeURIComponent(EXEMPLE)}`} download="modele-comptes-smartcampus.csv">
                    Télécharger le modèle CSV
                  </a>
                  <Champ libelle="Fichier CSV" type="file" accept=".csv,text/csv" key={importes ? 'resultat' : 'fichier'} required
                    onChange={(e) => setFichier(e.target.files?.[0])} />
                </>
              )}
              <div className="liens">
                <button type="submit" className="bouton principal" disabled={envoi || (!!niveauRequis && !niveaux.donnees)}>
                  {envoi ? 'Enregistrement…' : importOuvert ? 'Importer' : reinitialisation ? 'Réinitialiser' : 'Enregistrer'}
                </button>
                <button type="button" className="bouton secondaire" onClick={fermer} disabled={envoi}>Fermer</button>
              </div>
            </form>
          )}
        </section>
      )}
      <form className="carte filtres" onSubmit={(e) => { e.preventDefault(); setPage(0); setQ(recherche) }}>
        <div className="grille-filtres">
          <Champ libelle="Recherche" type="search" placeholder="Nom ou courriel" value={recherche}
            onChange={(e) => setRecherche(e.target.value)} />
          <Liste libelle="Rôle" value={roleFiltre} onChange={(e) => { setPage(0); setRoleFiltre(e.target.value as Role | '') }}>
            <option value="">Tous les rôles</option>
            {Object.entries(LIBELLE_ROLE).map(([v, nom]) => <option key={v} value={v}>{nom}</option>)}
          </Liste>
        </div>
        <button type="submit" className="bouton secondaire">Rechercher</button>
      </form>
      {comptes.enCours && !comptes.donnees && <Chargement />}
      {comptes.donnees?.content.length === 0 && <Vide>Aucun compte pour ces filtres.</Vide>}
      {!!comptes.donnees?.content.length && (
        <div className="defilement" tabIndex={0} role="region" aria-label="Comptes du campus"><table>
          <thead><tr><th scope="col">Nom</th><th scope="col">Courriel</th><th scope="col">Rôle</th>
            <th scope="col">État</th><th scope="col">Actions</th></tr></thead>
          <tbody>{comptes.donnees.content.map((c) => (
            <tr key={c.id}><th scope="row">{c.prenom} {c.nom}</th><td>{c.courriel}</td><td>{LIBELLE_ROLE[c.role]}</td>
              <td><Pastille etat={c.actif ? 'ACTIF' : 'ARCHIVE'}>{c.actif ? 'Actif' : 'Désactivé'}</Pastille></td>
              <td><div className="liens">
                <button type="button" className="bouton secondaire" aria-label={`Modifier ${c.courriel}`} onClick={() => ouvrir(c)}>Modifier</button>
                {c.id !== utilisateur.id && <button type="button" className="bouton secondaire" aria-label={`Réinitialiser ${c.courriel}`}
                  onClick={() => ouvrir(c, 'reinitialiser')}>Réinitialiser</button>}
              </div></td>
            </tr>
          ))}</tbody>
        </table></div>
      )}
      <Pagination page={page} taille={TAILLE} total={comptes.donnees?.totalElements ?? 0} onChange={setPage} />
    </>
  )
}
