import { useState, type FormEvent } from 'react'
import { messageDe } from '../api/client'
import { LIBELLE_ROLE } from '../api/types'
import { Alerte, Champ, Succes, TitrePage } from '../composants/commun'
import { ChoixPhoto } from '../composants/PhotoProfil'
import { useConnecte, useSession } from '../session/Session'

const ESPACES = {
  ETUDIANT: { titre: 'Espace étudiant', photo: 'espace1', points: ['Consulter les salles et leurs disponibilités', 'Demander une réservation et suivre sa décision', 'Signaler un problème dans un espace', 'Lire les annonces du campus'] },
  ENSEIGNANT: { titre: 'Espace enseignant', photo: 'enseignant', points: ['Trouver une salle pour une séance ou une réunion', 'Demander une réservation et suivre sa décision', 'Signaler un problème dans un espace', 'Lire les annonces du campus'] },
  ADMINISTRATEUR: { titre: 'Espace administration', photo: 'espace3', points: ['Gérer les comptes, les espaces et les bâtiments', 'Suivre les réservations et poser des blocages', 'Traiter les signalements', 'Publier des annonces et consulter les statistiques'] },
}

export function ComptePersonnel() {
  const { utilisateur } = useConnecte()
  const espace = ESPACES[utilisateur.role]
  const { changerMotDePasse } = useSession()
  const [actuel, setActuel] = useState('')
  const [nouveau, setNouveau] = useState('')
  const [confirmation, setConfirmation] = useState('')
  const [erreur, setErreur] = useState<string>()
  const [succes, setSucces] = useState(false)
  const [envoi, setEnvoi] = useState(false)

  async function soumettre(evenement: FormEvent) {
    evenement.preventDefault()
    setErreur(undefined)
    setSucces(false)
    if (nouveau !== confirmation) {
      setErreur('Les deux nouveaux mots de passe doivent être identiques.')
      return
    }
    setEnvoi(true)
    try {
      await changerMotDePasse(actuel, nouveau)
      setActuel('')
      setNouveau('')
      setConfirmation('')
      setSucces(true)
    } catch (e) {
      setErreur(messageDe(e))
    } finally {
      setEnvoi(false)
    }
  }

  return (
    <>
      <TitrePage sousTitre={`${utilisateur.courriel} · ${LIBELLE_ROLE[utilisateur.role]}`}>Mon compte</TitrePage>
      <div className="compte-grille">
      <div>
      <ChoixPhoto id={utilisateur.id} initiales={(utilisateur.prenom.charAt(0) + utilisateur.nom.charAt(0)).toUpperCase()} />
      <section className="carte formulaire-etroit" aria-labelledby="titre-mot-de-passe">
        <h2 id="titre-mot-de-passe">Changer le mot de passe</h2>
        {utilisateur.changerMotDePasse && (
          <p className="message message-info">Changez votre mot de passe temporaire pour accéder au campus.</p>
        )}
        {succes && <Succes>Mot de passe mis à jour.</Succes>}
        <Alerte>{erreur}</Alerte>
        <form onSubmit={soumettre}>
          <Champ libelle="Mot de passe actuel" type="password" autoComplete="current-password" required
            value={actuel} onChange={(e) => setActuel(e.target.value)} />
          <Champ libelle="Nouveau mot de passe" type="password" autoComplete="new-password" minLength={12}
            maxLength={72} required aide="Au moins 12 caractères." value={nouveau}
            onChange={(e) => setNouveau(e.target.value)} />
          <Champ libelle="Confirmer le nouveau mot de passe" type="password" autoComplete="new-password"
            required value={confirmation} onChange={(e) => setConfirmation(e.target.value)} />
          <button type="submit" className="bouton principal" disabled={envoi}>Enregistrer le mot de passe</button>
        </form>
      </section>
      </div>
      <aside className="carte compte-presentation" aria-labelledby="titre-espace">
        <span className="compte-photo" style={{ backgroundImage: `linear-gradient(var(--voile), var(--voile)), url('/identite/${espace.photo}.jpg')` }} />
        <div>
          <h2 id="titre-espace">{espace.titre}</h2>
          <p>Avec SmartCampus, vous pouvez :</p>
          <ul>{espace.points.map((p) => <li key={p}>{p}</li>)}</ul>
        </div>
      </aside>
      </div>
    </>
  )
}
