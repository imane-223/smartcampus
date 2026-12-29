import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import { Gabarit } from '../composants/Gabarit'
import { SALMA, erreurApi, rendre, reservation, sessionDe, simulerApi } from '../test/outils'
import { MesReservations } from './MesReservations'

function page() {
  return rendre(
    <Routes>
      <Route element={<Gabarit />}>
        <Route path="/reservations" element={<MesReservations />} />
      </Route>
    </Routes>,
    '/reservations',
  )
}

const liste = (...reservations: ReturnType<typeof reservation>[]) => ({
  corps: { content: reservations, page: 0, size: 10, totalElements: reservations.length },
})

describe('mes réservations', () => {
  it('affiche le créneau en heure du campus et l’état calculé par le serveur', async () => {
    simulerApi({
      ...sessionDe(SALMA),
      'GET /api/reservations/miennes': liste(
        reservation(),
        reservation({ id: 11, statut: 'TERMINEE', annulableParMoi: false, debut: '2026-11-10T13:00:00Z', fin: '2026-11-10T14:30:00Z' }),
      ),
    })
    page()

    const ligne = (await screen.findByText('mardi 17 novembre 2026, de 10 h à 11 h')).closest('tr')!
    expect(within(ligne).getByText('Confirmée')).toBeInTheDocument()
    const passee = screen.getByText('mardi 10 novembre 2026, de 14 h à 15 h 30').closest('tr')!
    expect(within(passee).getByText('Terminée')).toBeInTheDocument()
  })

  it('ne propose l’annulation que si le serveur dit annulableParMoi', async () => {
    simulerApi({
      ...sessionDe(SALMA),
      'GET /api/reservations/miennes': liste(reservation(), reservation({ id: 11, annulableParMoi: false })),
    })
    page()

    await screen.findAllByText('Confirmée')
    expect(screen.getAllByRole('button', { name: /^Annuler la réservation/ })).toHaveLength(1)
  })

  it('annule en deux temps, puis recharge la liste', async () => {
    let annulee = false
    const simulation = simulerApi({
      ...sessionDe(SALMA),
      'GET /api/reservations/miennes': () =>
        liste(annulee ? reservation({ statut: 'ANNULEE', annulableParMoi: false }) : reservation()),
      'POST /api/reservations/10/annulation': () => {
        annulee = true
        return { corps: reservation({ statut: 'ANNULEE', annulableParMoi: false }) }
      },
    })
    const utilisateur = userEvent.setup()
    page()

    await utilisateur.click(
      await screen.findByRole('button', { name: 'Annuler la réservation de A101, mardi 17 novembre 2026, de 10 h à 11 h' }),
    )
    // Rien n'est parti tant que l'utilisateur n'a pas confirmé.
    expect(screen.getByRole('form', { name: 'Décision sur la réservation' })).toBeInTheDocument()
    expect(simulation.vers('POST', '/api/reservations/10/annulation')).toHaveLength(0)

    await utilisateur.type(screen.getByLabelText('Motif de la décision'), 'Changement de planning')
    await utilisateur.click(screen.getByRole('button', { name: 'Annuler la demande' }))

    expect(await screen.findByText('Annulée')).toBeInTheDocument()
    expect(simulation.vers('POST', '/api/reservations/10/annulation')).toHaveLength(1)
    expect(screen.queryByRole('button', { name: /^Annuler la réservation/ })).not.toBeInTheDocument()
  })

  it('permet de renoncer à l’annulation', async () => {
    const simulation = simulerApi({ ...sessionDe(SALMA), 'GET /api/reservations/miennes': liste(reservation()) })
    const utilisateur = userEvent.setup()
    page()

    await utilisateur.click(await screen.findByRole('button', { name: /^Annuler la réservation/ }))
    await utilisateur.click(screen.getByRole('button', { name: 'Fermer' }))

    expect(screen.getByRole('button', { name: /^Annuler la réservation/ })).toBeInTheDocument()
    expect(simulation.appels.filter((a) => a.methode === 'POST')).toHaveLength(0)
  })

  it('annonce le refus du serveur', async () => {
    simulerApi({
      ...sessionDe(SALMA),
      'GET /api/reservations/miennes': liste(reservation()),
      'POST /api/reservations/10/annulation': erreurApi(
        422,
        'DELAI_ANNULATION_DEPASSE',
        'Le délai d’annulation est dépassé.',
      ),
    })
    const utilisateur = userEvent.setup()
    page()

    await utilisateur.click(await screen.findByRole('button', { name: /^Annuler la réservation/ }))
    await utilisateur.type(screen.getByLabelText('Motif de la décision'), 'Changement de planning')
    await utilisateur.click(screen.getByRole('button', { name: 'Annuler la demande' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Le délai d’annulation est dépassé.')
  })

  it('bascule entre les réservations à venir et l’historique', async () => {
    const simulation = simulerApi({ ...sessionDe(SALMA), 'GET /api/reservations/miennes': liste() })
    const utilisateur = userEvent.setup()
    page()

    expect(await screen.findByText('Aucune réservation.')).toBeInTheDocument()
    expect(simulation.vers('GET', '/api/reservations/miennes')[0]?.recherche.get('aVenir')).toBe('true')

    await utilisateur.click(screen.getByLabelText("Tout l'historique"))

    expect(simulation.vers('GET', '/api/reservations/miennes').at(-1)?.recherche.get('aVenir')).toBe('false')
  })
})
