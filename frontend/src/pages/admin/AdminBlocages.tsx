import { useState, type FormEvent } from 'react'
import { messageDe } from '../../api/client'
import { blocagesApi, espacesApi } from '../../api/services'
import type { Blocage, CreneauSaisie, Reservation } from '../../api/types'
import { Alerte, BoutonAConfirmer, Champ, Chargement, Liste, Pastille, Succes, Texte, TitrePage, Vide, useChargement } from '../../composants/commun'
import { TableauReservations } from '../../composants/reservations'
import { useConnecte } from '../../session/Session'
import { aujourdHui, creneauEnClair, depuisCampus } from '../../temps/campus'

export function AdminBlocages() {
  const { regles } = useConnecte()
  const jour = aujourdHui(regles.decalages)
  const [historique, setHistorique] = useState(false)
  const espaces = useChargement(() => espacesApi.options(true), 'options-espaces')
  const blocages = useChargement(() => blocagesApi.lister(historique), `blocages-${historique}`)
  const [saisie, setSaisie] = useState({ espaceId: '', dateDebut: jour, heureDebut: regles.ouverture,
    dateFin: jour, heureFin: regles.fermeture, motif: '' })
  const [apercu, setApercu] = useState<{ demande: CreneauSaisie; concernees: Reservation[] }>()
  const [erreur, setErreur] = useState<string>()
  const [succes, setSucces] = useState<string>()
  const [envoi, setEnvoi] = useState(false)
  const [detail, setDetail] = useState<Blocage>()

  function modifier(valeurs: Partial<typeof saisie>) {
    setSaisie({ ...saisie, ...valeurs })
    setApercu(undefined)
  }

  async function previsualiser(e: FormEvent) {
    e.preventDefault()
    setErreur(undefined)
    setSucces(undefined)
    setEnvoi(true)
    setApercu(undefined)
    try {
      const demande = {
        espaceId: Number(saisie.espaceId), motif: saisie.motif,
        debut: depuisCampus(saisie.dateDebut, saisie.heureDebut, regles.decalages),
        fin: depuisCampus(saisie.dateFin, saisie.heureFin, regles.decalages),
      }
      setApercu({ demande, concernees: await blocagesApi.apercu(demande) })
    } catch (ex) {
      setErreur(messageDe(ex))
    } finally {
      setEnvoi(false)
    }
  }

  async function confirmer() {
    if (!apercu) return
    setErreur(undefined)
    setEnvoi(true)
    try {
      const blocage = await blocagesApi.creer(apercu.demande, apercu.concernees.map((r) => r.id))
      setSucces(`Blocage posé sur ${blocage.espace.code}. ${blocage.reservationsConcernees.length} réservation(s) annulée(s).`)
      setSaisie({ ...saisie, motif: '' })
      setDetail(blocage)
      blocages.recharger()
    } catch (ex) {
      setErreur(messageDe(ex))
    } finally {
      setApercu(undefined)
      setEnvoi(false)
    }
  }

  async function lever(blocage: Blocage) {
    setErreur(undefined)
    try {
      await blocagesApi.lever(blocage.id)
      if (detail?.id === blocage.id) setDetail(undefined)
      setSucces('Blocage levé.')
      blocages.recharger()
    } catch (ex) {
      setErreur(messageDe(ex))
    }
  }

  async function consulter(id: number) {
    setErreur(undefined)
    try {
      setDetail(await blocagesApi.consulter(id))
    } catch (ex) {
      setErreur(messageDe(ex))
    }
  }

  return (
    <>
      <TitrePage sousTitre="Planifiez une indisponibilité et vérifiez les réservations qu’elle annulera.">Blocages de maintenance</TitrePage>
      <Alerte>{erreur || espaces.erreur}</Alerte>
      {succes && <Succes>{succes}</Succes>}
      <section className="carte bloc" aria-labelledby="titre-poser">
        <h2 id="titre-poser">Nouveau blocage</h2>
        <form onSubmit={previsualiser}>
          <fieldset disabled={envoi} className="champs-sans-bordure">
            <Liste libelle="Espace" required value={saisie.espaceId} onChange={(e) => modifier({ espaceId: e.target.value })}>
              <option value="">Choisir un espace</option>
              {espaces.donnees?.map((e) => <option key={e.id} value={e.id}>{e.code} · {e.libelle}</option>)}
            </Liste>
            <div className="grille-filtres">
              <Champ libelle="Date de début" type="date" required value={saisie.dateDebut} onChange={(e) => modifier({ dateDebut: e.target.value })} />
              <Champ libelle="Heure de début" type="time" required value={saisie.heureDebut} onChange={(e) => modifier({ heureDebut: e.target.value })} />
              <Champ libelle="Date de fin" type="date" required value={saisie.dateFin} onChange={(e) => modifier({ dateFin: e.target.value })} />
              <Champ libelle="Heure de fin" type="time" required value={saisie.heureFin} onChange={(e) => modifier({ heureFin: e.target.value })} />
            </div>
            <Texte libelle="Motif" required maxLength={200} rows={2} value={saisie.motif}
              onChange={(e) => modifier({ motif: e.target.value })} />
            <button type="submit" className="bouton principal" disabled={!saisie.espaceId}>Vérifier les réservations</button>
          </fieldset>
        </form>
      </section>

      {apercu && (
        <section className="carte bloc" aria-label="Aperçu du blocage">
          <h2>Réservations concernées</h2>
          <TableauReservations reservations={apercu.concernees} avecAuteur legende="Réservations à annuler" />
          {!!apercu.concernees.length && <p>Ces réservations seront annulées et leurs demandeurs seront notifiés.</p>}
          <div className="liens">
            <button type="button" className="bouton danger" disabled={envoi} onClick={() => void confirmer()}>Confirmer le blocage</button>
            <button type="button" className="bouton secondaire" disabled={envoi} onClick={() => setApercu(undefined)}>Fermer l’aperçu</button>
          </div>
        </section>
      )}

      {detail && (
        <section className="carte bloc" aria-label="Détail du blocage">
          <h2>Réservations annulées dans {detail.espace.code}</h2>
          <TableauReservations reservations={detail.reservationsConcernees} avecAuteur legende="Réservations annulées par le blocage" />
          <button type="button" className="bouton secondaire" onClick={() => setDetail(undefined)}>Fermer le détail</button>
        </section>
      )}

      <section className="bloc" aria-labelledby="titre-blocages">
        <div className="ligne-entete">
          <h2 id="titre-blocages">{historique ? 'Historique des blocages' : 'Blocages en cours et à venir'}</h2>
          <label className="case-seule"><input type="checkbox" checked={historique}
            onChange={(e) => setHistorique(e.target.checked)} /> Inclure les blocages passés et levés</label>
        </div>
        <Alerte>{blocages.erreur}</Alerte>
        {blocages.enCours && !blocages.donnees && <Chargement />}
        {blocages.donnees?.length === 0 && <Vide>Aucun blocage.</Vide>}
        {blocages.donnees?.map((blocage) => (
          <article key={blocage.id} className="carte blocage">
            <div className="ligne-entete">
              <h3>{blocage.espace.code} · {blocage.motif}</h3>
              <Pastille etat={blocage.leveLe || Date.parse(blocage.fin) <= Date.now() ? 'TERMINEE' : 'MAINTENANCE'}>
                {blocage.leveLe ? 'Levé' : Date.parse(blocage.fin) <= Date.now() ? 'Terminé' : 'Programmé ou en cours'}
              </Pastille>
            </div>
            <p>{creneauEnClair(blocage.debut, blocage.fin, regles.decalages)}</p>
            <div className="liens">
              <button type="button" className="bouton secondaire" onClick={() => void consulter(blocage.id)}>Voir le détail</button>
              {!blocage.leveLe && Date.parse(blocage.fin) > Date.now() &&
                <BoutonAConfirmer libelle="Lever le blocage" libelleAccessible={`Lever le blocage de ${blocage.espace.code}, ${blocage.motif}`}
                  confirmation="Lever ce blocage ?" onConfirmer={() => lever(blocage)} />}
            </div>
          </article>
        ))}
      </section>
    </>
  )
}
