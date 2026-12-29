import { fireEvent, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { Gabarit } from '../composants/Gabarit'
import { AMPHI, REGLES, SALLE, SALMA, erreurApi, rendre, reservation, sessionDe, simulerApi } from '../test/outils'
import { FicheEspace } from './FicheEspace'

function page(adresse: string) {
  return rendre(
    <Routes>
      <Route element={<Gabarit />}>
        <Route path="/espaces/:id" element={<FicheEspace />} />
      </Route>
    </Routes>,
    adresse,
  )
}

const routesSalle = {
  ...sessionDe(SALMA),
  'GET /api/espaces/1': { corps: SALLE },
  'GET /api/espaces/1/disponibilites': { corps: [] },
}

async function remplir(utilisateur: ReturnType<typeof userEvent.setup>) {
  fireEvent.change(await screen.findByLabelText('Date'), { target: { value: '2026-11-17' } })
  await utilisateur.selectOptions(screen.getByLabelText('Début'), '10:00')
  await utilisateur.selectOptions(screen.getByLabelText('Fin'), '11:30')
  await utilisateur.type(screen.getByLabelText('Justification'), 'Révision')
}

describe('fiche d’un espace', () => {
  beforeEach(() => vi.spyOn(Date, 'now').mockReturnValue(Date.parse('2026-11-16T07:00:00Z')))
  afterEach(() => vi.restoreAllMocks())
  it('envoie le créneau en UTC, converti avec le décalage du serveur', async () => {
    const simulation = simulerApi({
      ...routesSalle,
      'POST /api/reservations': {
        status: 201,
        corps: reservation({ debut: '2026-11-17T09:00:00Z', fin: '2026-11-17T10:30:00Z' }),
      },
    })
    const utilisateur = userEvent.setup()
    page('/espaces/1')

    await remplir(utilisateur)
    await utilisateur.click(screen.getByRole('button', { name: 'Envoyer la demande' }))

    // Campus à UTC+1 dans ce test, machine de test à UTC+14 : seul le décalage du serveur compte.
    expect(await screen.findByText(/Demande envoyée/)).toHaveTextContent(
      'Demande envoyée pour le mardi 17 novembre 2026, de 10 h à 11 h 30.',
    )
    expect(simulation.vers('POST', '/api/reservations')[0]?.corps).toEqual({
      espaceId: 1,
      debut: '2026-11-17T09:00:00.000Z',
      fin: '2026-11-17T10:30:00.000Z',
      motif: 'Révision',
    })
  })

  it('suit un changement de décalage décidé par le serveur, sans rien recalculer', async () => {
    // Le serveur annonce un retour à UTC+0 le 20 septembre 2026 : le 17 novembre, 10 h = 10:00 UTC.
    const regles = {
      ...REGLES,
      decalageMinutes: 0,
      decalages: [
        { aPartirDe: '2025-01-01T00:00:00Z', decalageMinutes: 60 },
        { aPartirDe: '2026-09-20T02:00:00Z', decalageMinutes: 0 },
      ],
    }
    const simulation = simulerApi({
      ...routesSalle,
      ...sessionDe(SALMA, regles),
      'POST /api/reservations': { status: 201, corps: reservation() },
    })
    const utilisateur = userEvent.setup()
    page('/espaces/1')

    await remplir(utilisateur)
    await utilisateur.click(screen.getByRole('button', { name: 'Envoyer la demande' }))

    await screen.findByRole('status')
    expect(simulation.vers('POST', '/api/reservations')[0]?.corps).toMatchObject({
      debut: '2026-11-17T10:00:00.000Z',
      fin: '2026-11-17T11:30:00.000Z',
    })
  })

  it('annonce le refus du serveur quand le créneau vient d’être pris', async () => {
    simulerApi({
      ...routesSalle,
      'POST /api/reservations': erreurApi(409, 'CRENEAU_INDISPONIBLE', 'Cet espace est déjà réservé sur ce créneau.'),
    })
    const utilisateur = userEvent.setup()
    page('/espaces/1')

    await remplir(utilisateur)
    await utilisateur.click(screen.getByRole('button', { name: 'Envoyer la demande' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Cet espace est déjà réservé sur ce créneau.')
    // La saisie est conservée pour corriger sans tout retaper.
    expect(screen.getByLabelText('Justification')).toHaveValue('Révision')
    expect(screen.getByLabelText('Début')).toHaveValue('10:00')
  })

  it('ne propose que des heures conformes aux règles reçues', async () => {
    simulerApi(routesSalle)
    const utilisateur = userEvent.setup()
    page('/espaces/1')

    const debut = await screen.findByLabelText('Début')
    const debuts = Array.from(debut.querySelectorAll('option')).map((o) => o.value).filter(Boolean)
    expect(debuts[0]).toBe('16:00')
    expect(debuts).toContain('16:15')
    // Dernier début possible : fermeture moins la durée minimale.
    expect(debuts.at(-1)).toBe('19:30')

    await utilisateur.selectOptions(debut, '19:00')
    const fins = Array.from(screen.getByLabelText('Fin').querySelectorAll('option')).map((o) => o.value).filter(Boolean)
    // Au moins 30 minutes, au plus 2 h pour une étudiante, et jamais après la fermeture.
    expect(fins).toEqual(['19:30', '19:45', '20:00'])
  })

  it('reprend le créneau transmis par la recherche', async () => {
    simulerApi(routesSalle)
    page('/espaces/1?date=2026-11-17&debut=10:00&fin=11:30')

    expect(await screen.findByLabelText('Date')).toHaveValue('2026-11-17')
    expect(screen.getByLabelText('Début')).toHaveValue('10:00')
    expect(screen.getByLabelText('Fin')).toHaveValue('11:30')
  })

  it('montre ce qui occupe déjà l’espace, en heure du campus, sans nommer les autres', async () => {
    const simulation = simulerApi({
      ...routesSalle,
      'GET /api/espaces/1/disponibilites': {
        corps: [
          { debut: '2026-11-17T09:00:00Z', fin: '2026-11-17T10:00:00Z', nature: 'RESERVATION', aMoi: false, motif: null, auteur: null, reservationId: null },
          { debut: '2026-11-17T13:00:00Z', fin: '2026-11-17T15:00:00Z', nature: 'BLOCAGE', aMoi: false, motif: 'Nettoyage', auteur: null, reservationId: null },
        ],
      },
    })
    page('/espaces/1?date=2026-11-17')

    expect(await screen.findByText('de 10 h à 11 h')).toBeInTheDocument()
    expect(screen.getByText('Occupé')).toBeInTheDocument()
    expect(screen.getByText(/Nettoyage/)).toBeInTheDocument()
    // La journée demandée va de minuit à minuit au campus (UTC+1), pas en UTC ni en heure de la machine.
    const appel = simulation.vers('GET', '/api/espaces/1/disponibilites')[0]!
    expect(appel.recherche.get('du')).toBe('2026-11-16T23:00:00.000Z')
    expect(appel.recherche.get('au')).toBe('2026-11-17T23:00:00.000Z')
  })

  it('remplace le formulaire par le motif quand l’espace n’est pas réservable', async () => {
    simulerApi({
      ...sessionDe(SALMA),
      'GET /api/espaces/7': { corps: { ...AMPHI, statut: 'MAINTENANCE', reservableParMoi: false, motifNonReservable: 'Cet espace est en maintenance.' } },
      'GET /api/espaces/7/disponibilites': { corps: [] },
    })
    page('/espaces/7')

    expect(
      await screen.findByText('Cet espace est en maintenance.'),
    ).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Envoyer la demande' })).not.toBeInTheDocument()
    expect(screen.queryByLabelText('Justification')).not.toBeInTheDocument()
  })
})
